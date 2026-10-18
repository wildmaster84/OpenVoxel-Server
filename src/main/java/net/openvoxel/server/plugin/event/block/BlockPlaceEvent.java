package net.openvoxel.server.plugin.event.block;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.event.Cancellable;

/**
 * A player is placing a block. Cancel to deny the edit, or replace the
 * placed state with setNewState.
 */
public class BlockPlaceEvent extends BlockEvent implements Cancellable {
    private final Player player;
    private final long previousState;
    private long newState;
    private boolean cancelled;

    public BlockPlaceEvent(Player player, int x, int y, int z,
                           long previousState, long newState) {
        super(x, y, z);
        this.player = player;
        this.previousState = previousState;
        this.newState = newState;
    }

    public Player getPlayer() { return player; }
    /** What the cell held before (usually air). */
    public long getPreviousState() { return previousState; }
    public long getNewState() { return newState; }

    /** The actual block type being placed (follows setNewState). */
    public net.openvoxel.engine.world.block.BlockType getBlock() {
        return net.openvoxel.engine.world.block.BlockType.fromId(
                net.openvoxel.engine.world.block.BlockState.typeId(newState));
    }

    /** What the cell held before, as a type. */
    public net.openvoxel.engine.world.block.BlockType getPreviousBlock() {
        return net.openvoxel.engine.world.block.BlockType.fromId(
                net.openvoxel.engine.world.block.BlockState.typeId(previousState));
    }

    /** Swap the placed block for a different state. */
    public void setNewState(long state) { this.newState = state; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
