package net.openvoxel.server.api.event.inventory;

import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.Cancellable;
import net.openvoxel.server.api.event.player.PlayerEvent;

/**
 * A player clicked a slot in an inventory window (window 0 = the player
 * inventory; W &gt; 0 = a container window). Slot ids follow the wire
 * model: storage slots 0..N-1 (window W offsets the player half by the
 * container size), hands and the cursor at their reserved
 * {@code Protocol.SLOT_*} ids. Action is one of
 * {@code Protocol.CLICK_LEFT/CLICK_RIGHT/CLICK_SHIFT/CLICK_DROP/CLICK_DROP_ONE}.
 * Cancel to reject the click — nothing mutates and the client is healed
 * by a corrective sync.
 */
public class InventoryClickEvent extends PlayerEvent implements Cancellable {
    private final int windowId;
    private final int slotId;
    private final int action;
    private boolean cancelled;

    public InventoryClickEvent(Player player, int windowId, int slotId, int action) {
        super(player);
        this.windowId = windowId;
        this.slotId = slotId;
        this.action = action;
    }

    public int getWindowId() { return windowId; }
    public int getSlotId() { return slotId; }
    public int getAction() { return action; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
