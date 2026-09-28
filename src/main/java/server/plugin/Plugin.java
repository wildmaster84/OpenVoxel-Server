package server.plugin;

/**
 * Base class for dedicated-server plugins. Drop a jar into the server's
 * plugins/ directory; it must contain plugin.properties with name= and
 * main= (the Plugin subclass). The integrated singleplayer server never
 * loads plugins — this API is dedicated-server only.
 *
 * All hooks are no-ops by default; override what you need. Hooks are
 * invoked on the connection's thread — keep them fast, and do any heavy
 * work on your own thread.
 */
public abstract class Plugin {
    private ServerInterface server;
    private String name = "unknown";

    /** Called once after the plugin is constructed and registered. */
    public void onEnable() {}

    /** Called on server shutdown. */
    public void onDisable() {}

    // ---------- event hooks ----------

    /** A player passed auth and is about to be spawned. Cancel to reject. */
    public void onPlayerJoin(PlayerJoinEvent event) {}

    /** A player disconnected. */
    public void onPlayerQuit(PlayerQuitEvent event) {}

    /** A player is placing or breaking a block. Cancel to deny the edit. */
    public void onBlockChange(BlockChangeEvent event) {}

    // ---------- context ----------

    /** The server this plugin runs on. Null before onEnable. */
    protected final ServerInterface getServer() { return server; }

    public final String getName() { return name; }

    // Called by PluginManager — not part of the plugin API.
    final void init(ServerInterface s, String pluginName) {
        this.server = s;
        this.name = pluginName;
    }
}
