package net.openvoxel.server.plugin.event.entity;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.server.plugin.event.Cancellable;

/** An entity is about to start riding a vehicle. Cancel to refuse the
 *  mount (the plugin call then returns false and nothing changes). */
public class EntityMountEvent extends EntityEvent implements Cancellable {
    private final Entity vehicle;
    private boolean cancelled;

    public EntityMountEvent(Entity passenger, Entity vehicle) {
        super(passenger);
        this.vehicle = vehicle;
    }

    /** The passenger (same as getEntity(), named for readability). */
    public Entity getPassenger() { return getEntity(); }
    /** The entity being mounted. */
    public Entity getVehicle() { return vehicle; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
