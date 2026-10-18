package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Location;
import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.event.Cancellable;

/**
 * A player's position (or facing) changed, before the server accepts it.
 * Cancel to reject the update: the server keeps the old position and does
 * not relay the move to other clients. Fired on every position packet that
 * actually moves the player — keep handlers cheap.
 */
public class PlayerMoveEvent extends PlayerEvent implements Cancellable {
    private final Location from;
    private final Location to;
    private boolean cancelled;

    public PlayerMoveEvent(Player player, Location from, Location to) {
        super(player);
        this.from = from;
        this.to = to;
    }

    public Location getFrom() { return from; }
    public Location getTo() { return to; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
