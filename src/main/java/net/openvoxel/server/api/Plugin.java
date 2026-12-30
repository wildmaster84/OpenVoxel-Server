package net.openvoxel.server.api;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

/**
 * Base class for dedicated-server plugins. Drop a jar into the server's
 * plugins/ directory with a {@code plugin.yml} inside (see
 * {@link PluginMeta} for the fields; legacy {@code plugin.properties} with
 * name=/main= still loads). The integrated singleplayer server never loads
 * plugins -- this API is dedicated-server only.
 *
 * <p>Everything a plugin can do is reachable through {@link VoxelServer}
 * (static, Bukkit-style) or the {@link Server} handle from
 * {@link #getServer()}. Note {@code getServer()} is null until
 * {@link #onEnable()} -- use {@code VoxelServer} from constructors, field
 * initializers, and static contexts.
 *
 * <p>Events: implement {@code net.openvoxel.server.api.event.Listener}
 * on your main class (or any helper), annotate methods with
 * {@code @EventHandler}, and register in onEnable:
 * <pre>{@code
 * public class MyPlugin extends Plugin implements Listener {
 *     @Override public void onEnable() {
 *         saveDefaultConfig(); // writes plugins/MyPlugin/config.yml once
 *         VoxelServer.getPluginManager().registerEvents(this, this);
 *         VoxelServer.getCommandManager().register("hello", "Say hi",
 *                 (sender, args) -> sender.sendMessage("Hello!"), this);
 *     }
 *
 *     @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
 *     public void onPlace(BlockPlaceEvent e) {
 *         if (protectedRegion(e.getX(), e.getY(), e.getZ()))
 *             e.setCancelled(true);
 *     }
 * }
 * }</pre>
 *
 * <p>Threading: player/block/chat events fire on the connection's thread;
 * liquid-flow and chunk events fire on the sim/chunk threads. Keep
 * handlers fast and thread-safe; do blocking work (I/O, web, database)
 * through {@link Scheduler#runAsync} and hand results back to the sim
 * thread with {@link Scheduler#runLater} for world access.
 */
public abstract class Plugin {
    private Server server;
    private PluginMeta meta;
    private PluginLogger logger = new PluginLogger("unknown");
    private File dataFolder;
    private File configFile;
    private YamlConfig config;

    /** Called once after the plugin is constructed and registered. */
    public void onEnable() {}

    /** Called on server shutdown. Handlers are unregistered first. */
    public void onDisable() {}

    // ---------- context ----------

    /** The server this plugin runs on. Null before onEnable. */
    protected final Server getServer() { return server; }

    public final String getName() { return meta != null ? meta.getName() : "unknown"; }

    /**
     * Registers a custom item owned by this plugin. Texture/model paths
     * are resources inside the plugin jar — the server pushes them to
     * clients at join (protocol v14):
     * <pre>{@code registerItem("sword")
     *         .texture("assets/sword.png")
     *         .maxStack(1)
     *         .register();}</pre>
     * Call from {@link #onEnable()} so the item exists before anyone joins.
     */
    protected final net.openvoxel.server.api.item.ItemDef registerItem(String name) {
        return server.registerItem(this, name);
    }

    /**
     * Registers a custom block owned by this plugin. Model paths are
     * resources inside the plugin jar - the server pushes them to clients
     * at join (protocol v16):
     * <pre>{@code registerBlock("potato")
     *         .models("models/blocks/potato_0.json",
     *                 "models/blocks/potato_1.json")
     *         .solid(false)
     *         .register();}</pre>
     * Call from {@link #onEnable()} so the block exists before anyone joins.
     */
    protected final net.openvoxel.server.api.block.BlockDef registerBlock(String name) {
        return server.registerBlock(this, name);
    }

    /** This plugin's metadata from plugin.yml. */
    public final PluginMeta getDescription() { return meta; }

    /** Logger that prefixes lines with this plugin's name. */
    public final PluginLogger getLogger() { return logger; }

    /** plugins/<PluginName>/ -- this plugin's private data directory. */
    public final File getDataFolder() { return dataFolder; }

    // Called by the plugin loader -- not part of the plugin API.
    public void init(Server s, PluginMeta meta, File dataFolder) {
        this.server = s;
        this.meta = meta;
        this.logger = new PluginLogger(meta.getName());
        this.dataFolder = dataFolder;
        this.configFile = new File(dataFolder, "config.yml");
    }

    // ---------- configuration ----------

    /**
     * This plugin's config (plugins/<Name>/config.yml), loaded lazily on
     * first call. When the jar bundles a /config.yml it becomes the
     * defaults tree: getters fall back to it for keys the user file does
     * not set, so new options survive updates.
     */
    public final YamlConfig getConfig() {
        if (config == null) {
            config = YamlConfig.load(configFile);
            try (InputStream def = getClass().getResourceAsStream("/config.yml")) {
                if (def != null) config.setDefaults(YamlConfig.load(def));
            } catch (Exception e) {
                logger.warning("failed to read bundled default config.yml: " + e.getMessage());
            }
        }
        return config;
    }

    /** Reloads the config from disk, discarding unsaved changes. */
    public final void reloadConfig() {
        config = null;
        getConfig();
    }

    /** Writes the current config to plugins/<Name>/config.yml. */
    public final void saveConfig() {
        try {
            getConfig().save(configFile);
        } catch (IOException e) {
            logger.severe("could not save config.yml", e);
        }
    }

    /** Copies the jar-bundled config.yml to the data folder, but only when
     *  no config exists yet -- call once from onEnable(). */
    public final void saveDefaultConfig() {
        if (configFile.isFile()) return;
        try (InputStream def = getClass().getResourceAsStream("/config.yml")) {
            if (def == null) return;
            dataFolder.mkdirs();
            Files.copy(def, configFile.toPath());
        } catch (IOException e) {
            logger.severe("could not write default config.yml", e);
        }
    }

    /** Reads a file bundled in this plugin's jar (icons and other UI
     *  assets) through the plugin's own classloader. Returns null when
     *  missing or unreadable. Path is jar-relative, e.g.
     *  "icons/terminal.png". */
    public final byte[] getResourceBytes(String path) {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }
}
