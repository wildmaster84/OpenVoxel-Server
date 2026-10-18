package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.event.Cancellable;

/**
 * A player started or stopped sprinting (sprint pose flag edge). Cancel to
 * keep the previous state — other clients never see the change.
 */
public class PlayerToggleSprintEvent extends PlayerEvent implements Cancellable {
    private final boolean sprinting;
    private boolean cancelled;

    public PlayerToggleSprintEvent(Player player, boolean sprinting) {
        super(player);
        this.sprinting = sprinting;
    }

    public boolean isSprinting() { return sprinting; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
