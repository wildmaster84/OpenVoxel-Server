package net.openvoxel.server.plugin.event.world;

import net.openvoxel.server.plugin.event.Event;

/** The server generated/loaded a chunk to stream to a player. */
public class ChunkLoadEvent extends Event {
    private final int chunkX, chunkZ;

    public ChunkLoadEvent(int chunkX, int chunkZ) {
        this.chunkX = chunkX; this.chunkZ = chunkZ;
    }

    public int getChunkX() { return chunkX; }
    public int getChunkZ() { return chunkZ; }
}
