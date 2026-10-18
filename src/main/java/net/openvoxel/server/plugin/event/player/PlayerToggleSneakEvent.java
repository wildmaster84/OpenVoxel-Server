package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.event.Cancellable;

/**
 * A player started or stopped sneaking (crouch pose flag edge). Cancel to
 * keep the previous state — other clients never see the change.
 */
public class PlayerToggleSneakEvent extends PlayerEvent implements Cancellable {
    private final boolean sneaking;
    private boolean cancelled;

    public PlayerToggleSneakEvent(Player player, boolean sneaking) {
        super(player);
        this.sneaking = sneaking;
    }

    public boolean isSneaking() { return sneaking; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
