package net.openvoxel.server.plugin;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.engine.entity.PlayerEntity;

/**
 * A connected player, as seen by plugins. Identity is fixed; world state
 * (position, health) is read live from the player's entity, which is
 * attached once the join completes.
 *
 * <p>You never construct this — the server hands you instances through
 * events ({@code PlayerJoinEvent#getPlayer()}), commands (the
 * {@code sender} argument), and {@link VoxelServer#getOnlinePlayers()}.
 *
 * <p>Common recipes:
 * <pre>{@code
 * player.sendMessage("Welcome!");
 * player.setLocation(new Location(0, 80, 0));
 * player.setSitting(true);                 // sit pose, frozen; sneak stands
 * player.startRiding(someEntity);          // mount a vehicle entity
 * }</pre>
 */
public class Player {
    private final String name;
    private final String uuid;
    private final String address;
    /** World entity; null until spawned. Set by the server. */
    volatile PlayerEntity entity;
    /** Delivers a chat line to just this player. Wired by the server (internal). */
    public volatile java.util.function.Consumer<String> messageSink;
    /** Pushes a force-position to this player's client. Wired by the
     *  server (internal); null-safe. */
    public volatile java.util.function.Consumer<Location> teleportSink;
    /** Veto/redirect point for setLocation: returns the location to apply
     *  (possibly replaced by a PlayerTeleportEvent handler), or null to
     *  cancel the teleport. Wired by the server (internal); null-safe. */
    public volatile java.util.function.Function<Location, Location> teleportGate;
    /** Mount/dismount plumbing. Wired by the server (internal); null-safe. */
    public volatile java.util.function.BiFunction<Player, Entity, Boolean> rideSink;
    public volatile java.util.function.Consumer<Player> dismountSink;
    /** Sit/stand plumbing. Wired by the server (internal); null-safe. */
    public volatile java.util.function.BiConsumer<Player, Boolean> sitSink;
    /** Server-UI plumbing. Wired by the server (internal); null-safe. */
    public volatile java.util.function.BiConsumer<Player, net.openvoxel.server.plugin.ui.Ui> uiSink;
    public volatile java.util.function.Consumer<Player> uiCloseSink;
    public volatile java.util.function.BiConsumer<Player, UiUpdate> uiUpdateSink;

    /** One in-place edit to the player's open server UI. A null field
     *  means "leave unchanged". */
    public static final class UiUpdate {
        public final String elementId;
        public final String text;   // label/button text, null = unchanged
        public final String value;  // field text / toggle state / choice
                                    // option / progress fraction, null = unchanged
        public UiUpdate(String elementId, String text, String value) {
            this.elementId = elementId;
            this.text = text;
            this.value = value;
        }
    }

    public Player(String name, String uuid, String address) {
        this.name = name;
        this.uuid = uuid;
        this.address = address;
    }

    /** The player's exact username. */
    public String getName() { return name; }
    /** The player's account UUID string (hex, no dashes). */
    public String getUuid() { return uuid; }
    /** The remote address the player connected from. */
    public String getAddress() { return address; }

    /** Server-internal: attach the world entity once the join completes. */
    public void attachEntity(PlayerEntity entity) {
        this.entity = entity;
    }

    /** Sends a chat line to just this player. Silently dropped before the
     *  join completes (the handshake must stay clean). */
    public void sendMessage(String message) {
        java.util.function.Consumer<String> sink = messageSink;
        if (sink != null && message != null) sink.accept(message);
    }

    /** The player's world entity (position, health, dead flag). Null if
     *  the player hasn't finished joining. Advanced: prefer the Player
     *  methods over poking the entity directly. */
    public PlayerEntity getEntity() { return entity; }

    /** Live position + facing (a copy). Changes to the returned object do
     *  NOT move the player — use {@link #setLocation(Location)} for that. */
    public Location getLocation() {
        PlayerEntity e = entity;
        if (e == null) return new Location(0, 0, 0);
        return new Location(e.position.x, e.position.y, e.position.z, e.yaw, e.pitch);
    }

    /** Teleports the player: fires PlayerTeleportEvent (cancellable,
     *  re-targetable), moves the entity server-side, and pushes a
     *  force-position to their client. */
    public void setLocation(Location location) {
        if (location == null) return;
        java.util.function.Function<Location, Location> gate = teleportGate;
        if (gate != null) {
            location = gate.apply(location);
            if (location == null) return; // teleport cancelled by a plugin
        }
        // Sanity-clamp AFTER the gate: a PlayerTeleportEvent#setTo redirect
        // is plugin-supplied and just as untrusted as the original target.
        final double LIMIT = net.openvoxel.server.GameServer.POSITION_LIMIT;
        location.setX(clampFinite(location.getX(), LIMIT));
        location.setZ(clampFinite(location.getZ(), LIMIT));
        double y = location.getY();
        location.setY(Double.isFinite(y) ? Math.max(-64, Math.min(320, y)) : 80);
        PlayerEntity e = entity;
        if (e != null) {
            e.position.set(location.getX(), location.getY(), location.getZ());
            e.yaw = location.getYaw();
            e.pitch = location.getPitch();
        }
        java.util.function.Consumer<Location> sink = teleportSink;
        if (sink != null) sink.accept(location);
    }

    private static double clampFinite(double v, double limit) {
        if (!Double.isFinite(v)) return 0;
        return Math.max(-limit, Math.min(limit, v));
    }

    /** Feet X coordinate (0 while the join is in flight). */
    public double getX() { return entity != null ? entity.position.x : 0; }
    /** Feet Y coordinate. */
    public double getY() { return entity != null ? entity.position.y : 0; }
    /** Feet Z coordinate. */
    public double getZ() { return entity != null ? entity.position.z : 0; }
    /** Current health in hearts, 0..20. */
    public float getHealth() { return entity != null ? entity.health : 0f; }
    /** True while the death screen is up (respawn clears it). */
    public boolean isDead() { return entity != null && entity.dead; }

    // ---- riding ----

    /** Mounts a vehicle entity (fires EntityMountEvent; cancellable).
     *  While riding, the player sits at the vehicle's seat, movement input
     *  is suspended, and sneak dismounts.
     *  <pre>{@code
     *  Entity seat = VoxelServer.spawnFallingBlock(x, y + 1, z,
     *          VoxelServer.blockState("sand"));
     *  if (seat != null) player.startRiding(seat);
     *  }</pre>
     *  @param vehicle any live entity (a falling block, another player, ...)
     *  @return false when refused (event cancelled or the link impossible) */
    public boolean startRiding(Entity vehicle) {
        java.util.function.BiFunction<Player, Entity, Boolean> sink = rideSink;
        return sink != null && sink.apply(this, vehicle);
    }

    /** Dismounts from the current vehicle (no-op when not riding).
     *  Fires EntityDismountEvent. */
    public void stopRiding() {
        java.util.function.Consumer<Player> sink = dismountSink;
        if (sink != null) sink.accept(this);
    }

    /** The entity this player is riding, or null. */
    public Entity getVehicle() {
        PlayerEntity e = entity;
        return e != null ? e.getVehicle() : null;
    }

    /** True while riding any vehicle entity. */
    public boolean isInsideVehicle() { return getVehicle() != null; }

    // ---- sitting (no vehicle) ----

    /** Sits the player down where they stand (fires no event — furniture
     *  plugins decide who may sit). While sitting, movement is frozen and
     *  everyone sees the sitting pose; sneak stands up. Sitting while
     *  riding first dismounts. */
    public void setSitting(boolean sitting) {
        java.util.function.BiConsumer<Player, Boolean> sink = sitSink;
        if (sink != null) sink.accept(this, sitting);
    }

    /** Seated with no vehicle (riding returns false here — see
     *  {@link #isInsideVehicle()}). */
    public boolean isSitting() {
        PlayerEntity e = entity;
        return e != null && e.isSitting();
    }

    // ---- server-driven UI ----

    /** Shows a server-driven UI on this player's client (protocol v9;
     *  declarative, capped -- see {@code plugin.ui.Ui}). Replaces any UI
     *  they already have open. Interactions arrive as PlayerUiEvent. */
    public void openUi(net.openvoxel.server.plugin.ui.Ui ui) {
        java.util.function.BiConsumer<Player, net.openvoxel.server.plugin.ui.Ui> sink = uiSink;
        if (sink != null && ui != null) sink.accept(this, ui);
    }

    /** Closes this player's server-driven UI (no-op when none is open).
     *  Server-initiated closes do NOT fire a "close" PlayerUiEvent. */
    public void closeUi() {
        java.util.function.Consumer<Player> sink = uiCloseSink;
        if (sink != null) sink.accept(this);
    }

    /** Updates one element of this player's open server UI in place:
     *  retitle a label/button, set a text field's contents, flip a
     *  toggle, reselect a choice option, or move a progress bar.
     *  Null = leave that aspect unchanged. No-op when nothing is open
     *  or the id doesn't exist client-side. */
    public void updateUi(String elementId, String text, String value) {
        java.util.function.BiConsumer<Player, UiUpdate> sink = uiUpdateSink;
        if (sink != null && elementId != null && !elementId.isEmpty()) {
            sink.accept(this, new UiUpdate(elementId, text, value));
        }
    }

    @Override public String toString() { return name; }
}
