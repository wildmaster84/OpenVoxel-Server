package net.openvoxel.server.api.event.player;

import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.Cancellable;

/**
 * A player sent a chat message, before it is broadcast. Cancel to swallow
 * the message; edit it with setMessage.
 */
public class PlayerChatEvent extends PlayerEvent implements Cancellable {
    private String message;
    private boolean cancelled;

    public PlayerChatEvent(Player player, String message) {
        super(player);
        this.message = message;
    }

    public String getMessage() { return message; }
    public void setMessage(String message) {
        if (message != null && !message.isEmpty()) this.message = message;
    }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
