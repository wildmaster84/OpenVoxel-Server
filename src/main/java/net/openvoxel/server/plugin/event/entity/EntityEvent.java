package net.openvoxel.server.plugin.event.entity;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.server.plugin.event.Event;

/** Base of events about a world entity (players, falling blocks, ...). */
public abstract class EntityEvent extends Event {
    private final Entity entity;

    protected EntityEvent(Entity entity) {
        this.entity = entity;
    }

    public Entity getEntity() { return entity; }
    /** Engine-level stable kind (EntityType.PLAYER, FALLING_BLOCK, ...). */
    public net.openvoxel.engine.entity.EntityType getEntityType() { return entity.type; }
    public int getEntityId() { return entity.entityId; }
}
