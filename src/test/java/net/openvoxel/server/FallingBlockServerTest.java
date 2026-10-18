package net.openvoxel.server;

import net.openvoxel.engine.world.World;
import net.openvoxel.engine.world.AbstractBlock;
import net.openvoxel.engine.world.block.BlockState;
import net.openvoxel.engine.world.block.BlockType;

public class FallingBlockServerTest {
    public static void main(String[] a) throws Exception {
        World w = new World(7L, new java.io.File(System.getProperty("java.io.tmpdir"), "fbstest_" + System.nanoTime()));
        final java.util.List<int[]> changed = new java.util.concurrent.CopyOnWriteArrayList<>();
        net.openvoxel.engine.world.FallingBlockSimulator fallSim = new net.openvoxel.engine.world.FallingBlockSimulator(w, (x, y, z) -> changed.add(new int[]{x, y, z}));
        
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            w.setBlock(x, 63, z, new AbstractBlock(BlockType.STONE.getId()));
            w.setBlock(x, 64, z, new AbstractBlock(BlockType.AIR.getId()));
            w.setBlock(x, 65, z, new AbstractBlock(BlockType.AIR.getId()));
        }
        
        w.setBlock(0, 65, 0, new AbstractBlock(BlockType.SAND.getId()));
        fallSim.scheduleAround(0, 65, 0);
        
        for (int i = 0; i < 20; i++) fallSim.tick();
        
        System.out.println("changes: " + changed.size());
        System.out.println("y=64: " + BlockType.fromId(BlockState.typeId(w.getState(0, 64, 0))));
        System.out.println("y=65: " + BlockType.fromId(BlockState.typeId(w.getState(0, 65, 0))));
        
        if (BlockType.fromId(BlockState.typeId(w.getState(0, 64, 0))) == BlockType.SAND
            && BlockType.fromId(BlockState.typeId(w.getState(0, 65, 0))) == BlockType.AIR) {
            System.out.println("PASS");
        } else {
            System.out.println("FAIL");
            System.exit(1);
        }
    }
}