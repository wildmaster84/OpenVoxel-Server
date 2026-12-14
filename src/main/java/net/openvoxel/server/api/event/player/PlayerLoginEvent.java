package net.openvoxel.server.api.event.player;

import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.Cancellable;

/**
 * The login handshake passed (version, auth, PrePlayerLoginEvent) and the
 * player entity is placed and attached — but the world has not streamed
 * yet. Cancel to reject the connection before the join sequence; the
 * kick reason is what the client sees.
 *
 * The Player object is live here (position, game mode, inventory). For
 * name/ip bans before any player state exists, use PrePlayerLoginEvent.
 */
public class PlayerLoginEvent extends PlayerEvent implements Cancellable {
    private boolean cancelled;
    private String kickReason = "rejected by server";

    public PlayerLoginEvent(Player player) {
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
