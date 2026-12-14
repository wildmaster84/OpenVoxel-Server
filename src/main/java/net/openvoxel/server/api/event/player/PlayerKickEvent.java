package net.openvoxel.server.api.event.player;

import net.openvoxel.server.api.Player;

/**
 * A joined player is being kicked (moderation or plugin request), before
 * the kick frame is sent. Observational — the kick still happens.
 * Login-phase kicks (bad token, protocol mismatch) have no Player yet and
 * do not fire this event.
 */
public class PlayerKickEvent extends PlayerEvent {
    private final String reason;

    public PlayerKickEvent(Player player, String reason) {
        super(player);
        this.reason = reason;
    }

    public String getReason() { return reason; }
}
