package net.openvoxel.server.plugin.event.block;

import net.openvoxel.server.plugin.event.Event;

/** Base of events about a single block cell in the world. */
public abstract class BlockEvent extends Event {
    private final int x, y, z;

    protected BlockEvent(int x, int y, int z) {
        this.x = x; this.y = y; this.z = z;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }
}
