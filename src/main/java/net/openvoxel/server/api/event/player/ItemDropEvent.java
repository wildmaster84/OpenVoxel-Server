package net.openvoxel.server.api.event.player;

import net.openvoxel.engine.item.ItemStack;
import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.Cancellable;

/**
 * A player is about to throw an item stack into the world (Q-drop, window
 * drop action, or cursor-emptying close). Cancel to keep the stack in its
 * slot — the client is healed by the corrective sync. The stack is the
 * live one for whole-stack drops, a 1-count copy for single drops.
 */
public class ItemDropEvent extends PlayerEvent implements Cancellable {
    private final ItemStack stack;
    private boolean cancelled;

    public ItemDropEvent(Player player, ItemStack stack) {
        super(player);
        this.stack = stack;
    }

    public ItemStack getStack() { return stack; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
