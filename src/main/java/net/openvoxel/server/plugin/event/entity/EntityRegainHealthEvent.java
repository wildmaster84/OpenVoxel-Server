package net.openvoxel.server.plugin.event.entity;

import net.openvoxel.server.plugin.event.Cancellable;

/**
 * An entity is about to regain health (currently: the 5-second-out-of-combat
 * player regen). Cancel to suppress this heal; setAmount to change it.
 */
public class EntityRegainHealthEvent extends EntityEvent implements Cancellable {
    public enum Reason { REGEN, CUSTOM }

    private int amount;
    private final Reason reason;
    private boolean cancelled;

    public EntityRegainHealthEvent(net.openvoxel.engine.entity.Entity entity, int amount, Reason reason) {
        super(entity);
        this.amount = amount;
        this.reason = reason;
    }

    public int getAmount() { return amount; }
    public void setAmount(int amount) { this.amount = Math.max(0, amount); }
    public Reason getReason() { return reason; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
