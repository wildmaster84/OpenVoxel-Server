package net.openvoxel.server.plugin.event.entity;

import net.openvoxel.engine.entity.Entity;

/** An entity stopped riding a vehicle. Informational — dismounts are
 *  always allowed (a rider can never be trapped), so this event is not
 *  cancellable. To keep someone mounted, re-mount them or cancel the
 *  actions that cause dismounts. */
public class EntityDismountEvent extends EntityEvent {
    private final Entity vehicle;

    public EntityDismountEvent(Entity passenger, Entity vehicle) {
        super(passenger);
        this.vehicle = vehicle;
    }

    /** The passenger (same as getEntity(), named for readability). */
    public Entity getPassenger() { return getEntity(); }
    /** The entity that was being ridden. */
    public Entity getVehicle() { return vehicle; }
}
