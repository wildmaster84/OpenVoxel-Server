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
