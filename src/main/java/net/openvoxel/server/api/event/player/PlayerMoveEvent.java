package net.openvoxel.server.api.event.player;

import net.openvoxel.server.api.Location;
import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.Cancellable;

/**
 * A player's state changed — position, facing, OR pose (sneak/sprint
 * toggle) — before the server accepts it. Sneak/sprint edges ride this
 * event (they arrive in the same position packet): compare isSneaking()
 * to wasSneaking() to detect a toggle. Cancel to reject the whole update:
 * the server keeps the old position AND pose, snaps the client back, and
 * does not relay anything to other clients. Fired on every packet that
 * actually changes something — keep handlers cheap.
 */
public class PlayerMoveEvent extends PlayerEvent implements Cancellable {
    private final Location from;
    private final Location to;
    private final boolean wasSneaking, isSneaking;
    private final boolean wasSprinting, isSprinting;
    private boolean cancelled;

    public PlayerMoveEvent(Player player, Location from, Location to,
                           boolean wasSneaking, boolean isSneaking,
                           boolean wasSprinting, boolean isSprinting) {
        super(player);
        this.from = from;
        this.to = to;
        this.wasSneaking = wasSneaking; this.isSneaking = isSneaking;
        this.wasSprinting = wasSprinting; this.isSprinting = isSprinting;
    }

    /** Position/facing-only update with no pose transition (teleports). */
    public PlayerMoveEvent(Player player, Location from, Location to) {
        this(player, from, to, false, false, false, false);
    }

    public Location getFrom() { return from; }
    public Location getTo() { return to; }

    /** Sneak state before this update (the pose flags ride position packets). */
    public boolean wasSneaking() { return wasSneaking; }
    /** Sneak state the player is switching to. */
    public boolean isSneaking() { return isSneaking; }
    /** Sprint state before this update. */
    public boolean wasSprinting() { return wasSprinting; }
    /** Sprint state the player is switching to. */
    public boolean isSprinting() { return isSprinting; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
