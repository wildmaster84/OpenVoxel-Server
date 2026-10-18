package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.event.Cancellable;

/**
 * A player used their hand: broke a block (LEFT_CLICK_BLOCK), placed a
 * block (RIGHT_CLICK_BLOCK), or swung at air (LEFT_CLICK_AIR). Fired BEFORE
 * the matching BlockBreakEvent/BlockPlaceEvent — cancelling here stops the
 * whole interaction, cancelling there only stops the world edit.
 *
 * RIGHT_CLICK_AIR does not exist server-side: right-click with no block
 * target sends no packet.
 */
public class PlayerInteractEvent extends PlayerEvent implements Cancellable {
    public enum Action { LEFT_CLICK_AIR, LEFT_CLICK_BLOCK, RIGHT_CLICK_BLOCK }

    private final Action action;
    private final boolean hasBlock;
    private final int blockX, blockY, blockZ;
    private boolean cancelled;

    /** Air swing (no block target). */
    public PlayerInteractEvent(Player player, Action action) {
        super(player);
        this.action = action;
        this.hasBlock = false;
        this.blockX = this.blockY = this.blockZ = 0;
    }

    /** Block-targeted interaction. */
    public PlayerInteractEvent(Player player, Action action, int x, int y, int z) {
        super(player);
        this.action = action;
        this.hasBlock = true;
        this.blockX = x;
        this.blockY = y;
        this.blockZ = z;
    }

    public Action getAction() { return action; }
    public boolean hasBlock() { return hasBlock; }
    public int getBlockX() { return blockX; }
    public int getBlockY() { return blockY; }
    public int getBlockZ() { return blockZ; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
