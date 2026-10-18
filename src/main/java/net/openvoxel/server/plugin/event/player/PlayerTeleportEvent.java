package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Location;
import net.openvoxel.server.plugin.Player;

/**
 * A plugin (or the server) is teleporting a player, before it happens.
 * Cancel to abort the teleport; setTo to redirect it. This is the
 * server-initiated counterpart of PlayerMoveEvent (which is client-driven).
 */
public class PlayerTeleportEvent extends PlayerMoveEvent {
    private Location to;

    public PlayerTeleportEvent(Player player, Location from, Location to) {
        super(player, from, to);
        this.to = to;
    }

    @Override public Location getTo() { return to; }
    /** Redirect the teleport to a different location. */
    public void setTo(Location to) {
        if (to != null) this.to = to;
    }
}
