package net.openvoxel.server.plugin.event.world;

import net.openvoxel.server.plugin.event.Event;

/** The server evicted a chunk beyond every player's view distance. */
public class ChunkUnloadEvent extends Event {
    private final int chunkX, chunkZ;

    public ChunkUnloadEvent(int chunkX, int chunkZ) {
        this.chunkX = chunkX; this.chunkZ = chunkZ;
    }

    public int getChunkX() { return chunkX; }
    public int getChunkZ() { return chunkZ; }
}
