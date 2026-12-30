package net.openvoxel.server.api;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.engine.entity.PlayerEntity;
import net.openvoxel.engine.item.Inventory;
import net.openvoxel.engine.item.ItemStack;

/**
 * A connected player, as seen by plugins. Identity is fixed; world state
 * (position, health) is read live from the player's entity, which is
 * attached once the join completes.
 *
 * <p>You never construct or implement this — the server hands you instances
 * through events ({@code PlayerJoinEvent#getPlayer()}), commands (the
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
public interface Player {

    // ---------- identity ----------

    /** The player's exact username. */
    String getName();

    /** The player's account UUID string (hex, no dashes). */
    String getUuid();

    /** The remote address the player connected from. */
    String getAddress();

    /** Sends a chat line to just this player. Silently dropped before the
     *  join completes (the handshake must stay clean). */
    void sendMessage(String message);

    /** This player's game mode (net.openvoxel.engine.net.Protocol
     *  MODE_SURVIVAL / MODE_CREATIVE). Survival until the server says
     *  otherwise; the server enforces it on the wire (CREATIVE_SET_HELD
     *  from a survival player is rejected no matter what the client does). */
    int getGameMode();

    /** Sets the game mode and pushes it to the client live. Trusted
     *  (plugin/command code only) — this is the authority path, not a gate:
     *  the built-in /gamemode command decides who may call it. */
    void setGameMode(int mode);

    /** The player's world entity (position, health, dead flag). Null if
     *  the player hasn't finished joining. Advanced: prefer the Player
     *  methods over poking the entity directly. */
    PlayerEntity getEntity();

    // ---------- items ----------

    /** The 50-slot storage inventory, or null when not spawned. */
    Inventory getInventory();

    /** Stack in the main hand (= first hotbar slot); null when empty/unspawned. */
    ItemStack getMainHand();

    void setMainHand(ItemStack stack);

    ItemStack getOffHand();

    void setOffHand(ItemStack stack);

    /** Gives a stack: fills the inventory, drops the overflow at the
     *  player's feet. Returns the count that did NOT fit (0 = all given). */
    int giveItem(ItemStack stack);

    // ---------- position & health ----------

    /** Live position + facing (a copy). Changes to the returned object do
     *  NOT move the player — use {@link #setLocation(Location)} for that. */
    Location getLocation();

    /** Teleports the player: fires PlayerTeleportEvent (cancellable,
     *  re-targetable), moves the entity server-side, and pushes a
     *  force-position to their client. */
    void setLocation(Location location);

    /** Feet X coordinate (0 while the join is in flight). */
    double getX();

    /** Feet Y coordinate. */
    double getY();

    /** Feet Z coordinate. */
    double getZ();

    /** Current health in hearts, 0..20. */
    float getHealth();

    /** The player's maximum health (20 by default). */
    float getMaxHealth();

    /** Sets health directly, clamped to 0..{@link #getMaxHealth()}, and
     *  pushes it to the client. Setting 0 kills the player through the
     *  normal damage path (EntityDamageEvent with Cause.PLUGIN, then the
     *  death events). No-op when the player is dead or not spawned. */
    void setHealth(float health);

    /** Heals the player by an amount, clamped to max health. Fires
     *  EntityRegainHealthEvent (Reason.CUSTOM, cancellable, amount
     *  adjustable) and pushes the new health to the client. */
    void heal(float amount);

    /** True while the death screen is up (respawn clears it). */
    boolean isDead();

    // ---------- pose ----------

    /** True while the player is crouching (shift held). */
    boolean isSneaking();

    /** True while the player is sprinting. */
    boolean isSprinting();

    // ---------- riding ----------

    /** Mounts a vehicle entity (fires EntityMountEvent; cancellable).
     *  While riding, the player sits at the vehicle's seat, movement input
     *  is suspended, and sneak dismounts.
     *  @return false when refused (event cancelled or the link impossible) */
    boolean startRiding(Entity vehicle);

    /** Dismounts from the current vehicle (no-op when not riding).
     *  Fires EntityDismountEvent. */
    void stopRiding();

    /** The entity this player is riding, or null. */
    Entity getVehicle();

    /** True while riding any vehicle entity. */
    boolean isInsideVehicle();

    // ---------- sitting (no vehicle) ----------

    /** Sits the player down where they stand (fires no event — furniture
     *  plugins decide who may sit). While sitting, movement is frozen and
     *  everyone sees the sitting pose; sneak stands up. Sitting while
     *  riding first dismounts. */
    void setSitting(boolean sitting);

    /** Seated with no vehicle (riding returns false here — see
     *  {@link #isInsideVehicle()}). */
    boolean isSitting();

    // ---------- server-driven UI ----------

    /** Shows a server-driven UI on this player's client (protocol v9;
     *  declarative, capped — see {@link Ui}). Replaces any UI they
     *  already have open. Interactions arrive as PlayerUiEvent. */
    void openUi(Ui ui);

    /** Closes this player's server-driven UI (no-op when none is open).
     *  Server-initiated closes do NOT fire a "close" PlayerUiEvent. */
    void closeUi();

    /** Updates one element of this player's open server UI in place:
     *  retitle a label/button, set a text field's contents, flip a
     *  toggle, reselect a choice option, or move a progress bar.
     *  Null = leave that aspect unchanged. No-op when nothing is open
     *  or the id doesn't exist client-side. */
    void updateUi(String elementId, String text, String value);
}
