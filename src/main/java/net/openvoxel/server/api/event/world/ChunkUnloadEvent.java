package net.openvoxel.server.api.event.world;

import net.openvoxel.server.api.event.Event;

/** The server evicted a chunk beyond every player's view distance. */
public class ChunkUnloadEvent extends Event {
    private final int chunkX, chunkZ;

    public ChunkUnloadEvent(int chunkX, int chunkZ) {
        this.chunkX = chunkX; this.chunkZ = chunkZ;
    }

    public int getChunkX() { return chunkX; }
    public int getChunkZ() { return chunkZ; }
}
