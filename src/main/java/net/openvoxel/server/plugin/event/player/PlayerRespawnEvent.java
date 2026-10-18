package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Location;
import net.openvoxel.server.plugin.Player;

/**
 * A dead player clicked respawn, before they are moved. Not cancellable
 * (clients expect a respawn), but the respawn location is mutable.
 */
public class PlayerRespawnEvent extends PlayerEvent {
    private Location respawnLocation;

    public PlayerRespawnEvent(Player player, Location respawnLocation) {
        super(player);
        this.respawnLocation = respawnLocation;
    }

    public Location getRespawnLocation() { return respawnLocation; }
    public void setRespawnLocation(Location location) {
        if (location != null) this.respawnLocation = location;
    }
}
