package net.openvoxel.server.plugin.event.entity;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.server.plugin.event.Cancellable;

/**
 * An entity is about to take damage. Server-authoritative: the server
 * computes environmental damage (liquids, ...) and plugins can apply their
 * own via ServerInterface.damage(). Cancel to negate, or adjust the amount.
 */
public class EntityDamageEvent extends EntityEvent implements Cancellable {
    public enum Cause {
        /** Submerged in a damaging liquid (lava, ...). */
        LIQUID,
        /** Applied by a plugin (ServerInterface.damage). */
        PLUGIN
    }

    private final Cause cause;
    private float amount;
    private boolean cancelled;

    public EntityDamageEvent(Entity entity, Cause cause, float amount) {
        super(entity);
        this.cause = cause;
        this.amount = amount;
    }

    public Cause getCause() { return cause; }
    public float getAmount() { return amount; }
    /** Negative/zero amounts are clamped to zero (no damage, no event side effects). */
    public void setAmount(float amount) { this.amount = Math.max(0f, amount); }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
