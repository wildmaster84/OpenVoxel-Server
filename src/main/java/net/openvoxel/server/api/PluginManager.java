package net.openvoxel.server.api;

import java.util.List;

import net.openvoxel.server.api.event.Event;
import net.openvoxel.server.api.event.Listener;

/**
 * The plugin container and event bus.
 *
 * <p>Register your {@code Listener} objects here, usually once from
 * {@link Plugin#onEnable()}:
 * <pre>{@code getPluginManager().registerEvents(this, this);}</pre>
 *
 * <p>Handlers run in priority order (LOWEST first, MONITOR last); a
 * handler registered for an event's superclass also receives subclass
 * events. A throwing handler is logged and the dispatch continues — it
 * cannot break the calling tick.
 */
public interface PluginManager {

    /** The plugin API version this server implements. Jars declaring a
     *  NEWER api-version are refused (they may call missing methods);
     *  older ones load with a warning. */
    String API_VERSION = "1.0";

    /** All enabled plugins, in load order. */
    List<Plugin> getPlugins();

    /** Looks up an enabled plugin by name (case-insensitive), or null. */
    Plugin getPlugin(String name);

    /** Registers every {@code @EventHandler} method on the listener.
     *  The plugin argument is the owner: its handlers are dropped when
     *  it is disabled. */
    void registerEvents(Listener listener, Plugin plugin);

    /** Drops every listener, command, and task the plugin owns (on
     *  disable). */
    void unregisterAll(Plugin plugin);

    /** Fires an event to every registered handler, in priority order. */
    void post(Event event);

    /** Fires an event ONLY to handlers owned by one plugin — used for
     *  per-plugin UI events so two plugins' UIs never cross-talk. */
    void postToPlugin(Plugin owner, Event event);
}
