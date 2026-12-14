package net.openvoxel.server.api.event.player;

import net.openvoxel.server.api.Player;

/**
 * A player swung their arm (the interact animation). Purely observational —
 * fired alongside the LEFT_CLICK_AIR PlayerInteractEvent.
 */
public class PlayerAnimationEvent extends PlayerEvent {
    public PlayerAnimationEvent(Player player) {
        super(player);
    }
}
