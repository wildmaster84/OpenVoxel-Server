package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.event.Cancellable;

/**
 * A player sent a "/" message, before the command registry sees it. Cancel
 * to swallow it entirely; setMessage to rewrite the command line (including
 * turning it into ordinary chat by dropping the slash).
 */
public class PlayerCommandPreprocessEvent extends PlayerEvent implements Cancellable {
    private String message;
    private boolean cancelled;

    public PlayerCommandPreprocessEvent(Player player, String message) {
        super(player);
        this.message = message;
    }

    /** The raw command line, leading "/" included. */
    public String getMessage() { return message; }
    public void setMessage(String message) {
        if (message != null && !message.isEmpty()) this.message = message;
    }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
