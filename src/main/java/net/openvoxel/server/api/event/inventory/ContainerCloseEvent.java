package net.openvoxel.server.api.event.inventory;

import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.player.PlayerEvent;

/**
 * A container window closed (client ESC, window replace, or disconnect
 * sweep). Informational — the close always happens.
 */
public class ContainerCloseEvent extends PlayerEvent {
    private final int windowId;

    public ContainerCloseEvent(Player player, int windowId) {
        super(player);
        this.windowId = windowId;
    }

    public int getWindowId() { return windowId; }
}
