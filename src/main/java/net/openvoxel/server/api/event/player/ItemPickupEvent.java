package net.openvoxel.server.api.event.player;

import net.openvoxel.engine.item.ItemStack;
import net.openvoxel.engine.entity.ItemEntity;
import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.Cancellable;

/**
 * A dropped item is about to be absorbed into a player's inventory
 * (walk-over pickup). Cancel to leave the drop on the ground — it stays
 * available for other players and later ticks. The stack is the drop's
 * live one; on a partial absorb its count is reduced afterwards.
 */
public class ItemPickupEvent extends PlayerEvent implements Cancellable {
    private final ItemEntity item;
    private final ItemStack stack;
    private boolean cancelled;

    public ItemPickupEvent(Player player, ItemEntity item) {
        super(player);
        this.item = item;
        this.stack = item.stack();
    }

    /** The ground drop itself (position, age, velocity). */
    public ItemEntity getItem() { return item; }
    public ItemStack getStack() { return stack; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
