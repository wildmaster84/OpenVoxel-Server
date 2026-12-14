package net.openvoxel.server.api.event.player;

import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.Cancellable;

/**
 * The player is FULLY joined: auth passed (PrePlayerLoginEvent,
 * PlayerLoginEvent), the entity is placed in the world, the join sequence
 * is complete and the connection is broadcasting. Welcome messages and
 * join-time plugin work belong here. Cancel to kick the freshly joined
 * player; the kick reason is what the client sees.
 *
 * Earlier gates: PrePlayerLoginEvent (identity-only, pre-auth ban hook),
 * PlayerLoginEvent (entity placed, world not yet streamed).
 */
public class PlayerJoinEvent extends PlayerEvent implements Cancellable {
    private boolean cancelled;
    private String kickReason = "rejected by server";

    public PlayerJoinEvent(Player player) {
        super(player);
    }

    /** Shown to the client when cancelled. */
    public String getKickReason() { return kickReason; }
    public void setKickReason(String reason) {
        if (reason != null && !reason.isEmpty()) this.kickReason = reason;
    }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
