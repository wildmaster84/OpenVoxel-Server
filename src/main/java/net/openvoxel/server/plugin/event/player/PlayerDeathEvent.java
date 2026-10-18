package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.event.entity.EntityDeathEvent;

/**
 * A player died (health reached zero). Extends EntityDeathEvent, so
 * EntityDeathEvent handlers see player deaths too; register for this class
 * when you need the Player view. Not cancellable — cancel the
 * EntityDamageEvent that caused the death instead.
 */
public class PlayerDeathEvent extends EntityDeathEvent {
    private final Player player;

    public PlayerDeathEvent(Player player, net.openvoxel.engine.entity.Entity entity) {
        super(entity);
        this.player = player;
    }

    public Player getPlayer() { return player; }
}
