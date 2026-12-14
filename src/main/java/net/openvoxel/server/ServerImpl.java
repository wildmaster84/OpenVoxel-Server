package net.openvoxel.server;

import net.openvoxel.engine.entity.Entity;
import net.openvoxel.engine.entity.FallingBlockEntity;
import net.openvoxel.engine.world.Chunk;
import net.openvoxel.engine.world.block.BlockState;
import net.openvoxel.engine.world.block.BlockType;
import net.openvoxel.engine.net.Protocol;
import net.openvoxel.server.api.CommandManager;
import net.openvoxel.server.api.Plugin;
import net.openvoxel.server.api.PluginManager;
import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.Scheduler;
import net.openvoxel.server.api.Server;
import net.openvoxel.server.api.event.entity.EntityDamageEvent;
import net.openvoxel.server.api.event.entity.EntitySpawnEvent;
import net.openvoxel.server.api.event.world.ChunkLoadEvent;
import net.openvoxel.server.api.item.ItemDef;

/**
 * Server-internal implementation of the plugin {@link Server} interface.
 * Thin delegation onto GameServer; plugins never see this class.
 */
class ServerImpl implements Server {
    private final GameServer gs;

    ServerImpl(GameServer gs) { this.gs = gs; }

    @Override public java.util.List<Player> getOnlinePlayers() {
        java.util.List<Player> list = new java.util.ArrayList<>();
        for (GameServer.ClientConn c : gs.clients) {
            Player p = c.pluginPlayer();
            if (p != null) list.add(p);
        }
        return list;
    }

    @Override public Player getPlayer(String username) {
        for (GameServer.ClientConn c : gs.clients) {
            Player p = c.pluginPlayer();
            if (p != null && p.getName().equals(username)) return p;
        }
        return null;
    }

    @Override public long getBlock(int x, int y, int z) {
        if (y < 0 || y >= Chunk.HEIGHT) return 0L;
        return gs.world.getBlock(x, y, z).getState();
    }

    @Override public void setBlock(int x, int y, int z, long state) {
        gs.applyEdit(x, y, z, state);
    }

    @Override public PluginManager getPluginManager() { return gs.plugins; }

    @Override public void sendParticles(String style, double x, double y, double z, int count,
                                        int color, double vx, double vy, double vz, double sizeScale) {
        byte[] frame = new Protocol.PayloadWriter().id(Protocol.PARTICLE)
                .utf(style).f64(x).f64(y).f64(z)
                .u16(Math.max(1, Math.min(255, count))).i32(color)
                .f32((float) vx).f32((float) vy).f32((float) vz)
                .f32((float) sizeScale).toArray();
        for (GameServer.ClientConn c : gs.clients) {
            if (!c.joined) continue;
            c.send(frame);
        }
    }

    @Override public ItemDef registerItem(Plugin owner, String name) {
        return ServerItems.item(name).ownedBy(owner);
    }

    @Override public CommandManager getCommandManager() { return gs.commandManager; }

    @Override public Scheduler getScheduler() { return gs.scheduler; }

    @Override public long blockState(String typeName) {
        for (BlockType t : BlockType.values()) {
            if (t.name().equalsIgnoreCase(typeName)) {
                return BlockState.make(t.getId());
            }
        }
        return -1L;
    }

    @Override public String blockName(long state) {
        int id = BlockState.typeId(state);
        if (id == BlockType.AIR.getId()) return null;
        return BlockType.fromId(id).name().toLowerCase();
    }

    @Override public void broadcast(String message) {
        gs.broadcastChat(null, message);
    }

    @Override public void kickPlayer(Player player, String reason) {
        for (GameServer.ClientConn c : gs.clients) {
            Player p = c.pluginPlayer();
            if (p == player) { c.kick(reason); return; }
        }
    }

    @Override public Entity getEntity(int entityId) {
        for (Entity e : gs.world.entities()) {
            if (e.entityId == entityId) return e;
        }
        return null;
    }

    @Override public void damage(Entity entity, float amount,
                                 EntityDamageEvent.Cause cause) {
        if (entity != null && amount > 0f && !entity.dead) {
            gs.damageFromApi(entity, amount, cause);
        }
    }

    @Override public boolean mount(Entity passenger, Entity vehicle) {
        return gs.mount(passenger, vehicle);
    }

    @Override public void dismount(Entity passenger) {
        gs.dismount(passenger);
    }

    @Override public void setSitting(Entity entity, boolean sitting) {
        gs.setSitting(entity, sitting);
    }

    @Override public Entity spawnFallingBlock(int x, int y, int z, long blockState) {
        if (y < 0 || y >= Chunk.HEIGHT) return null;
        FallingBlockEntity ent = new FallingBlockEntity(blockState);
        ent.position.set(x + 0.5, y + 0.5, z + 0.5);
        gs.wireFallingEntity(ent);
        PluginManager pm = gs.plugins;
        if (pm != null) {
            EntitySpawnEvent spawn = new EntitySpawnEvent(ent);
            pm.post(spawn);
            if (spawn.isCancelled()) return null;
        }
        gs.world.addEntity(ent);
        gs.fallingEntities.put(ent.entityId, ent);
        byte[] frame = new Protocol.PayloadWriter().id(Protocol.ENTITY_SPAWN)
                .i32(ent.entityId)
                .u8(1) // EntityType.FALLING_BLOCK
                .f64(ent.position.x).f64(ent.position.y).f64(ent.position.z)
                .f64(ent.velocity.x).f64(ent.velocity.y).f64(ent.velocity.z)
                .i64(blockState)
                .toArray();
        for (GameServer.ClientConn c : gs.clients) c.send(frame);
        return ent;
    }

    @Override public boolean isOnlineMode() { return gs.onlineMode; }
}
