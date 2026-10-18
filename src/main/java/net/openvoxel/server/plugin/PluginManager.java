package net.openvoxel.server.plugin;

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import org.yaml.snakeyaml.Yaml;

import net.openvoxel.server.plugin.event.Cancellable;
import net.openvoxel.server.plugin.event.Event;
import net.openvoxel.server.plugin.event.EventHandler;
import net.openvoxel.server.plugin.event.EventPriority;
import net.openvoxel.server.plugin.event.Listener;

/**
 * Loads plugin jars from the plugins/ directory next to the server jar and
 * runs their lifecycle. Loading is three-phase:
 * <ol>
 *   <li>read metadata (plugin.yml preferred, plugin.properties legacy)
 *       from every jar WITHOUT loading plugin classes;</li>
 *   <li>order by depend/softdepend (missing hard deps, duplicate names,
 *       newer api-version, and dependency cycles are refused);</li>
 *   <li>construct and enable in dependency order.</li>
 * </ol>
 * Failures are logged and skipped -- one bad plugin never stops the server.
 *
 * <p>Also the event bus: listeners register @EventHandler methods here and
 * the server posts Event objects through. Handlers run in priority order
 * (LOWEST first, MONITOR last); a handler registered for an event's
 * superclass also receives subclass events. A throwing handler is logged
 * and the dispatch continues -- it cannot break the calling tick.
 */
public class PluginManager {
    /** The plugin API version this server implements. Jars declaring a
     *  NEWER api-version are refused (they may call missing methods);
     *  older ones load with a warning. */
    public static final String API_VERSION = "1.0";

    private final List<Plugin> plugins = new ArrayList<>();
    /** Loaders stay open for the plugin's lifetime -- closing one on return
     *  would break any lazily-loaded plugin class with NoClassDefFoundError. */
    private final List<URLClassLoader> loaders = new ArrayList<>();

    /** One registered @EventHandler method. */
    private static final class Handler {
        final Plugin plugin;
        final Listener listener;
        final java.lang.reflect.Method method;
        final EventPriority priority;
        final boolean ignoreCancelled;

        Handler(Plugin plugin, Listener listener, java.lang.reflect.Method method,
                EventPriority priority, boolean ignoreCancelled) {
            this.plugin = plugin;
            this.listener = listener;
            this.method = method;
            this.priority = priority;
            this.ignoreCancelled = ignoreCancelled;
        }
    }

    /** A jar that passed metadata validation, awaiting its enable turn. */
    private static final class Entry {
        final File jar;
        final URLClassLoader loader;
        final PluginMeta meta;
        Entry(File jar, URLClassLoader loader, PluginMeta meta) {
            this.jar = jar; this.loader = loader; this.meta = meta;
        }
    }

    /** Event class -> handlers per priority slot. Superclass handlers are
     *  found by walking the event's class hierarchy at dispatch time. */
    private final Map<Class<? extends Event>, EnumMap<EventPriority, List<Handler>>> handlers
            = new HashMap<>();

    // ---------- phase 1 + 2 + 3: load ----------

    /** Loads and enables all valid jars in dir (created if missing). */
    public void loadAll(File dir, ServerInterface server) {
        if (!dir.exists()) {
            dir.mkdirs();
            System.out.println("[plugins] created plugins/ dir (drop plugin jars there)");
            return;
        }
        File[] jars = dir.listFiles((d, n) -> n.endsWith(".jar"));
        if (jars == null) return;

        // Phase 1: metadata only -- no plugin classes loaded yet.
        List<Entry> entries = new ArrayList<>();
        Map<String, Entry> byName = new HashMap<>();
        for (File jar : jars) {
            Entry e = readMeta(jar);
            if (e == null) continue;
            Entry clash = byName.putIfAbsent(e.meta.getName(), e);
            if (clash != null) {
                System.out.println("[plugins] " + jar.getName() + ": duplicate plugin name '"
                        + e.meta.getName() + "' (already provided by " + clash.jar.getName() + ") -- skipped");
                closeQuietly(e.loader);
                continue;
            }
            if (compareVersions(e.meta.getApiVersion(), API_VERSION) > 0) {
                System.out.println("[plugins] " + e.meta.getName() + " requires api-version "
                        + e.meta.getApiVersion() + " but this server implements " + API_VERSION
                        + " -- skipped (update the server)");
                closeQuietly(e.loader);
                byName.remove(e.meta.getName());
                continue;
            }
            if (compareVersions(e.meta.getApiVersion(), API_VERSION) < 0) {
                System.out.println("[plugins] " + e.meta.getName() + " targets older api-version "
                        + e.meta.getApiVersion() + " (server: " + API_VERSION + ") -- loading anyway");
            }
            entries.add(e);
        }

        // Phase 2: dependency order.
        List<Entry> ordered = orderByDependencies(entries, byName);

        // Phase 3: construct + enable in order.
        for (Entry e : ordered) {
            Plugin p = construct(e, server, dir);
            if (p == null) continue;
            try {
                p.onEnable();
                plugins.add(p);
                System.out.println("[plugins] enabled " + p.getName() + " v"
                        + p.getDescription().getVersion() + " (" + e.jar.getName() + ")");
            } catch (Throwable t) {
                System.out.println("[plugins] " + e.meta.getName() + " threw in onEnable -- disabled:");
                t.printStackTrace();
                unregisterAll(p);
            }
        }
        System.out.println("[plugins] " + plugins.size() + " plugin(s) loaded");
    }

    /** Reads plugin.yml / plugin.properties without touching plugin code. */
    private Entry readMeta(File jar) {
        URLClassLoader loader = null;
        try {
            loader = new URLClassLoader(new URL[]{ jar.toURI().toURL() },
                    getClass().getClassLoader());
            PluginMeta meta = null;
            try (InputStream in = loader.getResourceAsStream("plugin.yml")) {
                if (in != null) {
                    Object doc = new Yaml().load(in);
                    if (doc instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> y = (Map<String, Object>) doc;
                        meta = PluginMeta.fromYaml(y);
                    }
                }
            }
            if (meta == null) {
                try (InputStream in = loader.getResourceAsStream("plugin.properties")) {
                    if (in != null) {
                        Properties props = new Properties();
                        props.load(in);
                        meta = PluginMeta.fromProperties(props);
                    }
                }
            }
            if (meta == null) {
                System.out.println("[plugins] " + jar.getName()
                        + ": missing plugin.yml (need name: and main:) -- skipped");
                closeQuietly(loader);
                return null;
            }
            if (meta.getName() == null || meta.getName().isEmpty()
                    || meta.getMain() == null || meta.getMain().isEmpty()) {
                System.out.println("[plugins] " + jar.getName()
                        + ": plugin.yml needs name: and main: -- skipped");
                closeQuietly(loader);
                return null;
            }
            return new Entry(jar, loader, meta);
        } catch (Throwable t) {
            System.out.println("[plugins] failed to read " + jar.getName() + ": " + t);
            if (loader != null) closeQuietly(loader);
            return null;
        }
    }

    /** DFS topological order over depend (hard) and softdepend (order-only).
     *  Jars with missing hard deps or in dependency cycles are refused,
     *  cascading to anything that depends on them. */
    private List<Entry> orderByDependencies(List<Entry> entries, Map<String, Entry> byName) {
        List<Entry> ordered = new ArrayList<>();
        Set<String> done = new HashSet<>();
        Set<String> visiting = new HashSet<>();
        Set<String> broken = new HashSet<>();
        for (Entry e : entries) visit(e, byName, done, visiting, broken, ordered);
        return ordered;
    }

    private void visit(Entry e, Map<String, Entry> byName, Set<String> done,
                       Set<String> visiting, Set<String> broken, List<Entry> ordered) {
        String name = e.meta.getName();
        if (done.contains(name) || broken.contains(name)) return;
        if (!visiting.add(name)) {
            System.out.println("[plugins] dependency cycle involving " + name + " -- skipped");
            broken.add(name);
            return;
        }
        List<String> deps = new ArrayList<>(e.meta.getDepend());
        deps.addAll(e.meta.getSoftDepend());
        for (String depName : deps) {
            Entry dep = byName.get(depName);
            boolean hard = e.meta.getDepend().contains(depName);
            if (dep == null) {
                if (hard) {
                    System.out.println("[plugins] " + name + " depends on missing plugin '"
                            + depName + "' -- skipped");
                    broken.add(name);
                }
                continue; // soft depend on absent plugin: no ordering effect
            }
            visit(dep, byName, done, visiting, broken, ordered);
            if (broken.contains(depName)) {
                System.out.println("[plugins] " + name + " depends on '" + depName
                        + "' which failed to load -- skipped");
                broken.add(name);
            }
        }
        visiting.remove(name);
        if (broken.contains(name)) {
            closeQuietly(e.loader);
            return;
        }
        done.add(name);
        ordered.add(e);
    }

    private Plugin construct(Entry e, ServerInterface server, File pluginsDir) {
        try {
            Class<?> cls = Class.forName(e.meta.getMain(), true, e.loader);
            if (!Plugin.class.isAssignableFrom(cls)) {
                System.out.println("[plugins] " + e.meta.getName()
                        + ": main class does not extend net.openvoxel.server.plugin.Plugin");
                return null;
            }
            Plugin p = (Plugin) cls.getDeclaredConstructor().newInstance();
            p.init(server, e.meta, new File(pluginsDir, e.meta.getName()));
            loaders.add(e.loader);
            return p;
        } catch (Throwable t) {
            System.out.println("[plugins] failed to construct " + e.meta.getName() + ":");
            t.printStackTrace();
            return null;
        }
    }

    private static void closeQuietly(URLClassLoader loader) {
        try { loader.close(); } catch (Exception ignored) {}
    }

    /** Numeric dotted-version compare: 1.10 > 1.9. Non-numeric parts
     *  compare as 0, so "1.0" and "1.0.0" are equal. */
    public static int compareVersions(String a, String b) {
        String[] pa = a.split("\\."), pb = b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int va = i < pa.length ? parsePart(pa[i]) : 0;
            int vb = i < pb.length ? parsePart(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static int parsePart(String s) {
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return 0; }
    }

    /** Loaded plugins, in enable order. Read-only. */
    public List<Plugin> getPlugins() {
        return java.util.Collections.unmodifiableList(plugins);
    }

    /** The loaded plugin with this exact name, or null. */
    public Plugin getPlugin(String name) {
        for (Plugin p : plugins) if (p.getName().equals(name)) return p;
        return null;
    }

    // ---------- listener registration ----------

    /**
     * Scans the listener for public @EventHandler methods and registers
     * them under the owning plugin. A method must take exactly one
     * parameter whose type extends Event. Invalid signatures are logged
     * and skipped. Typical use: a plugin's main class implements Listener
     * and calls registerEvents(this, this) in onEnable.
     */
    public void registerEvents(Listener listener, Plugin plugin) {
        for (java.lang.reflect.Method m : listener.getClass().getMethods()) {
            EventHandler anno = m.getAnnotation(EventHandler.class);
            if (anno == null) continue;
            if (m.getParameterCount() != 1
                    || !Event.class.isAssignableFrom(m.getParameterTypes()[0])) {
                System.out.println("[plugins] " + plugin.getName() + ": @EventHandler "
                        + m.getName() + " must take exactly one Event parameter -- skipped");
                continue;
            }
            @SuppressWarnings("unchecked")
            Class<? extends Event> eventClass =
                    (Class<? extends Event>) m.getParameterTypes()[0];
            try { m.setAccessible(true); } catch (RuntimeException ignored) {}
            handlers.computeIfAbsent(eventClass, k -> new EnumMap<>(EventPriority.class))
                    .computeIfAbsent(anno.priority(), k -> new ArrayList<>())
                    .add(new Handler(plugin, listener, m,
                            anno.priority(), anno.ignoreCancelled()));
        }
    }

    /** Drops every handler the plugin registered (on disable). */
    public void unregisterAll(Plugin plugin) {
        for (EnumMap<EventPriority, List<Handler>> byPriority : handlers.values()) {
            for (List<Handler> list : byPriority.values()) {
                list.removeIf(h -> h.plugin == plugin);
            }
        }
    }

    // ---------- event dispatch ----------

    /**
     * Delivers the event to every matching handler, lowest priority first.
     * Handlers registered for superclasses of the event's class also run,
     * interleaved by priority with subclass handlers. Once a cancellable
     * event is cancelled, handlers marked ignoreCancelled are skipped;
     * MONITOR handlers always run and see the final state.
     */
    public void post(Event event) {
        dispatch(event, null);
    }

    /** Delivers the event ONLY to handlers registered by {@code owner}.
     *  Used for per-plugin resources (server UIs): one plugin's UI events
     *  are never visible to other plugins, so they can't be snooped or
     *  hijacked. Same priority/cancellation semantics as post(). */
    public void postToPlugin(Plugin owner, Event event) {
        if (owner != null) dispatch(event, owner);
    }

    private void dispatch(Event event, Plugin ownerOrNull) {
        // Merge handler lists across the class hierarchy, keyed by
        // priority, so a LOWEST superclass handler runs before a NORMAL
        // subclass handler. Insertion order is kept within a priority.
        EnumMap<EventPriority, List<Handler>> merged = new EnumMap<>(EventPriority.class);
        for (Class<?> cls = event.getClass();
             cls != null && Event.class.isAssignableFrom(cls);
             cls = cls.getSuperclass()) {
            EnumMap<EventPriority, List<Handler>> byPriority = handlers.get(cls);
            if (byPriority == null) continue;
            for (Map.Entry<EventPriority, List<Handler>> en : byPriority.entrySet()) {
                merged.computeIfAbsent(en.getKey(), k -> new ArrayList<>())
                        .addAll(en.getValue());
            }
        }
        for (EventPriority priority : EventPriority.values()) {
            List<Handler> list = merged.get(priority);
            if (list == null) continue;
            for (Handler h : list) {
                if (ownerOrNull != null && h.plugin != ownerOrNull) continue;
                boolean cancelled = event instanceof Cancellable && ((Cancellable) event).isCancelled();
                if (cancelled && h.ignoreCancelled
                        && h.priority != EventPriority.MONITOR) continue;
                try {
                    h.method.invoke(h.listener, event);
                } catch (Throwable t) {
                    System.out.println("[plugins] " + h.plugin.getName()
                            + " threw in " + event.getEventName() + " handler:");
                    t.printStackTrace();
                }
            }
        }
    }

    /** Disables every plugin in REVERSE enable order, then closes loaders. */
    public void disableAll() {
        for (int i = plugins.size() - 1; i >= 0; i--) {
            Plugin p = plugins.get(i);
            unregisterAll(p);
            try { p.onDisable(); } catch (Throwable t) {
                System.out.println("[plugins] " + p.getName() + " threw in onDisable:");
                t.printStackTrace();
            }
        }
        for (URLClassLoader loader : loaders) closeQuietly(loader);
        loaders.clear();
    }
}
