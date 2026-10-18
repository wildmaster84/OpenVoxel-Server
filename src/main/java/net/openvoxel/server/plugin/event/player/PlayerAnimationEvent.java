package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Player;

/**
 * A player swung their arm (the interact animation). Purely observational —
 * fired alongside the LEFT_CLICK_AIR PlayerInteractEvent.
 */
public class PlayerAnimationEvent extends PlayerEvent {
    public PlayerAnimationEvent(Player player) {
        super(player);
    }
}
