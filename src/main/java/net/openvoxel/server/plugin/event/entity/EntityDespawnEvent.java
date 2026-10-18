package net.openvoxel.server.plugin.event.entity;

import net.openvoxel.engine.entity.Entity;

/**
 * An entity left the world (fell to rest, died, ...). Informational —
 * the removal already happened.
 */
public class EntityDespawnEvent extends EntityEvent {
    public EntityDespawnEvent(Entity entity) {
        super(entity);
    }
}
