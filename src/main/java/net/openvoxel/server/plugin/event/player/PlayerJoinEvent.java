package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.event.Cancellable;

/**
 * A player passed auth and is about to be spawned. Cancel to reject the
 * connection; the kick reason is what the client sees.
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
