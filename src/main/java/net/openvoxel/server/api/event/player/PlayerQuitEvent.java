package net.openvoxel.server.api.event.player;

import net.openvoxel.server.api.Player;

/** A player disconnected (any reason). */
public class PlayerQuitEvent extends PlayerEvent {
    public PlayerQuitEvent(Player player) {
        super(player);
    }
}
