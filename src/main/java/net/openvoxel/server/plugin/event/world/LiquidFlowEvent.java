package net.openvoxel.server.plugin.event.world;

import net.openvoxel.server.plugin.event.Cancellable;
import net.openvoxel.server.plugin.event.Event;

/**
 * Fired on the water-sim thread when the simulator changes a cell: flow
 * spreading into air, a level change, source formation, or decay (water
 * losing support). Also fires for falling-block cell changes. Cancel to
 * veto. Handlers must be fast and thread-safe — this fires up to hundreds
 * of times per flow front.
 */
public class LiquidFlowEvent extends Event implements Cancellable {
    private final int x, y, z;
    private final long previousState;
    private final long newState;
    private boolean cancelled;

    public LiquidFlowEvent(int x, int y, int z, long previousState, long newState) {
        this.x = x; this.y = y; this.z = z;
        this.previousState = previousState;
        this.newState = newState;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }
    public long getPreviousState() { return previousState; }
    public long getNewState() { return newState; }

    /** The block type entering the cell. */
    public net.openvoxel.engine.world.block.BlockType getNewBlock() {
        return net.openvoxel.engine.world.block.BlockType.fromId(
                net.openvoxel.engine.world.block.BlockState.typeId(newState));
    }

    /** True when the sim is removing liquid from this cell (support lost). */
    public boolean isDecay() {
        return net.openvoxel.engine.world.block.BlockState.typeId(newState)
                == net.openvoxel.engine.world.block.BlockType.AIR.getId();
    }

    /** Liquid level of the new state (0 = source, 1-7 = flowing). */
    public int getNewLevel() {
        return net.openvoxel.engine.world.block.BlockState.waterLevel(newState);
    }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
