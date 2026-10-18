package net.openvoxel.server.plugin.event.entity;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.server.plugin.event.Cancellable;

/**
 * An entity is about to enter the world. Cancel to prevent the spawn —
 * the source is left untouched (e.g. a falling block stays a block).
 */
public class EntitySpawnEvent extends EntityEvent implements Cancellable {
    private boolean cancelled;

    public EntitySpawnEvent(Entity entity) {
        super(entity);
    }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
