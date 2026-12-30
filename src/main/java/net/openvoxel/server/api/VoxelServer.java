package net.openvoxel.server.api;

import java.util.List;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.server.api.event.entity.EntityDamageEvent;

/**
 * Static access to the running server — the front door of the plugin API,
 * modelled after Bukkit's {@code Bukkit} class. Everything a plugin can do
 * is reachable from here, from any class, at any time after the server has
 * started (including plugin constructors and static initializers, where
 * {@link Plugin#getServer()} is still null).
 *
 * <p>Typical usage:
 * <pre>{@code
 * public class MyPlugin extends Plugin implements Listener {
 *     @Override public void onEnable() {
 *         VoxelServer.getPluginManager().registerEvents(this, this);
 *         VoxelServer.getCommandManager().register("hello", "Say hi",
 *                 (sender, args) -> sender.sendMessage("Hello!"), this);
 *     }
 *
 *     @EventHandler
 *     public void onJoin(PlayerJoinEvent e) {
 *         VoxelServer.broadcast(e.getPlayer().getName() + " joined!");
 *     }
 * }
 * }</pre>
 *
 * <p>Prefer {@code VoxelServer} for quick lookups and one-liners; use the
 * {@link Server} handle ({@link #getServer()} or
 * {@link Plugin#getServer()}) when passing the server around as a value.
 */
public final class VoxelServer {

    /** Ticks in one in-game day (20 minutes at 20 tps). */
    public static final int DAY_TICKS = Server.DAY_TICKS;
    /** Server ticks per second. */
    public static final int TICKS_PER_SECOND = Server.TICKS_PER_SECOND;
    /** Weather: the random day cycle owns the weather. */
    public static final int WEATHER_AUTO = Server.WEATHER_AUTO;
    /** Weather: clear skies. */
    public static final int WEATHER_CLEAR = Server.WEATHER_CLEAR;
    /** Weather: rain (snows on cold biomes). */
    public static final int WEATHER_RAIN = Server.WEATHER_RAIN;
    /** Weather: snow everywhere. */
    public static final int WEATHER_SNOW = Server.WEATHER_SNOW;

    private static volatile Server server;

    private VoxelServer() {}

    /** Internal: wired by the server core at startup, before plugins load. */
    public static void setInstance(Server impl) {
        server = impl;
    }

    /** The full API surface of the running server. */
    public static Server getServer() {
        return server;
    }

    // ---------- players ----------

    /** Every player currently online (snapshot; safe to iterate). */
    public static List<Player> getOnlinePlayers() {
        return server.getOnlinePlayers();
    }

    /** The online player with this exact username, or null. */
    public static Player getPlayer(String username) {
        return server.getPlayer(username);
    }

    /** Kicks a player with a reason shown on their disconnect screen. */
    public static void kickPlayer(Player player, String reason) {
        server.kickPlayer(player, reason);
    }

    /** true when players authenticate against the auth server (online mode). */
    public static boolean isOnlineMode() {
        return server.isOnlineMode();
    }

    // ---------- server info ----------

    /** The server's player cap. */
    public static int getMaxPlayers() { return server.getMaxPlayers(); }

    /** The TCP port the server listens on (-1 before start). */
    public static int getPort() { return server.getPort(); }

    /** Milliseconds since the server started. */
    public static long getUptimeMillis() { return server.getUptimeMillis(); }

    /** The game mode fresh players get: 0 = survival, 1 = creative. */
    public static int getDefaultGameMode() { return server.getDefaultGameMode(); }

    /** Sets the game mode players get when they join from now on. */
    public static void setDefaultGameMode(int mode) { server.setDefaultGameMode(mode); }

    // ---------- time ----------

    /** The world clock in ticks, 0..DAY_TICKS (0 sunrise, 6000 noon,
     *  12000 sunset, 18000 midnight). */
    public static long getTime() { return server.getTime(); }

    /** Sets the time of day (ticks, wrapped) and pushes it to every player. */
    public static void setTime(long ticks) { server.setTime(ticks); }

    /** The current in-game day number. */
    public static int getDay() { return server.getDay(); }

    // ---------- weather ----------

    /** The forced weather form, or WEATHER_AUTO (-1) when the random day
     *  cycle is in charge. */
    public static int getWeather() { return server.getWeather(); }

    /** Forces the weather (WEATHER_CLEAR / RAIN / SNOW) or hands it back to
     *  the random cycle (WEATHER_AUTO). Pushes to every player immediately. */
    public static void setWeather(int weather) { server.setWeather(weather); }

    /** The weather form a column is getting right now. */
    public static int getWeatherAt(double x, double z) {
        return server.getWeatherAt(x, z);
    }

    /** Sky cloud cover, 0..1. */
    public static float getCloudCover() { return server.getCloudCover(); }

    // ---------- world info ----------

    /** The world seed. */
    public static long getSeed() { return server.getSeed(); }

    /** True when the chunk is resident in memory (does not generate). */
    public static boolean isChunkLoaded(int chunkX, int chunkZ) {
        return server.isChunkLoaded(chunkX, chunkZ);
    }

    /** The biome name at a column ("plains", "snowy_taiga", ...), or null. */
    public static String getBiome(double x, double z) { return server.getBiome(x, z); }

    /** The precipitation this column's biome gets when it storms:
     *  WEATHER_CLEAR / WEATHER_RAIN / WEATHER_SNOW. */
    public static int getPrecipitationAt(double x, double z) {
        return server.getPrecipitationAt(x, z);
    }

    // ---------- services ----------

    /** Event registration and dispatch. */
    public static PluginManager getPluginManager() {
        return server.getPluginManager();
    }

    /** Command registration; commands are dispatched from chat with "/". */
    public static CommandManager getCommandManager() {
        return server.getCommandManager();
    }

    /** Repeating/delayed task scheduling on the server thread. */
    public static Scheduler getScheduler() {
        return server.getScheduler();
    }

    // ---------- chat ----------

    /** Sends a server (system) chat message to every player. */
    public static void broadcast(String message) {
        server.broadcast(message);
    }

    /** Spawns a particle effect on every client (see Server#sendParticles). */
    public static void sendParticles(String style, double x, double y, double z, int count,
                                     int color, double vx, double vy, double vz, double sizeScale) {
        server.sendParticles(style, x, y, z, count, color, vx, vy, vz, sizeScale);
    }

    // ---------- world ----------

    /** The block state at a world position (see {@link #blockState}). */
    public static long getBlock(int x, int y, int z) {
        return server.getBlock(x, y, z);
    }

    /** Sets the block at a world position and broadcasts the change.
     *  Fires BlockPlaceEvent; a cancelled event leaves the block unchanged. */
    public static void setBlock(int x, int y, int z, long state) {
        server.setBlock(x, y, z, state);
    }

    /** The packed block state for a type name ("stone", "sand", ...),
     *  with default properties. */
    public static long blockState(String typeName) {
        return server.blockState(typeName);
    }

    /** The type name of a packed block state (inverse of blockState). */
    public static String blockName(long state) {
        return server.blockName(state);
    }

    // ---------- entities ----------

    /** The live entity with this network id, or null. */
    public static Entity getEntity(int entityId) {
        return server.getEntity(entityId);
    }

    /** Deals damage to an entity (fires EntityDamageEvent; cancellable). */
    public static void damage(Entity entity, float amount, EntityDamageEvent.Cause cause) {
        server.damage(entity, amount, cause);
    }

    /** Spawns a ground item drop at a block position (fires EntitySpawnEvent).
     *  Returns the drop entity, or null when cancelled. */
    public static Entity dropItem(int x, int y, int z,
                                  net.openvoxel.engine.item.ItemStack stack) {
        return server.dropItem(x, y, z, stack);
    }

    /** Spawns a ground item drop at an exact position with a velocity
     *  (blocks/second). Returns the drop entity, or null when cancelled. */
    public static Entity dropItem(double x, double y, double z,
                                  net.openvoxel.engine.item.ItemStack stack,
                                  double vx, double vy, double vz) {
        return server.dropItem(x, y, z, stack, vx, vy, vz);
    }

    // ---------- block entities & containers ----------

    /** The block entity at a position (a chest's inventory, ...), or null. */
    public static net.openvoxel.engine.world.blockentity.BlockEntity getBlockEntity(
            int x, int y, int z) {
        return server.getBlockEntity(x, y, z);
    }

    /** The container block entity at a position, or null when the block is
     *  not a container. */
    public static net.openvoxel.engine.world.blockentity.ContainerBlockEntity getContainer(
            int x, int y, int z) {
        return server.getContainer(x, y, z);
    }

    /** Opens a container's window on a player's client (no reach check;
     *  ContainerOpenEvent still fires). Returns true when it opened. */
    public static boolean openContainer(Player player, int x, int y, int z) {
        return server.openContainer(player, x, y, z);
    }

    // ---------- recipes ----------

    /** Every registered crafting recipe. */
    public static java.util.List<net.openvoxel.engine.crafting.Recipe> getRecipes() {
        return server.getRecipes();
    }

    /** One recipe by id, or null. */
    public static net.openvoxel.engine.crafting.Recipe getRecipe(String id) {
        return server.getRecipe(id);
    }

    /** Registers a crafting recipe at runtime and pushes the recipe book to
     *  every online player. Returns false when the id is already taken. */
    public static boolean registerRecipe(net.openvoxel.engine.crafting.Recipe recipe) {
        return server.registerRecipe(recipe);
    }

    /** Spawns a falling-block entity at the cell (fires EntitySpawnEvent).
     *  Returns the entity, or null when cancelled/out of range. */
    public static Entity spawnFallingBlock(int x, int y, int z, long blockState) {
        return server.spawnFallingBlock(x, y, z, blockState);
    }

    // ---------- riding & sitting ----------

    /** Mounts a passenger onto a vehicle (fires EntityMountEvent;
     *  cancellable). While riding, the passenger is locked to the vehicle's
     *  seat and shows the riding pose; sneak dismounts.
     *  Returns false when the mount was refused. */
    public static boolean mount(Entity passenger, Entity vehicle) {
        return server.mount(passenger, vehicle);
    }

    /** Dismounts a passenger from whatever it is riding (fires
     *  EntityDismountEvent). No-op when not riding. */
    public static void dismount(Entity passenger) {
        server.dismount(passenger);
    }

    /** Sits an entity down with no vehicle, or stands it back up. Sitting
     *  players are frozen in place and show the sitting pose; sneak stands
     *  up. Sitting while riding first dismounts. */
    public static void setSitting(Entity entity, boolean sitting) {
        server.setSitting(entity, sitting);
    }
}
