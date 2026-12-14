package net.openvoxel.server.api.event.player;

import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.Event;

/** Base of events that involve a connected player. */
public abstract class PlayerEvent extends Event {
    private final Player player;

    protected PlayerEvent(Player player) {
        this.player = player;
    }

    public Player getPlayer() { return player; }
}
