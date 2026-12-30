package net.openvoxel.server;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.engine.entity.PlayerEntity;
import net.openvoxel.server.api.Location;
import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.Ui;

/**
 * Server-internal Player implementation. All the plumbing the server wires
 * into a player lives here, behind the {@link Player} interface plugins
 * see. Never referenced by plugin code.
 */
class PlayerImpl implements Player {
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
    public volatile java.util.function.BiConsumer<Player, Ui> uiSink;
    /** Server-side give: adds to the inventory, drops overflow at the
     *  player's feet; returns the count that did NOT fit (0 = all given). */
    public volatile java.util.function.BiFunction<Player, net.openvoxel.engine.item.ItemStack, Integer> giveSink;
    public volatile java.util.function.Consumer<Player> uiCloseSink;
    public volatile java.util.function.BiConsumer<Player, UiUpdate> uiUpdateSink;
    /** Pushes a game-mode change to this player's client (GAME_MODE
     *  packet). Wired by the server (internal); null-safe. */
    public volatile java.util.function.BiConsumer<Player, Integer> gameModeSink;
    /** Authoritative health set (setHealth). Wired by the server (internal). */
    public volatile java.util.function.BiConsumer<Player, Float> healthSink;
    /** Heal path (fires EntityRegainHealthEvent). Wired by the server. */
    public volatile java.util.function.BiConsumer<Player, Float> healSink;
    /** Live pose bits (Protocol.POSE_*). Wired by the server (internal). */
    public volatile java.util.function.ToIntFunction<Player> poseSink;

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

    PlayerImpl(String name, String uuid, String address) {
        this.name = name;
        this.uuid = uuid;
        this.address = address;
    }

    /** Server-internal: attach the world entity once the join completes. */
    void attachEntity(PlayerEntity entity) {
        this.entity = entity;
    }

    @Override public String getName() { return name; }
    @Override public String getUuid() { return uuid; }
    @Override public String getAddress() { return address; }

    @Override public void sendMessage(String message) {
        java.util.function.Consumer<String> sink = messageSink;
        if (sink != null && message != null) sink.accept(message);
    }

    @Override public PlayerEntity getEntity() { return entity; }

    // ---- items ----

    @Override public net.openvoxel.engine.item.Inventory getInventory() {
        return entity != null ? entity.inventory() : null;
    }

    @Override public net.openvoxel.engine.item.ItemStack getMainHand() {
        return entity != null ? entity.mainHand() : null;
    }

    @Override public void setMainHand(net.openvoxel.engine.item.ItemStack stack) {
        if (entity != null) entity.setMainHand(stack);
    }

    @Override public net.openvoxel.engine.item.ItemStack getOffHand() {
        return entity != null ? entity.offHand() : null;
    }

    @Override public void setOffHand(net.openvoxel.engine.item.ItemStack stack) {
        if (entity != null) entity.setOffHand(stack);
    }

    @Override public int giveItem(net.openvoxel.engine.item.ItemStack stack) {
        if (stack == null) return 0;
        java.util.function.BiFunction<Player, net.openvoxel.engine.item.ItemStack, Integer> sink = giveSink;
        if (sink != null) return sink.apply(this, stack);
        net.openvoxel.engine.item.Inventory inv = getInventory();
        return inv != null ? inv.add(stack) : stack.count();
    }

    // ---- position & health ----

    @Override public Location getLocation() {
        PlayerEntity e = entity;
        if (e == null) return new Location(0, 0, 0);
        return new Location(e.position.x, e.position.y, e.position.z, e.yaw, e.pitch);
    }

    @Override public void setLocation(Location location) {
        if (location == null) return;
        java.util.function.Function<Location, Location> gate = teleportGate;
        if (gate != null) {
            location = gate.apply(location);
            if (location == null) return; // teleport cancelled by a plugin
        }
        // Sanity-clamp AFTER the gate: a PlayerTeleportEvent#setTo redirect
        // is plugin-supplied and just as untrusted as the original target.
        final double LIMIT = GameServer.POSITION_LIMIT;
        location.setX(clampFinite(location.getX(), LIMIT));
        location.setZ(clampFinite(location.getZ(), LIMIT));
        double y = location.getY();
        location.setY(Double.isFinite(y)
                ? Math.max(GameServer.PLAYER_Y_MIN, Math.min(GameServer.PLAYER_Y_MAX, y))
                : GameServer.PLAYER_Y_MAX / 2);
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

    @Override public double getX() { return entity != null ? entity.position.x : 0; }
    @Override public double getY() { return entity != null ? entity.position.y : 0; }
    @Override public double getZ() { return entity != null ? entity.position.z : 0; }
    @Override public float getHealth() { return entity != null ? entity.health : 0f; }
    @Override public float getMaxHealth() { return entity != null ? entity.maxHealth : 0f; }
    @Override public boolean isDead() { return entity != null && entity.dead; }

    @Override public void setHealth(float health) {
        java.util.function.BiConsumer<Player, Float> sink = healthSink;
        if (sink != null) { sink.accept(this, health); return; }
        PlayerEntity e = entity;
        if (e != null) e.health = Math.max(0f, Math.min(e.maxHealth, health));
    }

    @Override public void heal(float amount) {
        java.util.function.BiConsumer<Player, Float> sink = healSink;
        if (sink != null) { sink.accept(this, amount); return; }
        PlayerEntity e = entity;
        if (e != null && amount > 0f) {
            e.health = Math.min(e.maxHealth, e.health + amount);
        }
    }

    // ---- pose ----

    @Override public boolean isSneaking() {
        java.util.function.ToIntFunction<Player> sink = poseSink;
        return sink != null
                && (sink.applyAsInt(this) & net.openvoxel.engine.net.Protocol.POSE_CROUCH) != 0;
    }

    @Override public boolean isSprinting() {
        java.util.function.ToIntFunction<Player> sink = poseSink;
        return sink != null
                && (sink.applyAsInt(this) & net.openvoxel.engine.net.Protocol.POSE_SPRINT) != 0;
    }

    // ---- riding ----

    @Override public boolean startRiding(Entity vehicle) {
        java.util.function.BiFunction<Player, Entity, Boolean> sink = rideSink;
        return sink != null && sink.apply(this, vehicle);
    }

    @Override public void stopRiding() {
        java.util.function.Consumer<Player> sink = dismountSink;
        if (sink != null) sink.accept(this);
    }

    @Override public Entity getVehicle() {
        PlayerEntity e = entity;
        return e != null ? e.getVehicle() : null;
    }

    @Override public boolean isInsideVehicle() { return getVehicle() != null; }

    // ---- sitting (no vehicle) ----

    @Override public void setSitting(boolean sitting) {
        java.util.function.BiConsumer<Player, Boolean> sink = sitSink;
        if (sink != null) sink.accept(this, sitting);
    }

    @Override public boolean isSitting() {
        PlayerEntity e = entity;
        return e != null && e.isSitting();
    }

    // ---- server-driven UI ----

    @Override public void openUi(Ui ui) {
        java.util.function.BiConsumer<Player, Ui> sink = uiSink;
        if (sink != null && ui != null) sink.accept(this, ui);
    }

    @Override public void closeUi() {
        java.util.function.Consumer<Player> sink = uiCloseSink;
        if (sink != null) sink.accept(this);
    }

    @Override public void updateUi(String elementId, String text, String value) {
        java.util.function.BiConsumer<Player, UiUpdate> sink = uiUpdateSink;
        if (sink != null && elementId != null && !elementId.isEmpty()) {
            sink.accept(this, new UiUpdate(elementId, text, value));
        }
    }

    // ---- game mode ----

    @Override public int getGameMode() {
        PlayerEntity e = entity;
        return e != null ? e.gameMode : net.openvoxel.engine.net.Protocol.MODE_SURVIVAL;
    }

    @Override public void setGameMode(int mode) {
        PlayerEntity e = entity;
        if (e == null) return;
        e.gameMode = mode;
        java.util.function.BiConsumer<Player, Integer> sink = gameModeSink;
        if (sink != null) sink.accept(this, mode);
    }

    @Override public String toString() { return name; }
}
