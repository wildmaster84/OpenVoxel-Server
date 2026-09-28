package server.plugin;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Loads plugin jars from the plugins/ directory next to the server jar.
 * Each jar must contain plugin.properties:
 *   name=MyPlugin
 *   main=com.example.MyPlugin   (subclass of server.plugin.Plugin)
 * Failures are logged and skipped — one bad plugin never stops the server.
 */
public class PluginManager {
    private final List<Plugin> plugins = new ArrayList<>();

    /** Loads and enables all valid jars in dir (created if missing). */
    public void loadAll(File dir, ServerInterface server) {
        if (!dir.exists()) {
            dir.mkdirs();
            System.out.println("[plugins] created plugins/ dir (drop plugin jars there)");
            return;
        }
        File[] jars = dir.listFiles((d, n) -> n.endsWith(".jar"));
        if (jars == null) return;
        for (File jar : jars) {
            Plugin p = loadOne(jar, server);
            if (p != null) {
                try {
                    p.onEnable();
                    plugins.add(p);
                    System.out.println("[plugins] enabled " + p.getName() + " (" + jar.getName() + ")");
                } catch (Throwable t) {
                    System.out.println("[plugins] " + jar.getName()
                            + " threw in onEnable: " + t);
                }
            }
        }
        System.out.println("[plugins] " + plugins.size() + " plugin(s) loaded");
    }

    private Plugin loadOne(File jar, ServerInterface server) {
        try (URLClassLoader loader = new URLClassLoader(new URL[]{ jar.toURI().toURL() },
                getClass().getClassLoader())) {
            Properties props = new Properties();
            try (InputStream in = loader.getResourceAsStream("plugin.properties")) {
                if (in == null) {
                    System.out.println("[plugins] " + jar.getName()
                            + ": missing plugin.properties (need name= and main=)");
                    return null;
                }
                props.load(in);
            }
            String name = props.getProperty("name", "").trim();
            String main = props.getProperty("main", "").trim();
            if (name.isEmpty() || main.isEmpty()) {
                System.out.println("[plugins] " + jar.getName()
                        + ": plugin.properties needs name= and main=");
                return null;
            }
            Class<?> cls = Class.forName(main, true, loader);
            if (!Plugin.class.isAssignableFrom(cls)) {
                System.out.println("[plugins] " + name + ": main class does not extend server.plugin.Plugin");
                return null;
            }
            Constructor<?> ctor = cls.getDeclaredConstructor();
            Plugin p = (Plugin) ctor.newInstance();
            p.init(server, name);
            return p;
        } catch (Throwable t) {
            System.out.println("[plugins] failed to load " + jar.getName() + ": " + t);
            return null;
        }
    }

    // ---------- event dispatch ----------

    public void fireJoin(PlayerJoinEvent e) {
        for (Plugin p : plugins) { try { p.onPlayerJoin(e); } catch (Throwable t) { log(p, t); } }
    }

    public void fireQuit(PlayerQuitEvent e) {
        for (Plugin p : plugins) { try { p.onPlayerQuit(e); } catch (Throwable t) { log(p, t); } }
    }

    public void fireBlockChange(BlockChangeEvent e) {
        for (Plugin p : plugins) { try { p.onBlockChange(e); } catch (Throwable t) { log(p, t); } }
    }

    public void disableAll() {
        for (Plugin p : plugins) {
            try { p.onDisable(); } catch (Throwable ignored) {}
        }
    }

    private void log(Plugin p, Throwable t) {
        System.out.println("[plugins] " + p.getName() + " threw in event handler: " + t);
    }
}
