package net.openvoxel.server.plugin.event.entity;

import net.openvoxel.engine.entity.Entity;

/**
 * An entity's health reached zero. Informational — the death already
 * happened (entity.dead is true). Players respawn via the death screen;
 * other entities are removed.
 */
public class EntityDeathEvent extends EntityEvent {
    public EntityDeathEvent(Entity entity) {
        super(entity);
    }
}
