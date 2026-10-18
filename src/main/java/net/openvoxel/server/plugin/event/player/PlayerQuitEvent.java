package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Player;

/** A player disconnected (any reason). */
public class PlayerQuitEvent extends PlayerEvent {
    public PlayerQuitEvent(Player player) {
        super(player);
    }
}
