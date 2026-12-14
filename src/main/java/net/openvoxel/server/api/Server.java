package net.openvoxel.server.api;

import java.util.List;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.server.api.event.entity.EntityDamageEvent;
import net.openvoxel.server.api.item.ItemDef;

/**
 * What plugins are allowed to do to the server — the complete API surface.
 *
 * <p>You rarely implement or hold this directly: call it through the static
 * {@link VoxelServer} facade ({@code VoxelServer.broadcast("hi")}) or get
 * the instance from {@link Plugin#getServer()} inside your plugin class.
 *
 * <p>Threading: block/entity/world methods must be called from the server
 * thread (event handlers and {@link Scheduler} tasks are already on it).
 * Chat and player lookups are safe from any thread.
 */
public interface Server {

    // ---------- players ----------

    /**
     * All currently connected players.
     * @return a snapshot list; safe to iterate while players join/quit
     */
    List<Player> getOnlinePlayers();

    /**
     * Looks up one online player.
     * @param username exact, case-sensitive username
     * @return the player, or null when nobody by that name is online
     */
    Player getPlayer(String username);

    /**
     * Kicks a player immediately.
     * @param player the online player to kick
     * @param reason shown on their disconnect screen
     */
    void kickPlayer(Player player, String reason);

    /**
     * @return true when the server verifies sessions against the auth
     * server (online mode); false means anyone can join with any name
     */
    boolean isOnlineMode();

    // ---------- services ----------

    /**
     * The event bus — register your {@code Listener} objects here, usually
     * once from {@link Plugin#onEnable()}:
     * <pre>{@code getPluginManager().registerEvents(this, this);}</pre>
     */
    PluginManager getPluginManager();

    /**
     * The command registry — register "/..." handlers here:
     * <pre>{@code getCommandManager().register("heal", "Heal yourself",
     *         (sender, args) -> sender.setHealth(20f), this);}</pre>
     */
    CommandManager getCommandManager();

    /**
     * Server-tick scheduler for delayed and repeating tasks. Runs on the
     * sim thread — safe for world/entity access.
     */
    Scheduler getScheduler();

    // ---------- chat ----------

    /**
     * Sends a system chat line to every connected player.
     * @param message plain text (no sender prefix)
     */
    void broadcast(String message);

    // ---------- particles ----------

    /**
     * Spawns a particle effect on every connected client, driven by the
     * client's particle engine. The style (motion, lifetime, drag, bounce,
     * fade) comes from the named style's JSON shipped with the game
     * ("block_bits", "dust", "orbit_ring", "cloud_puff", "droplet", ...);
     * position, velocity, tint, count, and size are yours — this is the
     * choreographed-spawn path (no built-in randomization), so effects like
     * orbit rings and spirals just re-emit each tick:
     * <pre>{@code
     * double a = angle++;
     * sendParticles("orbit_ring", px + Math.cos(a) * 1.3, py + 1, pz + Math.sin(a) * 1.3,
     *         1, hueToRgb(a), 0, 0, 0, 1);
     * }</pre>
     *
     * @param style particle style id (unknown ids are silently ignored)
     * @param count particles to spawn at this exact position
     * @param color 0xRRGGBB tint, or -1 for the style's own color
     * @param sizeScale 1 = style default; 0.5 half; 2 double
     */
    void sendParticles(String style, double x, double y, double z, int count,
                       int color, double vx, double vy, double vz, double sizeScale);

    // ---------- items ----------

    /**
     * Registers a custom item owned by a plugin (protocol v12 registry
     * sync + v14 asset push). Texture/model paths are resources inside
     * the plugin jar — the server namespaces them and pushes the bytes to
     * clients at join:
     * <pre>{@code registerItem(this, "sword")
     *         .texture("assets/sword.png")   // in the plugin jar
     *         .maxStack(1)
     *         .register();}</pre>
     * Call during {@link Plugin#onEnable()} so the item exists before any
     * player joins. Most plugins prefer {@link Plugin#registerItem(String)}
     * which passes {@code this} for you.
     */
    ItemDef registerItem(Plugin owner, String name);

    // ---------- world ----------

    /**
     * Reads the packed block state at a world position.
     * @return the state; decode the type with {@link #blockName(long)}
     */
    long getBlock(int x, int y, int z);

    /**
     * Sets a block and broadcasts the change to every client.
     * Fires BlockPlaceEvent — a cancelled event leaves the block unchanged.
     * @param state a packed state from {@link #blockState(String)}
     */
    void setBlock(int x, int y, int z, long state);

    /**
     * The packed block state for a named type, with default properties.
     * <pre>{@code long sand = blockState("sand"); setBlock(x, y, z, sand);}</pre>
     * @param typeName registry name ("stone", "water", "oak_log", ...)
     * @return the packed state, or -1 when the name is unknown
     */
    long blockState(String typeName);

    /**
     * The registry name of a packed block state (inverse of
     * {@link #blockState(String)}).
     * @return e.g. "stone", or null for air/unknown
     */
    String blockName(long state);

    // ---------- entities ----------

    /**
     * Live entity lookup by the server-assigned network id (as seen in
     * EntitySpawnEvent or {@link Entity#entityId}).
     * @return the entity, or null when it doesn't exist (anymore)
     */
    Entity getEntity(int entityId);

    /**
     * Applies damage to an entity, routed through EntityDamageEvent so
     * plugins can cancel or adjust it. Players get a health push; lethal
     * damage fires EntityDeathEvent/PlayerDeathEvent.
     * @param entity any live entity
     * @param amount hearts of damage (2 = one heart)
     * @param cause what killed them, for death messages and statistics
     */
    void damage(Entity entity, float amount, EntityDamageEvent.Cause cause);

    /**
     * Spawns a falling-block entity at a cell — the block falls with
     * physics and lands as a solid block. Fires EntitySpawnEvent.
     * @param blockState a packed state from {@link #blockState(String)}
     * @return the entity, or null when cancelled or out of range
     */
    Entity spawnFallingBlock(int x, int y, int z, long blockState);

    // ---------- riding & sitting ----------

    /**
     * Mounts a passenger onto a vehicle. Fires EntityMountEvent
     * (cancellable). While riding, the passenger is locked to the vehicle's
     * seat, their movement input is ignored, and everyone sees the riding
     * pose; pressing sneak dismounts.
     * <pre>{@code
     * Entity seat = spawnFallingBlock(x, y + 1, z, blockState("sand"));
     * if (seat != null) mount(player.getEntity(), seat);
     * }</pre>
     * For players prefer {@link Player#startRiding(Entity)} — it reads
     * better and goes through the same path.
     * @return false when refused (cancelled, dead, or a riding cycle)
     */
    boolean mount(Entity passenger, Entity vehicle);

    /**
     * Dismounts a passenger from whatever it is riding (no-op when not
     * riding). Fires EntityDismountEvent. The rider steps off at the
     * vehicle's position.
     */
    void dismount(Entity passenger);

    /**
     * Sits an entity down with no vehicle (the ground, a chair), or stands
     * it back up. Sitting players are frozen in place and show the sitting
     * pose (distinct from the riding pose); sneak stands up. Sitting while
     * riding first dismounts.
     * <pre>{@code setSitting(player.getEntity(), true);}</pre>
     * For players prefer {@link Player#setSitting(boolean)}.
     */
    void setSitting(Entity entity, boolean sitting);
}
