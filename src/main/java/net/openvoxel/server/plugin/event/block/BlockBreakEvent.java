package net.openvoxel.server.plugin.event.block;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.event.Cancellable;

/** A player is breaking a block (target cell becomes air). Cancel to deny. */
public class BlockBreakEvent extends BlockEvent implements Cancellable {
    private final Player player;
    private final long previousState;
    private boolean cancelled;

    public BlockBreakEvent(Player player, int x, int y, int z, long previousState) {
        super(x, y, z);
        this.player = player;
        this.previousState = previousState;
    }

    public Player getPlayer() { return player; }
    /** Block state being removed. */
    public long getPreviousState() { return previousState; }

    /** The actual block type being removed. */
    public net.openvoxel.engine.world.block.BlockType getBlock() {
        return net.openvoxel.engine.world.block.BlockType.fromId(
                net.openvoxel.engine.world.block.BlockState.typeId(previousState));
    }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
