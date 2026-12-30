package net.openvoxel.server;

import net.openvoxel.engine.net.Protocol;
import net.openvoxel.engine.VoxelEngine;
import net.openvoxel.engine.world.Chunk;
import net.openvoxel.engine.world.World;
import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.PluginManager;
import net.openvoxel.server.api.Server;
import net.openvoxel.server.api.event.block.BlockBreakEvent;
import net.openvoxel.server.api.event.block.BlockPlaceEvent;
import net.openvoxel.server.api.event.entity.EntityDamageEvent;
import net.openvoxel.server.api.event.entity.EntityDeathEvent;
import net.openvoxel.server.api.event.entity.EntityDespawnEvent;
import net.openvoxel.server.api.event.entity.EntityRegainHealthEvent;
import net.openvoxel.server.api.event.entity.EntitySpawnEvent;
import net.openvoxel.server.api.event.inventory.ContainerCloseEvent;
import net.openvoxel.server.api.event.inventory.ContainerOpenEvent;
import net.openvoxel.server.api.event.inventory.InventoryClickEvent;
import net.openvoxel.server.api.event.player.ItemDropEvent;
import net.openvoxel.server.api.event.player.ItemPickupEvent;
import net.openvoxel.server.api.event.player.PlayerAnimationEvent;
import net.openvoxel.server.api.event.player.PlayerChatEvent;
import net.openvoxel.server.api.event.player.PlayerCommandPreprocessEvent;
import net.openvoxel.server.api.event.player.PlayerDeathEvent;
import net.openvoxel.server.api.event.player.PlayerInteractEvent;
import net.openvoxel.server.api.event.player.PlayerJoinEvent;
import net.openvoxel.server.api.event.player.PlayerKickEvent;
import net.openvoxel.server.api.event.player.PlayerLoginEvent;
import net.openvoxel.server.api.event.player.PrePlayerLoginEvent;
import net.openvoxel.server.api.event.player.PlayerMoveEvent;
import net.openvoxel.server.api.event.player.PlayerQuitEvent;
import net.openvoxel.server.api.event.player.PlayerRespawnEvent;
import net.openvoxel.server.api.event.player.PlayerTeleportEvent;
import net.openvoxel.server.api.event.player.PlayerUiEvent;
import net.openvoxel.server.api.Ui;
import net.openvoxel.server.api.event.world.ChunkLoadEvent;
import net.openvoxel.server.api.event.world.ChunkUnloadEvent;
import net.openvoxel.server.api.event.world.LiquidFlowEvent;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.Deflater;
import net.openvoxel.engine.entity.Entity;
import net.openvoxel.engine.entity.DebugEntity;
import net.openvoxel.engine.entity.FallingBlockEntity;
import net.openvoxel.engine.entity.ItemEntity;
import net.openvoxel.engine.entity.PlayerEntity;
import net.openvoxel.engine.item.Inventory;
import net.openvoxel.engine.item.ItemFactory;
import net.openvoxel.engine.item.ItemStack;
import net.openvoxel.engine.item.Material;
import net.openvoxel.engine.net.ChunkCodec;
import net.openvoxel.engine.net.packet.AssetPacket;
import net.openvoxel.engine.net.packet.BlockUpdatePacket;
import net.openvoxel.engine.net.packet.ChatPacket;
import net.openvoxel.engine.net.packet.ChunkPacket;
import net.openvoxel.engine.net.packet.CloudsPacket;
import net.openvoxel.engine.net.packet.ContainerClosePacket;
import net.openvoxel.engine.net.packet.ContainerOpenPacket;
import net.openvoxel.engine.net.packet.CraftRequestPacket;
import net.openvoxel.engine.net.packet.CraftResultPacket;
import net.openvoxel.engine.net.packet.CreativeSetHeldPacket;
import net.openvoxel.engine.net.packet.PickBlockPacket;
import net.openvoxel.engine.net.packet.DebugSpawn;
import net.openvoxel.engine.net.packet.EntityHandsPacket;
import net.openvoxel.engine.net.packet.EntityRemovePacket;
import net.openvoxel.engine.net.packet.EntityRidePacket;
import net.openvoxel.engine.net.packet.EntitySpawnPacket;
import net.openvoxel.engine.net.packet.EntityVelocityPacket;
import net.openvoxel.engine.net.packet.FallingBlockSpawn;
import net.openvoxel.engine.net.packet.GameModePacket;
import net.openvoxel.engine.net.packet.HealthPacket;
import net.openvoxel.engine.net.packet.HelloAckPacket;
import net.openvoxel.engine.net.packet.HelloPacket;
import net.openvoxel.engine.net.packet.InventorySyncPacket;
import net.openvoxel.engine.net.packet.ItemRegistryPacket;
import net.openvoxel.engine.net.packet.ItemSpawn;
import net.openvoxel.engine.net.packet.KickPacket;
import net.openvoxel.engine.net.packet.Packet;
import net.openvoxel.engine.net.packet.Packets;
import net.openvoxel.engine.net.packet.PingPacket;
import net.openvoxel.engine.net.packet.PlayerJoinPacket;
import net.openvoxel.engine.net.packet.PlayerLeavePacket;
import net.openvoxel.engine.net.packet.PlayerPosPacket;
import net.openvoxel.engine.net.packet.PlayerStatePacket;
import net.openvoxel.engine.net.packet.PlayerSwingPacket;
import net.openvoxel.engine.net.packet.PongPacket;
import net.openvoxel.engine.net.packet.OpenContainerPacket;
import net.openvoxel.engine.net.packet.RecipeSyncPacket;
import net.openvoxel.engine.net.packet.SetBlockPacket;
import net.openvoxel.engine.net.packet.SetRenderDistancePacket;
import net.openvoxel.engine.net.packet.SlotClickPacket;
import net.openvoxel.engine.net.packet.SpawnPacket;
import net.openvoxel.engine.net.packet.TimePacket;
import net.openvoxel.engine.crafting.Recipe;
import net.openvoxel.server.crafting.RecipeRegistry;
import net.openvoxel.engine.net.packet.UiAssetPacket;
import net.openvoxel.engine.net.packet.UiClosePacket;
import net.openvoxel.engine.net.packet.UiEventPacket;
import net.openvoxel.engine.net.packet.UiOpenPacket;
import net.openvoxel.engine.net.packet.UiUpdatePacket;
import net.openvoxel.engine.net.packet.WeatherPacket;
import net.openvoxel.engine.world.AbstractBlock;
import net.openvoxel.engine.world.block.BlockState;
import net.openvoxel.engine.world.block.Block;
import net.openvoxel.engine.world.block.BlockRegistry;
import net.openvoxel.engine.world.block.LiquidProperties;
import net.openvoxel.engine.world.blockentity.BlockEntity;
import net.openvoxel.engine.world.blockentity.ContainerBlockEntity;
import net.openvoxel.engine.world.ChunkKey;
import net.openvoxel.engine.world.FallingBlockSimulator;
import net.openvoxel.engine.world.FireSimulator;
import net.openvoxel.engine.world.LiquidSimulator;
import net.openvoxel.server.api.CommandManager;
import net.openvoxel.server.api.event.entity.EntityDismountEvent;
import net.openvoxel.server.api.event.entity.EntityMountEvent;
import net.openvoxel.server.api.Location;
import net.openvoxel.server.api.Plugin;
import net.openvoxel.server.api.PluginAssets;
import net.openvoxel.server.api.Scheduler;
import net.openvoxel.server.api.VoxelServer;

/**
 * Headless Open-Voxel game server. Hosts one World, streams chunks to
 * clients, applies block edits authoritatively, verifies players against
 * the auth/session server when online-mode is enabled.
 *
 * Also used in-process as the singleplayer "integrated server"
 * (offline mode, loopback).
 */
public class GameServer {
    public static final int DEFAULT_PORT = 25565;
    public static final int MAX_PLAYERS = 20;
    private static final int VIEW_DISTANCE = 64;
    /** Spawn position (block coords). Chunk streaming centers on this. */
    private static final float SPAWN_X = 8f, SPAWN_Z = 8f;

    /** Vertical bounds for a client-reported position. The world is
     *  {@link Chunk#HEIGHT} tall; the old flat-world [-64, 320] clamp cut
     *  the top off a 512-tall world, which put the server's idea of the
     *  player 180+ blocks below reality and made the reach check reject
     *  every edit (no placement, no break, no drops). */
    static final double PLAYER_Y_MIN = -64;
    static final double PLAYER_Y_MAX = Chunk.HEIGHT + 64;

    /** Sanity bound for any trusted position. Positions are f64 end-to-end
     *  (protocol v7) so the world is effectively infinite; the only hard
     *  ceiling left is the client's int block-coord casts at ±2^31, so the
     *  band sits just under that. Applied at every trust boundary:
     *  save-file restore, client-reported positions, plugin teleports. */
    public static final double POSITION_LIMIT = 2_000_000_000.0;

    static double clampPosition(double v, double fallback) {
        if (!Double.isFinite(v) || Math.abs(v) > POSITION_LIMIT) return fallback;
        return v;
    }

    /** -Dopenvoxel.debug=true enables per-edit logging. */
    private static final boolean DEBUG = Boolean.getBoolean("openvoxel.debug");
    /** Reach limit for block edits, squared (12 blocks, generous for lag). */
    private static final float MAX_REACH_SQ = 12f * 12f;

    final World world;
    /** null: dedicated server default ./world; non-null: singleplayer per-world dir. */
    private final java.io.File saveDir;
    final boolean onlineMode;
    /** Default game mode for fresh players (returning players keep their
     *  persisted mode). Creative by default — the game has no survival
     *  acquisition loop yet; a server that wants the creative-palette
     *  gate starts with --gamemode survival. */
    int defaultGameMode = net.openvoxel.engine.net.Protocol.MODE_CREATIVE;
    public void setDefaultGameMode(int mode) {
        if (mode == net.openvoxel.engine.net.Protocol.MODE_SURVIVAL
                || mode == net.openvoxel.engine.net.Protocol.MODE_CREATIVE)
            this.defaultGameMode = mode;
    }

    // ---- weather & time ----
    // World clock: 20 tps, DAY_TICKS (24000) per in-game day = 20 minutes.
    // t=0 sunrise, 0.25 noon, 0.5 sunset, 0.75 midnight. Pushed to clients
    // every 2 s (TIME) so every player sees the same sun/moon phase.
    int worldTicks = 2000; // morning of day 0
    /** Wall-clock anchor: the sim loop runs "about" 20 Hz but stalls on
     *  chunk gen / heavy ticks — a tick-COUNTED clock advanced in bursts,
     *  so clients (which free-run at a true 20 tps) ran ahead and snapped
     *  back on every TIME push: the sun rose, froze, jumped back, repeat.
     *  Deriving the clock from the wall makes a day exactly 20 minutes
     *  and the sun seamless. */
    volatile long clockStartNanos = System.nanoTime();
    /** World ticks the current anchor starts at (setWorldTime rewrites it). */
    volatile int clockBaseTicks = 2000;
    /** Server boot time, for getUptimeMillis (never re-anchored). */
    final long bootNanos = System.nanoTime();
    // Per-day rain: each day rolls once — base 25%, +15% per consecutive dry
    // day before it (capped 85%), so a dry streak makes rain increasingly
    // likely. A rain day gets ONE ~4-6 min window at a random time (day or
    // night); after it the odds reset. The FORM is still per player: sampled
    // from the local biome every push, so one storm rains on the plains and
    // snows on the snowy biome at the same time. /weather can force a form
    // (testing); -1 = auto cycle.
    static final int RAIN_MIN_TICKS = 4800, RAIN_VAR_TICKS = 2400; // 4-6 min
    static final int CLOUD_LEAD_TICKS = 6000; // clouds build ~5 min before rain
    static final int CLOUD_TAIL_TICKS = 2400; // and ease off ~2 min after
    final java.util.Random weatherRng = new java.util.Random();
    volatile int forcedWeather = -1;
    int rainStartTick = -1, rainEndTick = -1;
    int dryDays = 0;
    int lastDay = -1;
    float ambientClouds = 0.15f;      // per-day scattered-cloud level
    volatile float cloudCover = 0f;  // eased toward cloudTarget each tick

    /** Weather for one player's column right now. */
    int weatherFor(double x, double z) {
        int forced = forcedWeather;
        if (forced >= 0) return forced;
        if (!stormingNow()) return Protocol.WEATHER_CLEAR;
        return world.precipitationAt(x, z);
    }

    private boolean stormingNow() {
        return worldTicks >= rainStartTick && worldTicks < rainEndTick;
    }

    /** Roll one day's rain window (sim thread, at each day boundary). */
    private void scheduleDay(int day) {
        float chance = Math.min(0.85f, 0.25f + dryDays * 0.15f);
        ambientClouds = 0.05f + weatherRng.nextFloat() * 0.20f;
        if (weatherRng.nextFloat() < chance) {
            int dur = RAIN_MIN_TICKS + weatherRng.nextInt(RAIN_VAR_TICKS);
            rainStartTick = worldTicks + weatherRng.nextInt(Math.max(1, Protocol.DAY_TICKS - dur));
            rainEndTick = rainStartTick + dur;
            dryDays = 0;
            System.out.println("[weather] day " + day + ": rain scheduled ("
                    + Math.round(chance * 100) + "% roll), ~"
                    + Math.round((rainStartTick - worldTicks) / 20f / 60f) + " min in");
        } else {
            rainStartTick = rainEndTick = -1;
            dryDays++;
            System.out.println("[weather] day " + day + ": dry (next-day chance "
                    + Math.round(Math.min(0.85f, 0.25f + dryDays * 0.15f) * 100) + "%)");
        }
    }

    /** Sim-thread weather tick: advance the clock, roll the day scheduler,
     *  ease cloud cover toward its target — heavy clouds build BEFORE the
     *  rain window so the sky telegraphs the storm — and push per-player
     *  state at most every 2 s. */
    private void tickWeather(int tickCount) {
        worldTicks = clockBaseTicks
                + (int) ((System.nanoTime() - clockStartNanos) / 50_000_000L);
        int day = worldTicks / Protocol.DAY_TICKS;
        if (day != lastDay) {
            lastDay = day;
            scheduleDay(day);
        }
        // Cloud target: overcast through the rain window, ambient otherwise.
        float target;
        if (forcedWeather >= 0) {
            target = forcedWeather == Protocol.WEATHER_CLEAR ? 0.05f : 1f;
        } else if (rainStartTick < 0 || worldTicks < rainStartTick - CLOUD_LEAD_TICKS) {
            target = ambientClouds;
        } else if (worldTicks < rainStartTick) {
            float f = 1f - (float) (rainStartTick - worldTicks) / CLOUD_LEAD_TICKS;
            target = ambientClouds + (1f - ambientClouds) * f;
        } else if (worldTicks < rainEndTick) {
            target = 1f;
        } else if (worldTicks < rainEndTick + CLOUD_TAIL_TICKS) {
            float f = (float) (worldTicks - rainEndTick) / CLOUD_TAIL_TICKS;
            target = 1f + (ambientClouds - 1f) * f;
        } else {
            target = ambientClouds;
        }
        cloudCover += (target - cloudCover) * 0.08f;

        if (tickCount % 40 != 0) return;
        for (ClientConn c : clients) {
            if (!c.joined) continue; // pre-login: no frames before HELLO_ACK
            c.pushWeather();
            c.pushTime();
            c.pushClouds();
        }
    }
    private final String authServer; // e.g. http://localhost:8370
    private final String serverId;   // matches the id clients register join-intents with
    final List<ClientConn> clients = new CopyOnWriteArrayList<>();
    /** Serializes join announcements so every pair of players learns about
     *  each other exactly once (no duplicate JOINs from racing handshakes). */
    private final Object joinLock = new Object();
    private final java.util.Set<Thread> clientThreads = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Chunk gen+encode pool: keeps terrain generation (up to ~15 Perlin
     *  octaves/column) and deflate OFF the per-connection reader threads,
     *  which used to stall for whole view-distance squares on every border
     *  crossing. Two threads is enough to overlap gen with I/O without
     *  adding load spikes; the queue is bounded and overflow SKIPS the
     *  chunk (it stays in the connection's unsent set and the next border
     *  crossing resubmits it) rather than blocking the caller. Core
     *  threads time out so the integrated server pays nothing at idle. */
    private final java.util.concurrent.ThreadPoolExecutor chunkStreamPool =
            new java.util.concurrent.ThreadPoolExecutor(
                    2, 2, 30L, java.util.concurrent.TimeUnit.SECONDS,
                    new java.util.concurrent.LinkedBlockingQueue<>(512),
                    r -> {
                        Thread t = new Thread(r, "chunk-stream");
                        t.setDaemon(true);
                        return t;
                    });
    { chunkStreamPool.allowCoreThreadTimeOut(true); } // idle threads exit (integrated server)
    /** Chunks whose saved water was already scheduled — scan once, not per client. */
    private volatile boolean running = true;
    private ServerSocket listener;
    PluginManager plugins; // null = vanilla (integrated server)
    /** "/..." command routing. Always live — plugins hook it via the API. */
    final CommandManagerImpl commandManager = new CommandManagerImpl();
    /** 20 Hz plugin task scheduler, ticked from the sim loop. */
    final SchedulerImpl scheduler = new SchedulerImpl();
    private final LiquidSimulator waterSim;
    private final FallingBlockSimulator fallSim;
    private final FireSimulator fireSim;
    private Thread simThread;
    /** Active falling-block entities, keyed by packed column position. */
    final java.util.Map<Integer, FallingBlockEntity> fallingEntities
            = new java.util.concurrent.ConcurrentHashMap<>();
    /** Active ground drops, keyed by entityId. Same cross-thread pattern
     *  as fallingEntities: reader threads spawn, the sim thread ticks. */
    private final java.util.Map<Integer, ItemEntity> itemEntities
            = new java.util.concurrent.ConcurrentHashMap<>();

    public GameServer(long seed, boolean onlineMode, String authServer, String serverId) {
        this(seed, onlineMode, authServer, serverId, null);
    }

    /** saveDir != null: singleplayer per-world save directory.
     *  saveDir == null: default ./world (dedicated server). */
    public GameServer(long seed, boolean onlineMode, String authServer, String serverId, java.io.File saveDir) {
        // Core items register FIRST, before any plugin loads: plugin items
        // (ComputerPlugin's "computer", ...) auto-assign after book/potion,
        // so core ids stay stable (book=1, potion=2) on every server —
        // dedicated and integrated agree, and clients switching between
        // them see a consistent registry. Idempotent; start() re-checks.
        ServerItems.registerAll();
        this.world = saveDir != null ? new World(seed, saveDir) : new World(seed);
        this.saveDir = saveDir;
        this.onlineMode = onlineMode;
        this.authServer = authServer;
        this.serverId = serverId;
        // Static API access (VoxelServer) is live before any plugin loads,
        // so plugin constructors / helper classes can reach the server.
        VoxelServer.setInstance(pluginApi);
        // Water flow is authoritative here: sim edits broadcast like player edits.
        this.waterSim = new LiquidSimulator(world,
                (x, y, z) -> broadcastBlockUpdate(x, y, z, world.getState(x, y, z)));
        this.fallSim = new FallingBlockSimulator(world,
                (x, y, z) -> broadcastBlockUpdate(x, y, z, world.getState(x, y, z)));
        this.fireSim = new FireSimulator(world,
                (x, y, z) -> broadcastBlockUpdate(x, y, z, world.getState(x, y, z)));
        // Plugin veto point: dedicated servers route every sim-driven change
        // through LiquidFlowEvent. Integrated servers (plugins == null) allow all.
        this.waterSim.setChangeApprover((x, y, z, oldState, newState) -> {
            PluginManager pm = plugins;
            if (pm == null) return true;
            LiquidFlowEvent e = new LiquidFlowEvent(x, y, z, oldState, newState);
            pm.post(e);
            return !e.isCancelled();
        });
        // Falling blocks route through the same LiquidFlowEvent veto point:
        // a plugin that forbids world changes in an area should stop sand
        // the same way it stops water.
        this.fallSim.setChangeApprover((x, y, z, oldState, newState) -> {
            PluginManager pm = plugins;
            if (pm == null) return true;
            LiquidFlowEvent e = new LiquidFlowEvent(x, y, z, oldState, newState);
            pm.post(e);
            return !e.isCancelled();
        });
        this.fireSim.setChangeApprover((x, y, z, oldState, newState) -> {
            PluginManager pm = plugins;
            if (pm == null) return true;
            LiquidFlowEvent e = new LiquidFlowEvent(x, y, z, oldState, newState);
            pm.post(e);
            return !e.isCancelled();
        });
    }

    /** Dedicated servers call this to enable the plugin API. */
    public void enablePlugins(PluginManager manager) {
        this.plugins = manager;
        // Built-in: list loaded plugins. Registered here (not construction)
        // so it reflects the actual manager, and plugins can override it.
        commandManager.register("plugins", "list loaded plugins", (sender, args) -> {
            java.util.List<Plugin> list = manager.getPlugins();
            if (list.isEmpty()) {
                sender.sendMessage("No plugins loaded.");
                return;
            }
            StringBuilder sb = new StringBuilder("Plugins (" + list.size() + "):");
            for (Plugin p : list) sb.append(' ').append(p.getName());
            sender.sendMessage(sb.toString());
        });

        // Built-in: item testing for the item-stack system. Materials are
        // "book", "potion", ... (items.json) or "block:<blockname>" (every
        // registered block has a block item); a bare block name also works.
        commandManager.register("give", "give yourself an item: /give <material> [count]", (sender, args) -> {
            PlayerEntity e = sender.getEntity();
            if (e == null) { sender.sendMessage("Not spawned yet."); return; }
            if (e.gameMode != net.openvoxel.engine.net.Protocol.MODE_CREATIVE) {
                sender.sendMessage("Survival: /give is disabled on this server.");
                return;
            }
            if (args.length < 1) {
                sender.sendMessage("Usage: /give <material> [count]  (e.g. /give book 3, /give block:stone 64)");
                return;
            }
            Material mat = Material.byName(args[0]);
            if (mat == null) mat = Material.byName("block:" + args[0].toLowerCase(java.util.Locale.ROOT));
            if (mat == null) {
                sender.sendMessage("Unknown material: " + args[0]);
                return;
            }
            int count = 1;
            if (args.length > 1) {
                try { count = Math.max(1, Math.min(512, Integer.parseInt(args[1]))); }
                catch (NumberFormatException ex) { sender.sendMessage("Bad count: " + args[1]); return; }
            }
            ItemStack stack = ItemFactory.create(mat).count(count).build();
            int leftover = e.inventory().add(stack);
            if (leftover > 0) {
                // No room: toss the overflow at the player's feet (same path
                // as any world drop — pickupDelay lets the inventory settle).
                spawnDrop(ItemFactory.create(mat).count(leftover).build(),
                        e.position.x, e.position.y, e.position.z, 0, 1.5, 0);
                sender.sendMessage("Gave " + (count - leftover) + "x " + mat.itemName()
                        + " (dropped " + leftover + " — inventory full)");
            } else {
                sender.sendMessage("Gave " + count + "x " + mat.itemName());
            }
        });

        // Built-in: game mode self-service. There is no op/permission
        // system yet, so the authority line is the server default: on a
        // survival server the command is locked for everyone (the wire
        // gate holds no matter what); on a creative server it's a
        // playstyle toggle (creative is already the default there).
        commandManager.register("gamemode", "set your game mode: /gamemode <survival|creative>", (sender, args) -> {
            if (defaultGameMode != net.openvoxel.engine.net.Protocol.MODE_CREATIVE) {
                sender.sendMessage("Gamemode is locked on this survival server.");
                return;
            }
            if (args.length < 1) {
                sender.sendMessage("Usage: /gamemode <survival|creative>");
                return;
            }
            int mode;
            if (args[0].equalsIgnoreCase("creative")) mode = net.openvoxel.engine.net.Protocol.MODE_CREATIVE;
            else if (args[0].equalsIgnoreCase("survival")) mode = net.openvoxel.engine.net.Protocol.MODE_SURVIVAL;
            else { sender.sendMessage("Unknown mode: " + args[0]); return; }
            sender.setGameMode(mode);
            sender.sendMessage("Game mode set to " + args[0].toLowerCase(java.util.Locale.ROOT) + ".");
        });

        // Built-in: weather control (testing/admin). Forces the form for
        // everyone; "auto" returns to the random cycle. Creative-gated so
        // survival players can't hold the world hostage to weather.
        commandManager.register("weather", "world weather: /weather <clear|rain|snow|auto>", (sender, args) -> {
            PlayerEntity e = sender.getEntity();
            if (e == null) { sender.sendMessage("Not spawned yet."); return; }
            if (e.gameMode != net.openvoxel.engine.net.Protocol.MODE_CREATIVE) {
                sender.sendMessage("Survival: /weather is disabled on this server.");
                return;
            }
            if (args.length < 1) {
                sender.sendMessage("Usage: /weather <clear|rain|snow|auto>");
                return;
            }
            String m = args[0].toLowerCase(java.util.Locale.ROOT);
            int w;
            switch (m) {
                case "clear": w = Protocol.WEATHER_CLEAR; break;
                case "rain": w = Protocol.WEATHER_RAIN; break;
                case "snow": w = Protocol.WEATHER_SNOW; break;
                case "auto": w = -1; break;
                default: sender.sendMessage("Unknown weather: " + args[0]); return;
            }
            forcedWeather = w;
            sender.sendMessage(w < 0 ? "Weather: auto cycle."
                    : "Weather forced to " + m + " (use /weather auto to resume the cycle).");
        });

        // Built-in: spawn a debug NPC (a player-model entity whose hitbox is
        // derived from the model) two blocks ahead, so entity hitbox
        // collision can be tested in-game.
        commandManager.register("debugentity", "spawn a debug NPC in front of you", (sender, args) -> {
            PlayerEntity e = sender.getEntity();
            if (e == null) { sender.sendMessage("Not spawned yet."); return; }
            if (e.gameMode != Protocol.MODE_CREATIVE) {
                sender.sendMessage("Survival: /debugentity is disabled on this server.");
                return;
            }
            double yawRad = Math.toRadians(e.yaw);
            DebugEntity npc = new DebugEntity();
            npc.position.set(e.position.x - Math.sin(yawRad) * 2.0,
                    e.position.y,
                    e.position.z - Math.cos(yawRad) * 2.0);
            npc.yaw = e.yaw + 180f; // face the player
            world.addEntity(npc);
            broadcastToJoined(enc(debugSpawnPacket(npc)));
            sender.sendMessage("Spawned debug NPC #" + npc.entityId);
        });
    }

    /** The plugin-facing API. Used by ServerMain to load plugins. */
    public Server pluginApi() { return pluginApi; }

    public void start(int port) throws IOException {
        // Item registry must be populated before world load: persisted
        // stacks (player inventories, container contents, drops) resolve
        // their materials by id/name during NBT reads.
        ServerItems.registerAll(); // v12: items live in code, server-owned
        // Station crafting recipes: recipes/*.json in the server's working
        // directory (seeded with the bundled defaults on first run).
        RecipeRegistry.load(new java.io.File("recipes"));
        world.loadEntities(); // returning players resume from their entity
        // Drops persisted with the world rejoin the sim, so their despawn
        // timers and pickup keep working across a restart.
        for (Entity e : world.entities()) {
            if (e instanceof ItemEntity) {
                itemEntities.put(e.entityId, (ItemEntity) e);
                wireItemVelocity((ItemEntity) e);
            }
        }
        listener = new ServerSocket(port);
        Thread t = new Thread(this::acceptLoop, "openvoxel-server");
        t.setDaemon(true);
        t.start();
        simThread = new Thread(this::simLoop, "water-sim");
        simThread.setDaemon(true);
		System.out.println("[server] starting sim thread");
        simThread.start();
        System.out.println("[server] listening on :" + actualPort()
                + (onlineMode ? " (online-mode, server-id="
                    + ((serverId != null && !serverId.isEmpty()) ? serverId : "auto-from-client") + ")"
                    : " (offline-mode)"));
    }

    /** 20 Hz water sim + health tick + periodic chunk unload. One bad tick must never kill it. */
    private void simLoop() {
        int ticks = 0;
        while (running) {
            try { Thread.sleep(50); } catch (InterruptedException e) { break; }
            try {
                waterSim.tick();
                fallSim.tick();
                fireSim.tick();
                tickFallingEntities();
                tickItemEntities();
                tickHealth();
                tickInventorySync();
                tickCrafting();
                scheduler.tick();
                tickWeather(ticks);
            } catch (Throwable t) {
                System.err.println("[water-sim] tick failed (sim stays alive):");
                t.printStackTrace();
            }
            if (++ticks >= 600) { // ~30 s
                ticks = 0;
                try {
                    unloadFarChunks();
                } catch (Throwable t) {
                    t.printStackTrace();
                }
            }
        }
    }

    /** Evict chunks beyond view distance of every player (dedicated servers
     *  have no client render loop to do this). Saves dirty chunks first. */
    private void unloadFarChunks() {
        java.util.List<long[]> centers = new java.util.ArrayList<>();
        for (ClientConn c : clients) {
            if (c.pluginPlayer() != null && c.lastChunkX != Integer.MIN_VALUE) {
                centers.add(new long[]{c.lastChunkX, c.lastChunkZ});
            }
        }
        java.util.List<long[]> unloaded = world.unloadChunksBeyondAll(centers, VIEW_DISTANCE + 1);
        PluginManager pm = plugins;
        if (pm != null) {
            for (long[] cc : unloaded) {
                pm.post(new ChunkUnloadEvent((int) cc[0], (int) cc[1]));
            }
        }
    }

    public int actualPort() { return listener == null ? -1 : listener.getLocalPort(); }

    public void stop() {
        running = false;
        if (plugins != null) {
            for (Plugin p : plugins.getPlugins()) {
                commandManager.unregisterAll(p);
                scheduler.cancelAll(p);
            }
            ((PluginManagerImpl) plugins).disableAll();
        }
        scheduler.shutdown(); // stop the plugin async pool
        try { if (listener != null) listener.close(); } catch (IOException ignored) {}
        // Stop the sim first so it can't mutate chunks mid-save.
        if (simThread != null) {
            simThread.interrupt();
            try { simThread.join(2000); } catch (InterruptedException ignored) {}
        }
        for (ClientConn c : clients) c.forceClose();
        for (Thread ct : clientThreads) {
            try { ct.join(1000); } catch (InterruptedException ignored) {}
        }
        // Drop in-flight chunk gen/encode tasks before the final save.
        chunkStreamPool.shutdownNow();
        world.save();
        // Release the world's persistent save handles (SaveManager keeps one
        // read + one write RandomAccessFile open for its lifetime).
        world.close();
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket s = listener.accept();
                s.setTcpNoDelay(true);
                // Slowloris guard: pre-auth reads time out; cleared after join.
                s.setSoTimeout(15000);
                if (clients.size() >= MAX_PLAYERS) {
                    try {
                        KickPacket full = new KickPacket();
                        full.reason = "server full";
                        Protocol.writeFrame(new DataOutputStream(s.getOutputStream()),
                                enc(full));
                    } catch (IOException ignored) {}
                    try { s.close(); } catch (IOException ignored) {}
                    continue;
                }
                ClientConn conn = new ClientConn(s);
                clients.add(conn);
                Thread t = new Thread(conn, "client-" + s.getRemoteSocketAddress());
                t.setDaemon(true);
                clientThreads.add(t);
                t.start();
            } catch (IOException e) {
                if (running) e.printStackTrace();
            }
        }
    }

    // ---------- auth ----------

    /** Shared auth-server GET with 5s timeouts. Returns the connection with
     *  the response code already fetched; caller reads the body if needed
     *  and calls disconnect(). Returns null on any transport error. */
    private HttpURLConnection authGet(String pathAndQuery, String bearerToken) {
        try {
            HttpURLConnection http = (HttpURLConnection)
                    new URL(authServer + pathAndQuery).openConnection();
            if (bearerToken != null)
                http.setRequestProperty("Authorization", "Bearer " + bearerToken);
            http.setConnectTimeout(5000);
            http.setReadTimeout(5000);
            http.getResponseCode(); // force the request now, inside the try
            return http;
        } catch (Exception e) {
            return null;
        }
    }

    /** Verifies a joining player against the session server (hasJoined). */
    private boolean verifySession(String username, String ip, String effectiveServerId) {
        if (!onlineMode) return true;
        HttpURLConnection http = null;
        try {
            String query = "username=" + URLEncoder.encode(username, "UTF-8")
                    + "&serverId=" + URLEncoder.encode(effectiveServerId, "UTF-8");
            // Only forward the player IP for real remote connections. A loopback
            // player is local to this host — their auth join-intent recorded their
            // PUBLIC IP (auth server is remote), so sending 127.0.0.1 here would
            // always fail the IP check with "ip mismatch".
            if (!isLoopback(ip)) {
                query += "&ip=" + URLEncoder.encode(ip, "UTF-8");
            }
            http = authGet("/session/hasJoined?" + query, null);
            return http != null && http.getResponseCode() == 200;
        } catch (Exception e) {
            System.out.println("[server] session check failed for " + username + ": " + e.getMessage());
            return false;
        } finally {
            if (http != null) http.disconnect();
        }
    }

    /**
     * Validates the session token the client presented in HELLO directly
     * against the auth server, and checks it belongs to the claimed username.
     * Fails CLOSED: any error (auth server down, bad token) rejects the join.
     */
    private boolean verifyToken(String username, String token, String playerIp) {
        if (token == null || token.isEmpty()) return false;
        HttpURLConnection http = null;
        try {
            // ALWAYS forward the player's socket IP (&ip=), even loopback:
            // &ip= marks this as a game-server validation, which is exempt
            // from the auth server's device lock (this machine has no device
            // id — the join intent the client created at /session/join is the
            // device-bound proof). Omitting it for loopback made the auth
            // server enforce the lock against a header we never send and
            // every local online-mode join died as "device mismatch".
            String query = "";
            if (playerIp != null) {
                query = "?ip=" + URLEncoder.encode(playerIp, "UTF-8");
            }
            http = authGet("/auth/validate" + query, token);
            if (http == null || http.getResponseCode() != 200) return false;
            String body;
            try (java.io.InputStream in = http.getInputStream()) {
                body = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("\"username\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
            return m.find() && m.group(1).equals(username);
        } catch (Exception e) {
            System.out.println("[server] token validation error for " + username
                    + ": " + e.getMessage());
            return false;
        } finally {
            if (http != null) http.disconnect();
        }
    }

    private static boolean isLoopback(String ip) {
        if (ip == null) return true;
        try {
            return java.net.InetAddress.getByName(ip).isLoopbackAddress();
        } catch (Exception e) {
            return false; // unresolvable: treat as remote, auth server decides
        }
    }

    // ---------- chunk streaming ----------

    /** Full-square stream: rebuilds the connection's unsent set as
     *  (square around ccx,ccz) minus sentChunks and submits it. Used on
     *  join, SET_RENDER_DISTANCE and multi-chunk jumps (teleport/respawn)
     *  where the incremental edge math doesn't apply. Returns the number
     *  of chunks SUBMITTED to the pool (not yet sent — sends are async). */
    private int streamChunksAround(ClientConn conn, int ccx, int ccz) {
        final int vd = conn.viewDistance;
        conn.unsent.clear();
        for (int dz = -vd; dz <= vd; dz++) {
            for (int dx = -vd; dx <= vd; dx++) {
                long k = ChunkKey.key(ccx + dx, ccz + dz);
                if (!conn.sentChunks.contains(k)) conn.unsent.add(k);
            }
        }
        return submitUnsent(conn);
    }

    /** Border crossing by ±1 chunk: streams only the entering edge strips
     *  (the chunks in the new square that weren't in the previous one)
     *  instead of rescanning the whole (2vd+1)² square. Chunks that left
     *  the square drop out of the unsent set; previously skipped/rejected
     *  chunks are still in it, so every crossing retries them. */
    private int streamEdgeStrips(ClientConn conn, int ccx, int ccz, int pcx, int pcz) {
        final int vd = conn.viewDistance;
        // Entering strips: the far column/row of the new square.
        if (ccx != pcx) {
            int ex = ccx + (ccx > pcx ? vd : -vd);
            for (int dz = -vd; dz <= vd; dz++) addUnsent(conn, ex, ccz + dz);
        }
        if (ccz != pcz) {
            int ez = ccz + (ccz > pcz ? vd : -vd);
            for (int dx = -vd; dx <= vd; dx++) addUnsent(conn, ccx + dx, ez);
        }
        // Leaving strips: the far column/row of the OLD square — no longer
        // candidates (pruneSentChunks forgets them from sentChunks when
        // they fall out of the client's unload range).
        if (ccx != pcx) {
            int lx = pcx + (ccx > pcx ? -vd : vd);
            for (int dz = -vd; dz <= vd; dz++) conn.unsent.remove(ChunkKey.key(lx, pcz + dz));
        }
        if (ccz != pcz) {
            int lz = pcz + (ccz > pcz ? -vd : vd);
            for (int dx = -vd; dx <= vd; dx++) conn.unsent.remove(ChunkKey.key(pcx + dx, lz));
        }
        return submitUnsent(conn);
    }

    /** Adds a chunk to the unsent set unless the client already has it. */
    private static void addUnsent(ClientConn conn, int cx, int cz) {
        long k = ChunkKey.key(cx, cz);
        if (!conn.sentChunks.contains(k)) conn.unsent.add(k);
    }

    /** Border-crossing dispatch: ±1 crossings stream only the entering edge
     *  strips; anything else (first crossing after join, teleport, respawn
     *  jump) falls back to the full square. Long math: chunk coords near
     *  the int extremes would overflow the difference. */
    private void onChunkCrossing(ClientConn conn, int ccx, int ccz, int pcx, int pcz) {
        if (pcx == Integer.MIN_VALUE || pcz == Integer.MIN_VALUE
                || Math.abs((long) ccx - pcx) > 1 || Math.abs((long) ccz - pcz) > 1) {
            streamChunksAround(conn, ccx, ccz);
        } else {
            streamEdgeStrips(conn, ccx, ccz, pcx, pcz);
        }
    }

    /** Submits every unsent, not-in-flight chunk to the pool. Weakly
     *  consistent iteration is fine: the set is only ever drained by this
     *  method and the tasks themselves, and a missed entry is retried by
     *  the next crossing. */
    private int submitUnsent(ClientConn conn) {
        int submitted = 0;
        for (Long k : conn.unsent) {
            if (conn.sentChunks.contains(k)) {
                conn.unsent.remove(k); // sent while we iterated
                continue;
            }
            if (conn.pendingChunks.contains(k)) continue; // in flight
            if (!submitChunkStream(conn, (int) (k >> 32), (int) (long) k)) break; // queue full
            submitted++;
        }
        return submitted;
    }

    /** Registers a chunk as in-flight and hands gen+encode to the pool.
     *  The pendingChunks registration happens BEFORE execute() so a
     *  BLOCK_UPDATE racing the submission is deferred behind the chunk
     *  frame (see ClientConn.sendBlockUpdate). If the pool rejects the
     *  task (saturated queue / shutdown), the registration is rolled back
     *  and the chunk stays in the unsent set for the next crossing. */
    private boolean submitChunkStream(ClientConn conn, int cx, int cz) {
        long key = ChunkKey.key(cx, cz);
        conn.pendingChunks.add(key);
        boolean ok = false;
        try {
            chunkStreamPool.execute(() -> genAndSendChunk(conn, cx, cz, key));
            ok = true;
        } catch (java.util.concurrent.RejectedExecutionException e) {
            // Queue saturated: a full 32-chunk view square is 4225 chunks,
            // far more than the 512-slot queue. Not an error — the chunk
            // stays in the unsent set and pumpUnsent() retries it as the
            // queue drains. Never let this escape and kill the reader thread.
            return false;
        } finally {
            if (!ok) {
                synchronized (conn.streamLock) {
                    conn.pendingChunks.remove(key);
                    flushHeldUpdates(conn, key);
                }
            }
        }
        return true;
    }

    /** Tops the pool back up after a chunk completes: submits one more
     *  unsent chunk if any is waiting. Lets a large view square drain
     *  through the bounded queue without ever blocking the caller. */
    private void pumpUnsent(ClientConn conn) {
        if (conn.unsent.isEmpty()) return;
        for (Long k : conn.unsent) {
            if (conn.sentChunks.contains(k)) {
                conn.unsent.remove(k);
                continue;
            }
            if (conn.pendingChunks.contains(k)) continue;
            submitChunkStream(conn, (int) (k >> 32), (int) (long) k);
            return;
        }
    }

    /** Pool task: loads/generates the chunk, encodes + deflates it with the
     *  connection's reused buffers, then queues the frame. The queue +
     *  bookkeeping + held-update flush happen atomically under the
     *  connection's streamLock so block updates can never jump the queue
     *  ahead of the chunk they belong to (a chunk frame contains the
     *  pre-edit state and would overwrite a newer edit). */
    private void genAndSendChunk(ClientConn conn, int cx, int cz, long key) {
        try {
            boolean isNew = world.getChunkIfLoaded(cx, cz) == null;
            Chunk chunk;
            try {
                chunk = world.getChunk(cx, cz); // load/generate off the reader thread
            } catch (RuntimeException t) {
                // A corrupt/unreadable saved chunk must degrade gracefully —
                // never kill the connection (that dropped the client to a
                // "fresh world" screen and masked the real save problem).
                // The chunk stays in the unsent set; the next border
                // crossing retries it.
                System.err.println("[server] chunk " + cx + "," + cz
                        + " failed to load, skipping (retried on next crossing): "
                        + t.getMessage());
                return;
            }
            if (isNew && plugins != null) {
                plugins.post(new ChunkLoadEvent(cx, cz));
            }
            byte[] frame = conn.buildChunkFrame(cx, cz, chunk);
            synchronized (conn.streamLock) {
                conn.send(frame); // chunk first...
                conn.sentChunks.add(key);
                conn.pendingChunks.remove(key);
                flushHeldUpdates(conn, key); // ...then its held updates
            }
            conn.unsent.remove(key);
        } catch (Throwable t) {
            // Never kill the pool thread. The chunk stays in the unsent set
            // and is retried on the next border crossing.
            synchronized (conn.streamLock) {
                conn.pendingChunks.remove(key);
                flushHeldUpdates(conn, key);
            }
            System.err.println("[server] chunk stream failed for " + cx + "," + cz + ": " + t);
        } finally {
            pumpUnsent(conn);
        }
    }

    /** Drains updates held while a chunk was in flight. Caller holds
     *  streamLock. */
    private static void flushHeldUpdates(ClientConn conn, long key) {
        java.util.List<byte[]> held = conn.heldUpdates.remove(key);
        if (held != null) {
            for (byte[] f : held) conn.send(f);
        }
    }

    /** Single authoritative edit path: write, broadcast, reschedule liquids.
     *  Used by both the SET_BLOCK handler and the plugin API. */
    void applyEdit(int x, int y, int z, long state) {
        if (y < 0 || y >= Chunk.HEIGHT) return;
        world.setBlock(x, y, z, new AbstractBlock(state));
        broadcastBlockUpdate(x, y, z, state);
        waterSim.scheduleAround(x, y, z);
        fallSim.scheduleAround(x, y, z);
        fireSim.scheduleAround(x, y, z);
    }

    /** Encodes a packet into a frame. In-memory encoding cannot fail. */
    static byte[] enc(Packet p) {
        try {
            return Packets.encode(p);
        } catch (IOException e) {
            throw new RuntimeException(e); // ByteArrayOutputStream can't fail
        }
    }

    /** SPAWN: force the receiving client to a position. flags bit 0 = respawn. */
    private static SpawnPacket snap(double x, double y, double z, int flags) {
        SpawnPacket p = new SpawnPacket();
        p.x = x; p.y = y; p.z = z; p.flags = flags;
        return p;
    }

    private void broadcastBlockUpdate(int x, int y, int z, long state) {
        BlockUpdatePacket p = new BlockUpdatePacket();
        p.x = x; p.y = y; p.z = z; p.state = state;
        byte[] frame = enc(p);
        // Per-connection ordering guard: if this chunk's full CHUNK frame is
        // still being generated/encoded for a client, the update is HELD until
        // the frame is queued — otherwise the (older) chunk data would land
        // after the edit and overwrite it on the client.
        long chunkKey = ChunkKey.key(Math.floorDiv(x, Chunk.SIZE), Math.floorDiv(z, Chunk.SIZE));
        for (ClientConn c : clients) {
            if (!c.joined) continue; // pre-login: the join snapshot carries current blocks
            c.sendBlockUpdate(chunkKey, frame); // queued; a dead/slow client drops itself, never stalls others
        }
    }

    /** Process pending falls from the sim, tick active falling entities,
     *  and convert landed ones back to world BlockRegistry. */
    private void tickFallingEntities() {
        // 1. Drain new falls: remove the block from the world, spawn the entity.
        java.util.List<FallingBlockSimulator.PendingFall> falls = fallSim.drainPending();
        if (falls != null) {
            for (FallingBlockSimulator.PendingFall f : falls) {
                // NOTE: multiple blocks can fall in the SAME column (a stack),
                // so entities are keyed by entityId, never by column.
                // Veto check: the sim already checked approver; here we just
                // confirm the source cell still holds the expected block.
                long cur = world.getState(f.x, f.y, f.z);
                if (cur != f.state) continue; // block changed since schedule
                // Entity spawn gate: cancel leaves the block untouched.
                PluginManager pm = plugins;
                FallingBlockEntity ent = new FallingBlockEntity(f.state);
                ent.position.set(f.x + 0.5, f.y + 0.5, f.z + 0.5); // center of cell
                wireFallingEntity(ent);
                if (pm != null) {
                    EntitySpawnEvent spawn = new EntitySpawnEvent(ent);
                    pm.post(spawn);
                    if (spawn.isCancelled()) continue;
                }
                // Remove the block from the world (the entity replaces it).
                world.setBlock(f.x, f.y, f.z,
                        new AbstractBlock(BlockState.make(
                                BlockRegistry.AIR.getId())));
                broadcastBlockUpdate(f.x, f.y, f.z,
                        BlockState.make(BlockRegistry.AIR.getId()));

                world.addEntity(ent);
                fallingEntities.put(ent.entityId, ent);

                // Broadcast the spawn: clients animate the fall locally.
                broadcastToJoined(enc(fallingSpawnPacket(ent)));

                // Re-evaluate the column: a block resting on the one that
                // just started falling may now fall too.
                fallSim.scheduleAround(f.x, f.y, f.z);
                // Everything stacked ABOVE the source (along +up) may lose
                // support too - schedule the whole run so cascades work.
                // (planet branch: world.planet().upAt(f.x + 0.5, f.y + 0.5, f.z + 0.5))
                org.joml.Vector3d sup = new org.joml.Vector3d(0, 1, 0);
                double sax = Math.abs(sup.x), say = Math.abs(sup.y), saz = Math.abs(sup.z);
                int sUpAxis = (sax >= say && sax >= saz) ? 0 : (say >= saz ? 1 : 2);
                int sUpSign = sup.get(sUpAxis) >= 0 ? 1 : -1;
                int[] stack = {f.x, f.y, f.z};
                for (int n = 0; n < Chunk.HEIGHT; n++) {
                    stack[sUpAxis] += sUpSign;
                    if (stack[1] < 0 || stack[1] >= Chunk.HEIGHT) break;
                    long st = world.getState(stack[0], stack[1], stack[2]);
                    if (!BlockRegistry.byId(
                            BlockState.typeId(st)).isFallingBlock()) break;
                    fallSim.schedule(stack[0], stack[1], stack[2]);
                }
            }
        }

        // 2. Tick active entities, convert landed ones back to BlockRegistry.
        if (fallingEntities.isEmpty()) return;
        java.util.Iterator<java.util.Map.Entry<Integer, FallingBlockEntity>> it
                = fallingEntities.entrySet().iterator();
        while (it.hasNext()) {
            FallingBlockEntity ent = it.next().getValue();
            // (planet branch: refresh ent.up from world.planet().upAt(...) here)
            org.joml.Vector3d upv = new org.joml.Vector3d(0, 1, 0);
            ent.tick();
            int bx = (int) Math.floor(ent.position.x);
            int by = (int) Math.floor(ent.position.y);
            int bz = (int) Math.floor(ent.position.z);
            // Landing: the cell one step along the planet's -up is solid (or
            // out of the world). "Down" is -up, not world -Y: on a side face
            // a Y-only check never fires and the block falls straight
            // through the planet.
            double uax = Math.abs(upv.x), uay = Math.abs(upv.y), uaz = Math.abs(upv.z);
            int upAxis = (uax >= uay && uax >= uaz) ? 0 : (uay >= uaz ? 1 : 2);
            int upSign = upv.get(upAxis) >= 0 ? 1 : -1;
            int[] belowCell = {bx, by, bz};
            belowCell[upAxis] -= upSign;
            boolean belowOutOfWorld = belowCell[1] < 0 || belowCell[1] >= Chunk.HEIGHT;
            if (belowOutOfWorld || BlockRegistry.byId(
                    BlockState.typeId(world.getState(
                            belowCell[0], belowCell[1], belowCell[2]))).isSolid()) {
                // The ride is becoming a solid block: put passengers down first.
                if (ent.isVehicle()) {
                    for (Entity p
                            : new java.util.ArrayList<>(ent.getPassengers())) dismount(p);
                }
                // Snap to the cell and place the block.
                int landY = Math.max(0, by);
                world.setBlock(bx, landY, bz,
                        new AbstractBlock(ent.blockState));
                broadcastBlockUpdate(bx, landY, bz, ent.blockState);
                world.removeEntity(ent.entityId);
                it.remove();
                PluginManager pm = plugins;
                if (pm != null) pm.post(new EntityDespawnEvent(ent));

                // Tell clients the entity is gone (they've already received
                // the BLOCK_UPDATE that replaces it visually).
                EntityRemovePacket rem = new EntityRemovePacket();
                rem.entityId = ent.entityId;
                broadcastToJoined(enc(rem));

                // Neighbors re-evaluate.
                fallSim.scheduleAround(bx, landY, bz);
                // Water refills the cell the block vacated at spawn.
                waterSim.scheduleAround(bx, landY, bz);
            }
        }
    }

    // ------------------------------------------------------------------
    // Ground drops (phase 5): tossed stacks live on as ItemEntity until
    // a player absorbs them or they despawn. Reader threads spawn drops
    // (click-drop, cursor return), the sim thread ticks them — the same
    // cross-thread split falling blocks use.
    // ------------------------------------------------------------------

    /** Spawns a ground drop with an initial toss velocity. The spawn
     *  gate is EntitySpawnEvent (cancel = nothing spawns), matching the
     *  falling-block helper. Returns the live entity, null on a veto. */
    ItemEntity spawnDrop(ItemStack stack, double x, double y, double z,
                                 double vx, double vy, double vz) {
        if (stack == null || stack.count() <= 0) return null;
        ItemEntity ent = new ItemEntity(stack);
        ent.position.set(x, y, z);
        ent.velocity.set(vx, vy, vz);
        PluginManager pm = plugins;
        if (pm != null) {
            EntitySpawnEvent spawn = new EntitySpawnEvent(ent);
            pm.post(spawn);
            if (spawn.isCancelled()) return null;
        }
        world.addEntity(ent);
        itemEntities.put(ent.entityId, ent);
        wireItemVelocity(ent);
        broadcastDropSpawn(ent);
        return ent;
    }

    /** Plugin velocity changes on a ground drop (throw it, lob it) hit the
     *  wire immediately; clients integrate the new trajectory from there. */
    void wireItemVelocity(ItemEntity ent) {
        ent.velocitySink = e -> {
            EntityVelocityPacket p = new EntityVelocityPacket();
            p.entityId = e.entityId;
            p.vx = e.velocity.x; p.vy = e.velocity.y; p.vz = e.velocity.z;
            broadcastToJoined(p);
        };
    }

    /** Player-initiated drop (click-drop, cursor return): spawned at the
     *  eye (~1.5 up) and thrown along the view — 5.5 blocks/s horizontal,
     *  1.5 up, MC-style "thrown from hands". The horizontal direction
     *  reuses the engine's look vector (InputHandler.pickBlockFromCamera). */
    private ItemEntity dropFromPlayer(ClientConn c, ItemStack stack) {
        PlayerEntity pe = c.playerEntity;
        if (pe == null) return null;
        double ex = c.hasPos ? c.px : pe.position.x;
        double ey = (c.hasPos ? c.py : pe.position.y) + 1.5;
        double ez = c.hasPos ? c.pz : pe.position.z;
        double yawRad = Math.toRadians(c.yaw);
        ItemEntity ent = spawnDrop(stack, ex, ey, ez,
                // Wire yaw is -camera.yaw (remote-render convention), and the
                // camera look vector is (sin cy, -cos cy) — so with cy = -c.yaw
                // the horizontal toss is (-sin(c.yaw), -cos(c.yaw)).
                // 5.5 horizontal lands ~2.2 blocks out (flight ~0.4s at
                // gravity 26) — one block further than the old 3.0 toss.
                -Math.sin(yawRad) * 5.5, 1.5, -Math.cos(yawRad) * 5.5);
        // Player-thrown drops take MC's longer 40-tick delay instead of the
        // default 10: the toss flight is ~0.4 s, so at 10 the whole window is
        // spent in the air and the item is re-absorbed the tick it lands.
        // Set after spawnDrop (which broadcasts) because the spawn packet
        // carries only pos/velocity/stack - pickupDelay is server-side.
        if (ent != null) ent.pickupDelay = ItemEntity.PLAYER_DROP_PICKUP_DELAY;
        return ent;
    }

    /** ENTITY_SPAWN (type ITEM) carrying the stack — clients render the
     *  drop from this frame alone, no per-tick move packets. */
    private EntitySpawnPacket dropSpawnPacket(ItemEntity ent) {
        EntitySpawnPacket p = new EntitySpawnPacket();
        p.entityId = ent.entityId;
        p.x = ent.position.x; p.y = ent.position.y; p.z = ent.position.z;
        p.vx = ent.velocity.x; p.vy = ent.velocity.y; p.vz = ent.velocity.z;
        ItemSpawn is = new ItemSpawn();
        is.stack = ent.stack();
        p.payload = is;
        return p;
    }

    private void broadcastDropSpawn(ItemEntity ent) {
        broadcastToJoined(enc(dropSpawnPacket(ent)));
    }

    /** ENTITY_SPAWN (type FALLING_BLOCK) — clients animate the fall locally. */
    private EntitySpawnPacket fallingSpawnPacket(FallingBlockEntity ent) {
        EntitySpawnPacket p = new EntitySpawnPacket();
        p.entityId = ent.entityId;
        p.x = ent.position.x; p.y = ent.position.y; p.z = ent.position.z;
        p.vx = ent.velocity.x; p.vy = ent.velocity.y; p.vz = ent.velocity.z;
        FallingBlockSpawn fb = new FallingBlockSpawn();
        fb.blockState = ent.blockState;
        p.payload = fb;
        return p;
    }

    /** ENTITY_SPAWN (type DEBUG) — the NPC is static, clients render it from
     *  the spawn frame alone. */
    private EntitySpawnPacket debugSpawnPacket(DebugEntity ent) {
        EntitySpawnPacket p = new EntitySpawnPacket();
        p.entityId = ent.entityId;
        p.x = ent.position.x; p.y = ent.position.y; p.z = ent.position.z;
        p.vx = 0; p.vy = 0; p.vz = 0;
        DebugSpawn ds = new DebugSpawn();
        ds.yaw = ent.yaw;
        p.payload = ds;
        return p;
    }

    /** Removes a drop everywhere: world, tracking, plugins, clients. */
    private void removeDrop(ItemEntity ent) {
        world.removeEntity(ent.entityId);
        itemEntities.remove(ent.entityId);
        PluginManager pm = plugins;
        if (pm != null) pm.post(new EntityDespawnEvent(ent));
        EntityRemovePacket rem = new EntityRemovePacket();
        rem.entityId = ent.entityId;
        broadcastToJoined(enc(rem));
    }

    /** Respawns an already-removed drop with a fresh entity id, keeping
     *  the stack, position, and timers. Clients render a drop's stack
     *  from the spawn payload, so a count change (merge, partial pickup)
     *  can only reach them as remove + spawn. No EntitySpawnEvent here:
     *  this is a refresh of a live drop, not a new one — a veto would
     *  delete the items. */
    private ItemEntity respawnDrop(ItemEntity old) {
        ItemEntity fresh = new ItemEntity(old.stack());
        fresh.position.set(old.position);
        fresh.landed = old.landed;
        fresh.age = old.age;
        fresh.pickupDelay = old.pickupDelay;
        world.addEntity(fresh);
        itemEntities.put(fresh.entityId, fresh);
        wireItemVelocity(fresh);
        broadcastDropSpawn(fresh);
        return fresh;
    }

    /** Per-tick drop pass: fall integration + landing (landing needs
     *  world access — the same split FallingBlockEntity uses), then
     *  void/age despawn, merging, and player pickup. */
    private void tickItemEntities() {
        if (itemEntities.isEmpty()) return;

        // 1. Motion + lifetime: land on the first solid cell the feet
        //    enter while falling; the void (y<0) and old age despawn.
        java.util.List<ItemEntity> gone = null;
        for (ItemEntity ent : itemEntities.values()) {
            ent.tick();
            // Shared integration: gravity, the liquid float when the drop
            // opts in, and the solid landing rule. Identical to the world
            // tick and the client's prediction, so all three agree on the
            // rest position without any drop-specific code here.
            ent.integrate(world, 1.0 / VoxelEngine.WORLD_TICK_RATE);
            if (ent.position.y < 0 || ent.age >= ItemEntity.DESPAWN_AGE) {
                if (gone == null) gone = new java.util.ArrayList<>();
                gone.add(ent);
            }
        }
        if (gone != null) for (ItemEntity ent : gone) removeDrop(ent);

        // 2. Merge: landed, pickup-ready drops within 0.5 blocks
        //    (Chebyshev) fuse. Only a FULL absorb is taken — tryMerge
        //    moves what fits, and a partial move would grow a without
        //    shrinking b. Both old ids die so the merged count reaches
        //    clients in a fresh spawn payload.
        java.util.List<ItemEntity> mergeable = new java.util.ArrayList<>();
        for (ItemEntity ent : itemEntities.values()) {
            if (ent.landed && ent.pickupDelay == 0) mergeable.add(ent);
        }
        for (int i = 0; i < mergeable.size(); i++) {
            ItemEntity a = mergeable.get(i);
            if (!itemEntities.containsKey(a.entityId)) continue; // fused away
            for (int j = i + 1; j < mergeable.size(); j++) {
                ItemEntity b = mergeable.get(j);
                if (!itemEntities.containsKey(b.entityId)) continue;
                double dx = Math.abs(a.position.x - b.position.x);
                double dy = Math.abs(a.position.y - b.position.y);
                double dz = Math.abs(a.position.z - b.position.z);
                if (Math.max(dx, Math.max(dy, dz)) > 0.5) continue;
                ItemStack sa = a.stack(), sb = b.stack();
                if (!sa.isStackableWith(sb)
                        || sa.count() + sb.count() > sa.maxStack()) continue;
                a.tryMerge(b); // moves b's whole count into a's stack
                removeDrop(a);
                removeDrop(b);
                mergeable.set(i, respawnDrop(a)); // chains keep merging this tick
            }
        }

        // 3. Pickup: a joined, living player within reach absorbs the
        //    stack into their inventory (the dirty listener flags the
        //    resync). A partial absorb respawns the leftover so clients
        //    see the reduced count. One pickup per tick per drop.
        for (ItemEntity ent : itemEntities.values()) {
            if (ent.pickupDelay > 0) continue;
            for (ClientConn c : clients) {
                PlayerEntity pe = c.playerEntity;
                if (!c.joined || pe == null || pe.dead) continue;
                double dx = Math.abs(pe.position.x - ent.position.x);
                double dy = Math.abs(pe.position.y - ent.position.y);
                double dz = Math.abs(pe.position.z - ent.position.z);
                if (Math.max(dx, dz) > 1.2 || dy > 2.0) continue;
                if (plugins != null && c.pluginPlayer != null) {
                    ItemPickupEvent pe2 = new ItemPickupEvent(c.pluginPlayer, ent);
                    plugins.post(pe2);
                    if (pe2.isCancelled()) continue; // stays on the ground
                }
                int left = pe.inventory().add(ent.stack());
                if (left == ent.stack().count()) continue; // full: try the next player
                if (left > 0) {
                    ent.stack().setCount(left);
                    removeDrop(ent);
                    respawnDrop(ent);
                } else {
                    removeDrop(ent);
                }
                break;
            }
        }
    }

    // ---- riding ----

    /** Mounts a passenger onto a vehicle. Fires EntityMountEvent
     *  (cancellable) before anything changes; a riding player's client is
     *  told via ENTITY_RIDE and locks to the seat. Everyone else sees the
     *  sitting pose + vehicle-synced position through the normal
     *  PLAYER_STATE relay. */
    public boolean mount(Entity passenger, Entity vehicle) {
        if (passenger == null || vehicle == null || passenger.dead || vehicle.dead) return false;
        PluginManager pm = plugins;
        if (pm != null) {
            EntityMountEvent e =
                    new EntityMountEvent(passenger, vehicle);
            pm.post(e);
            if (e.isCancelled()) return false;
        }
        if (!passenger.startRiding(vehicle)) return false; // self/cycle guard
        passenger.setSitting(false); // riding replaces sitting
        ClientConn c = findConn(passenger);
        if (c != null) {
            c.poseFlags = Protocol.POSE_RIDING;
            c.sendRide(vehicle.entityId);
        }
        return true;
    }

    /** Sits an entity down with no vehicle (the ground, a chair) or stands
     *  it back up. Sitting players get ENTITY_RIDE(-1) and their client
     *  freezes in place; sneak stands up. Sitting while riding first
     *  dismounts. */
    public void setSitting(Entity entity, boolean sitting) {
        if (entity == null || sitting == entity.isSitting()) return;
        if (sitting && entity.getVehicle() != null) dismount(entity);
        entity.setSitting(sitting);
        ClientConn c = findConn(entity);
        if (c != null) {
            c.px = entity.position.x; c.py = entity.position.y; c.pz = entity.position.z;
            if (sitting) {
                c.poseFlags = Protocol.POSE_SITTING;
                c.sendRide(-1);
            } else {
                c.poseFlags &= ~Protocol.POSE_SITTING;
                c.sendRide(0);
                // Snap the client back to its feet so it doesn't drift from
                // wherever its frozen position ended up.
                c.send(snap(c.px, c.py, c.pz, 0));
            }
            // Everyone watching sees the pose change immediately.
            c.broadcastState();
        }
    }

    /** Dismounts a passenger from whatever it is riding (no-op when not
     *  riding). The rider steps off at the vehicle's seat; a player gets
     *  the ENTITY_RIDE(0) confirm plus a position snap so their client
     *  doesn't keep sliding with the old vehicle. */
    public void dismount(Entity passenger) {
        if (passenger == null) return;
        Entity vehicle = passenger.getVehicle();
        if (vehicle == null) return;
        passenger.stopRiding();
        passenger.position.set(vehicle.position.x,
                vehicle.position.y + vehicle.rideOffsetY(), vehicle.position.z);
         ClientConn c = findConn(passenger);
         if (c != null) {
             c.px = passenger.position.x; c.py = passenger.position.y; c.pz = passenger.position.z;
             c.poseFlags &= ~Protocol.POSE_RIDING;
             c.sendRide(0);
            c.send(snap(c.px, c.py, c.pz, 0));
        }
        PluginManager pm = plugins;
        if (pm != null) pm.post(new EntityDismountEvent(passenger, vehicle));
    }

    /** The connection owning an entity (players only), or null. */
    private ClientConn findConn(Entity e) {
        if (e == null) return null;
        for (ClientConn c : clients) if (c.playerEntity == e) return c;
        return null;
    }

    /** Chat broadcast. sender null = system/server message. */
    void broadcastChat(String sender, String message) {
        byte[] frame = enc(ChatPacket.fromServer(
                sender == null ? "" : sender, message));
        for (ClientConn c : clients) {
            // Gate on joined: a plugin broadcasting during PlayerJoinEvent
            // must not push CHAT ahead of the connecting client's HELLO_ACK
            // in its outbox (client reads the first frame as the handshake
            // response).
            if (!c.joined) continue;
            c.send(frame);
        }
        System.out.println("[chat] " + (sender == null ? "" : sender + ": ") + message);
    }

    /** Broadcast to every LOGGED-IN client. A connection mid-login must not
     *  receive any frame before its HELLO_ACK: the client reads the FIRST
     *  frame as the handshake response, and a sim-thread broadcast (entity
     *  spawn/remove/velocity, block update, weather/time/clouds) landing in
     *  the outbox ahead of the ack breaks the join ("unexpected handshake
     *  response 15"). Login completes only at HELLO_CONFIRM; broadcastChat
     *  and broadcastToOthers have always gated on joined for exactly this
     *  reason — every other broadcast must too. */
    private void broadcastToJoined(byte[] frame) {
        for (ClientConn c : clients) if (c.joined) c.send(frame);
    }

    private void broadcastToJoined(Packet p) { broadcastToJoined(enc(p)); }

    /** Hands relay (v10): remote clients render held items from
     *  ENTITY_HANDS; the owner's own hands arrive through its window-0
     *  sync, so the owner never gets its own frame. */
    private void broadcastHands(ClientConn conn) {
        byte[] frame = conn.handsFrame();
        if (frame != null) conn.broadcastToOthers(frame);
    }

    // ------------------------------------------------------------------
    // Server-authoritative health: liquid damage, regen, death.
    // Runs on the sim thread at 20 Hz — same cadence as the world tick
    // the tuning was designed for.
    // ------------------------------------------------------------------

    /** Per-tick health pass over every joined player. */
    private void tickHealth() {
        for (ClientConn c : clients) {
            PlayerEntity pe = c.playerEntity;
            if (pe == null || pe.dead || !c.joined) continue;

            // Liquid damage: the liquid occupying the feet cell hurts.
            int bx = (int) Math.floor(pe.position.x);
            int by = (int) Math.floor(pe.position.y);
            int bz = (int) Math.floor(pe.position.z);
            long feet = (by >= 0 && by < Chunk.HEIGHT) ? world.getState(bx, by, bz) : 0L;
            Block liquid = BlockRegistry.byId(
                    BlockState.typeId(feet));
            float dmg = LiquidProperties.of(liquid.getId()).damagePerTick;
            if (dmg > 0f) {
                c.sinceDamage = 0f;
                damageEntity(c, pe, dmg, EntityDamageEvent.Cause.LIQUID);
                if (pe.dead) continue;
            }

            // Regen: 1 HP every 2.5 s after 5 s without damage.
            c.sinceDamage += 0.05f;
            if (c.sinceDamage > 5f && pe.health < pe.maxHealth) {
                c.regenAccum += 0.05f / 2.5f;
                int whole = (int) c.regenAccum;
                if (whole > 0) {
                    c.regenAccum -= whole; // accumulation is consumed either way
                    PluginManager pm = plugins;
                    if (pm != null && c.pluginPlayer() != null) {
                        EntityRegainHealthEvent he = new EntityRegainHealthEvent(
                                pe, whole, EntityRegainHealthEvent.Reason.REGEN);
                        pm.post(he);
                        if (he.isCancelled()) continue;
                        whole = he.getAmount();
                    }
                    if (whole > 0) {
                        pe.health = Math.min(pe.maxHealth, pe.health + whole);
                        c.pushHealth();
                    }
                }
            }
        }
    }

    /** Per-tick inventory flush (v10): out-of-band mutations (plugin gives,
     *  engine-side edits) set coalesced dirty flags through the inventory
     *  listeners; clicks already answered themselves with targeted deltas.
     *  One full sync per dirty window per tick is the v1 safety net. */
    private void tickInventorySync() {
        for (ClientConn c : clients) {
            if (!c.joined || c.playerEntity == null) continue;
            if (c.inventoryDirty) {
                c.inventoryDirty = false;
                c.sendFullSync(0);
            }
            if (c.containerDirty && c.openWindowId != 0) {
                c.containerDirty = false;
                c.sendFullSync(c.openWindowId);
            }
        }
    }

    /** Station crafting: one craft per connection, timed in sim ticks. The
     *  ingredients were consumed when the craft started; the output lands in
     *  the inventory here (overflow drops at the player's feet). */
    private void tickCrafting() {
        for (ClientConn c : clients) {
            if (!c.joined || c.playerEntity == null || c.craftRecipe == null) continue;
            if (--c.craftTicksLeft > 0) continue;
            Recipe r = c.craftRecipe;
            c.craftRecipe = null;
            Material m = Material.byName(r.outputItem);
            if (m == null) continue;
            ItemStack out = new ItemStack(m, r.outputCount);
            int left = c.playerEntity.inventory().add(out);
            if (left > 0) {
                ItemStack overflow = out.copy();
                overflow.setCount(left);
                spawnDrop(overflow, c.px, c.py + 1.5, c.pz, 0, 1.5, 0);
            }
        }
    }

    /**
     * The single damage path: event → apply → death check → health push.
     * Plugin damage (VoxelServer.damage) and environmental damage both
     * come through here.
     */
    private void damageEntity(ClientConn c, Entity ent, float amount,
                              EntityDamageEvent.Cause cause) {
        PluginManager pm = plugins;
        if (pm != null) {
            EntityDamageEvent e = new EntityDamageEvent(ent, cause, amount);
            pm.post(e);
            if (e.isCancelled()) return;
            amount = e.getAmount();
        }
        if (amount <= 0f) return;
        // Fractional damage accumulates on the connection (player) so
        // sub-1-per-tick liquids still kill over time.
        if (c != null) {
            c.damageAccum += amount;
            int whole = (int) c.damageAccum;
            if (whole <= 0) return;
            c.damageAccum -= whole;
            amount = whole;
        }
        ent.health = Math.max(0f, ent.health - amount);
        if (ent.health <= 0f && !ent.dead) {
            ent.dead = true;
            if (pm != null) {
                // Player deaths get the richer event; EntityDeathEvent
                // handlers still see it through the superclass match.
                Player p = (c != null) ? c.pluginPlayer() : null;
                pm.post(p != null ? new PlayerDeathEvent(p, ent) : new EntityDeathEvent(ent));
            }
        }
        if (c != null) c.pushHealth();
    }

    /** Plugin API damage entry (no owning connection unless it's a player). */
    void damageFromApi(Entity ent, float amount,
                               EntityDamageEvent.Cause cause) {
        ClientConn owner = null;
        for (ClientConn c : clients) {
            if (c.playerEntity == ent) { owner = c; break; }
        }
        damageEntity(owner, ent, amount, cause);
    }

    /** Plugin view of this server. */
    private final Server pluginApi = new ServerImpl(this);

    // ------------------------------------------------------------------
    // Plugin API helpers: server info, time, weather, containers, health.
    // ------------------------------------------------------------------

    /** The connection currently driving a plugin Player handle, or null. */
    ClientConn connFor(Player p) {
        if (p == null) return null;
        for (ClientConn c : clients) {
            if (c.pluginPlayer() == p) return c;
        }
        return null;
    }

    /** Plugin API: set a player's health outright (clamped). Zero health
     *  goes through the damage path so the death events still fire. */
    void setHealthFromApi(Player p, float health) {
        ClientConn c = connFor(p);
        if (c == null) return;
        PlayerEntity pe = c.playerEntity;
        if (pe == null || pe.dead || !c.joined) return;
        float h = Math.max(0f, Math.min(pe.maxHealth, health));
        if (h <= 0f) {
            damageEntity(c, pe, pe.health, EntityDamageEvent.Cause.PLUGIN);
            return;
        }
        pe.health = h;
        c.pushHealth();
    }

    /** Plugin API: heal a player (fires EntityRegainHealthEvent CUSTOM). */
    void healFromApi(Player p, float amount) {
        ClientConn c = connFor(p);
        if (c == null) return;
        PlayerEntity pe = c.playerEntity;
        if (pe == null || pe.dead || !c.joined) return;
        if (!(amount > 0f)) return;
        int whole = Math.max(1, Math.round(amount));
        PluginManager pm = plugins;
        if (pm != null) {
            EntityRegainHealthEvent he = new EntityRegainHealthEvent(
                    pe, whole, EntityRegainHealthEvent.Reason.CUSTOM);
            pm.post(he);
            if (he.isCancelled()) return;
            whole = he.getAmount();
        }
        if (whole <= 0) return;
        pe.health = Math.min(pe.maxHealth, pe.health + whole);
        c.pushHealth();
    }

    /** Plugin API: set the time of day (ticks within the current day,
     *  wrapped). Re-anchors the wall clock and pushes TIME to every player. */
    void setWorldTime(long ticks) {
        int day = worldTicks / Protocol.DAY_TICKS;
        int t = (int) Math.floorMod(ticks, (long) Protocol.DAY_TICKS);
        clockBaseTicks = day * Protocol.DAY_TICKS + t;
        clockStartNanos = System.nanoTime();
        worldTicks = clockBaseTicks;
        lastDay = day; // same day: keep the rolled rain window
        for (ClientConn c : clients) {
            if (c.joined) c.pushTime();
        }
    }

    /** Plugin API: force the weather form (or WEATHER_AUTO) and push it. */
    void setWeatherForced(int weather) {
        forcedWeather = weather;
        for (ClientConn c : clients) {
            if (!c.joined) continue;
            c.pushWeather();
            c.pushClouds();
        }
    }

    /** Plugin API: open a container window on a player's client. */
    boolean openContainerFor(Player p, int x, int y, int z) {
        ClientConn c = connFor(p);
        return c != null && c.openContainerFromPlugin(x, y, z);
    }

    /** Plugin API: push the whole recipe book to every online player
     *  (after a runtime recipe registration). */
    void broadcastRecipeSync() {
        for (ClientConn c : clients) {
            if (c.joined) c.sendRecipeSync();
        }
    }

    /** Wires a falling entity so plugin velocity changes (thrown blocks)
     *  hit the wire immediately; clients integrate the new trajectory. */
    void wireFallingEntity(FallingBlockEntity ent) {
        ent.velocitySink = e -> {
            EntityVelocityPacket p = new EntityVelocityPacket();
            p.entityId = e.entityId;
            p.vx = e.velocity.x; p.vy = e.velocity.y; p.vz = e.velocity.z;
            broadcastToJoined(p);
        };
    }

    // ------------------------------------------------------------------
    // Container viewers (v10): an open container's Inventory has a SINGLE
    // dirty listener, and the engine already spends it on chunk-dirty
    // persistence. The first viewer replaces it with a dispatcher that
    // keeps the persistence job AND flags every viewer for a resync;
    // the last viewer leaving restores plain persistence wiring.
    // ------------------------------------------------------------------

    /** Open containers currently being viewed, keyed by block entity. */
    private final java.util.Map<ContainerBlockEntity, java.util.Set<ClientConn>> containerViewers
            = new java.util.concurrent.ConcurrentHashMap<>();

    /** The persistence half of a container's dirty notification: mark its
     *  chunk dirty so contents changes are saved — the job the engine's
     *  own listener did before a viewer took the slot over. */
    private void markContainerChunkDirty(BlockEntity be) {
        Chunk ch = world.getChunkIfLoaded(
                Math.floorDiv(be.x, Chunk.SIZE), Math.floorDiv(be.z, Chunk.SIZE));
        if (ch != null) ch.markDirty();
    }

    private void watchContainer(ContainerBlockEntity be, ClientConn c) {
        boolean[] created = new boolean[1];
        java.util.Set<ClientConn> viewers = containerViewers.computeIfAbsent(be, k -> {
            created[0] = true;
            return java.util.Collections.newSetFromMap(
                    new java.util.concurrent.ConcurrentHashMap<ClientConn, Boolean>());
        });
        if (created[0]) {
            be.inventory().setDirtyListener(() -> {
                markContainerChunkDirty(be);
                java.util.Set<ClientConn> vs = containerViewers.get(be);
                if (vs != null) for (ClientConn v : vs) v.containerDirty = true;
            });
        }
        viewers.add(c);
    }

    private void unwatchContainer(ContainerBlockEntity be, ClientConn c) {
        java.util.Set<ClientConn> viewers = containerViewers.get(be);
        if (viewers == null) return;
        viewers.remove(c);
        if (viewers.isEmpty() && containerViewers.remove(be, viewers)) {
            // No viewers left: restore plain persistence wiring.
            be.inventory().setDirtyListener(() -> markContainerChunkDirty(be));
        }
    }

    // ---------- per-client connection ----------

    /** Poison pill: a connection's writer writes everything queued before it, then closes. */
    private static final byte[] CLOSE = new byte[0];

    class ClientConn implements Runnable {
        private static final int OUTBOX_CAP = 512;

        final Socket socket;
        final DataInputStream in;
        final DataOutputStream out;
        /** All outbound frames. A dedicated writer owns the socket's write side,
         *  so a slow client only ever blocks its own threads, never a broadcast. */
        private final java.util.concurrent.BlockingQueue<byte[]> outbox =
                new java.util.concurrent.LinkedBlockingQueue<>(OUTBOX_CAP);
        /** Chunks this client has been sent. Concurrent: pool threads add on
         *  chunk-frame completion, the reader thread prunes on crossings. */
        private final java.util.Set<Long> sentChunks = java.util.concurrent.ConcurrentHashMap.newKeySet();
        /** Chunks inside the current stream square that still need sending
         *  (never sent, or a previous submission was skipped/rejected). */
        final java.util.Set<Long> unsent = java.util.concurrent.ConcurrentHashMap.newKeySet();
        /** Chunks submitted to the stream pool whose frame isn't queued yet.
         *  Registered before submission so racing BLOCK_UPDATEs defer. */
        final java.util.Set<Long> pendingChunks = java.util.concurrent.ConcurrentHashMap.newKeySet();
        /** BLOCK_UPDATEs held while their chunk's frame is in flight, keyed
         *  by chunk. Bounded by pendingChunks × edits-during-gen; a dead
         *  writer force-closes the connection, so nothing grows forever. */
        private final java.util.Map<Long, java.util.List<byte[]>> heldUpdates =
                new java.util.concurrent.ConcurrentHashMap<>();
        /** Guards the pendingChunks/heldUpdates transition in the stream
         *  tasks (queue chunk frame → mark sent → flush held updates) so a
         *  block update can never be queued between the frame and its
         *  bookkeeping. */
        final Object streamLock = new Object();
        /** Reused chunk deflater + grown compression scratch. Two pool
         *  threads can serve one connection, hence the synchronization. */
        private final Deflater chunkDeflater = new Deflater();
        private byte[] chunkCompBuf;

    /** Client's effective render distance (SET_RENDER_DISTANCE, clamped to
     *  2..VIEW_DISTANCE). Defaults to VIEW_DISTANCE until the client speaks —
     *  pre-feature clients behave exactly as before. */
    volatile int viewDistance = VIEW_DISTANCE;
        private String username = "?";
        private String uuid = "?";
    private volatile PlayerImpl pluginPlayer; // set after auth, before join fires
    /** Server-driven UI: id of the currently-open UI (0 = none).
     *  Increments per open so stale/forged client events never match. */
    private int openUiId;
    /** The open UI itself -- its holder is the only plugin that receives
     *  this connection's UI events. */
    private Ui openUi;
    volatile boolean joined;      // fully joined: participates in quit logging
    /** v15 login state machine: false from accept until HELLO_CONFIRM is
     *  read. While false, send() structurally refuses EVERY frame from ANY
     *  thread — the only pre-login traffic is the handshake itself, via
     *  sendHandshake() (HELLO_ACK, PONG, pre-login KICK). loggedIn=true
     *  (login phase: join sequence flows, broadcasts still wait for
     *  joined=true which flips when the world state is fully queued). */
    volatile boolean loggedIn;
        volatile int lastChunkX = Integer.MIN_VALUE, lastChunkZ = Integer.MIN_VALUE;
        private volatile double px, py, pz;
        private volatile boolean hasPos;
        private volatile float yaw, pitch; // client view; used for remote rendering
        private volatile int poseFlags;    // Protocol.POSE_* bits from PLAYER_POS
    /** Last state actually RELAYED to others: no-op heartbeats and
     *  unchanged re-sends are dropped instead of broadcast. */
    private double lastRelayX = Double.NEGATIVE_INFINITY, lastRelayY, lastRelayZ;
    private float lastRelayYaw, lastRelayPitch;
    private int lastRelayFlags = -1;

        // ---- server-authoritative health state (sim thread) ----
        /** Fractional damage carry — sub-1/tick liquids kill over time. */
        float damageAccum;
        /** Fractional regen carry (1 HP per 2.5 s). */
        float regenAccum;
        /** Seconds since the last damage tick; regen waits 5 s. */
        float sinceDamage = 999f;

        /** Pushes authoritative health/death to this client. */
        void pushHealth() {
            PlayerEntity pe = playerEntity;
            if (pe == null) return;
            HealthPacket p = new HealthPacket();
            p.health = pe.health;
            p.dead = pe.dead;
            send(p);
        }
        /** The player's world entity (set at join; persisted with the world). */
        private volatile PlayerEntity playerEntity;

        /** Mount/dismount confirmation (ENTITY_RIDE). vehicleId 0 = dismounted. */
        void sendRide(int vehicleEntityId) {
            EntityRidePacket p = new EntityRidePacket();
            p.vehicleId = vehicleEntityId;
            send(p);
        }

        // ---- server-authoritative inventory (protocol v10) ----
        /** Stack held on the cursor during window interactions; null = empty. */
        private ItemStack cursorStack;
        /** 0 = no container window; 1+ = the open container window id. */
        private int openWindowId;
        /** Block entity backing the open window (null when openWindowId == 0). */
        private ContainerBlockEntity openContainer;

    /** Last weather state pushed to this client (-1 = nothing yet). The
     *  sim thread re-samples each player's biome and pushes on change. */
    int lastWeather = -1;

    /** Push the weather for this player's column if it changed (sim
     *  thread; 1-byte WEATHER frame, at most every 2 s). */
    void pushWeather() {
        if (!hasPos) return;
        int w = weatherFor(px, pz);
        if (w == lastWeather) return;
        lastWeather = w;
        if (joined) {
            WeatherPacket p = new WeatherPacket();
            p.weather = w;
            send(p);
        }
    }

    int lastClouds = -1;

    /** Push the world clock (sim thread; 4-byte TIME frame every 2 s).
     *  Clients free-run at 20 tps between pushes, so this only corrects
     *  drift — but it's what makes every player's sun/moon identical. */
    void pushTime() {
        if (!joined) return;
        TimePacket p = new TimePacket();
        p.worldTicks = worldTicks;
        send(p);
    }

    /** Push sky cloud cover if it changed by ~2% (sim thread; 1-byte
     *  CLOUDS frame). The eased cover ramps up BEFORE scheduled rain, so
     *  heavy clouds telegraph the storm. */
    void pushClouds() {
        int u8 = Math.round(cloudCover * 255f);
        if (u8 == lastClouds) return;
        lastClouds = u8;
        if (joined) {
            CloudsPacket p = new CloudsPacket();
            p.cover = u8;
            send(p);
        }
    }
        /** Window ids increment so stale client packets never match a new window. */
        private int nextWindowId = 1;
        /** Coalesced full window-0 resync (set by the inventory dirty
         *  listener, flushed on the sim thread). */
        volatile boolean inventoryDirty;
        /** Coalesced open-window resync (set by the container dirty dispatcher). */
        volatile boolean containerDirty;

        /** A clicked slot resolved to its backing storage: a local index of
         *  an Inventory, or a hand (handId = SLOT_MAIN_HAND/SLOT_OFF_HAND). */
        private final class SlotRef {
            final Inventory inv;   // null = hand pseudo-slot
            final int local;       // index in inv (unused for hands)
            final int handId;      // reserved hand slot id, 0 = inventory slot

            SlotRef(Inventory inv, int local) { this.inv = inv; this.local = local; this.handId = 0; }
            SlotRef(int handId) { this.inv = null; this.local = 0; this.handId = handId; }
        }

        /** Hands as 1-slot pseudo-inventories so clicks treat them like slots. */
        private ItemStack getHand(int slotId) {
            PlayerEntity pe = playerEntity;
            if (pe == null) return null;
            return slotId == Protocol.SLOT_MAIN_HAND ? pe.mainHand() : pe.offHand();
        }

        private void setHand(int slotId, ItemStack stack) {
            PlayerEntity pe = playerEntity;
            if (pe == null) return;
            if (slotId == Protocol.SLOT_MAIN_HAND) pe.setMainHand(stack);
            else pe.setOffHand(stack);
        }

        /** Maps a wire (windowId, slotId) pair to its backing storage, or
         *  null when it falls outside the window's layout (out-of-range →
         *  the caller ignores the click and resyncs). Window 0: slots
         *  0..N-1 = player inventory. Window W: slots 0..M-1 = container,
         *  M..M+N-1 = player inventory. Both: hands at their reserved ids. */
        private SlotRef resolveSlot(int windowId, int slotId) {
            PlayerEntity pe = playerEntity;
            if (pe == null) return null;
            if (slotId == Protocol.SLOT_MAIN_HAND || slotId == Protocol.SLOT_OFF_HAND)
                return new SlotRef(slotId);
            if (slotId == Protocol.SLOT_CURSOR) return null; // not clickable v1
            int base = 0;
            if (windowId != 0) {
                ContainerBlockEntity be = openContainer;
                if (be == null || windowId != openWindowId) return null;
                Inventory inv = be.inventory();
                if (slotId < inv.size()) return new SlotRef(inv, slotId);
                base = inv.size();
            }
            int local = slotId - base;
            if (local >= 0 && local < pe.inventory().size())
                return new SlotRef(pe.inventory(), local);
            return null;
        }

        private ItemStack getSlot(SlotRef ref) {
            return ref.handId != 0 ? getHand(ref.handId) : ref.inv.get(ref.local);
        }

        /** Writes a stack into a resolved slot, enforcing the target's
         *  filter (hands have none). False = the filter rejected it. */
        private boolean setSlot(SlotRef ref, ItemStack stack) {
            if (ref.handId != 0) { setHand(ref.handId, stack); return true; }
            return ref.inv.set(ref.local, stack);
        }

        /** Writes back a stack that already lives in the slot (count
         *  mutations, removals) — the filter was consulted on the way in.
         *  Fires the dirty listener so persistence and resyncs see it. */
        private void putSlot(SlotRef ref, ItemStack stack) {
            if (ref.handId != 0) setHand(ref.handId, stack);
            else ref.inv.setSilently(ref.local, stack);
        }

        private void decCursor(int n) {
            if (cursorStack == null) return;
            cursorStack.setCount(cursorStack.count() - n);
            if (cursorStack.count() <= 0) cursorStack = null;
        }

        /** INVENTORY_SYNC frame for one window. Entries are (window slot →
         *  stack) pairs in window-slot space; a null stack CLEARS the slot
         *  client-side (StackIO writes materialId 0), so deltas heal
         *  emptied slots too. */
        private void sendInventorySync(int windowId, boolean full,
                                       java.util.Map<Integer, ItemStack> entries) {
            PlayerEntity pe = playerEntity;
            int hotbarSel = pe != null ? pe.hotbarSelection() : 0;
            InventorySyncPacket p = new InventorySyncPacket();
            p.windowId = windowId;
            p.full = full;
            p.slots = new int[entries.size()];
            p.stacks = new ItemStack[entries.size()];
            int i = 0;
            for (java.util.Map.Entry<Integer, ItemStack> e : entries.entrySet()) {
                p.slots[i] = e.getKey();
                p.stacks[i] = e.getValue();
                i++;
            }
            p.hotbarSelection = hotbarSel;
            send(p);
        }

        /** Every entry a FULL sync of a window carries: the window's
         *  non-null slots (container first, then player storage shifted
         *  past it), the hands at their reserved ids, and the cursor.
         *  Sparse by design — a full sync replaces the client's whole
         *  window model. */
        private java.util.Map<Integer, ItemStack> fullWindowEntries(int windowId) {
            java.util.Map<Integer, ItemStack> out = new java.util.LinkedHashMap<>();
            PlayerEntity pe = playerEntity;
            if (pe == null) return out;
            int base = 0;
            if (windowId != 0) {
                ContainerBlockEntity be = openContainer;
                if (be == null || windowId != openWindowId) return out;
                Inventory inv = be.inventory();
                for (int i = 0; i < inv.size(); i++) {
                    if (inv.get(i) != null) out.put(i, inv.get(i));
                }
                base = inv.size();
            }
            Inventory playerInv = pe.inventory();
            for (int i = 0; i < playerInv.size(); i++) {
                if (playerInv.get(i) != null) out.put(base + i, playerInv.get(i));
            }
            if (pe.mainHand() != null) out.put(Protocol.SLOT_MAIN_HAND, pe.mainHand());
            if (pe.offHand() != null) out.put(Protocol.SLOT_OFF_HAND, pe.offHand());
            if (cursorStack != null) out.put(Protocol.SLOT_CURSOR, cursorStack);
            return out;
        }

        /** Full-window resync (join, window open, corrective, dirty flush). */
        void sendFullSync(int windowId) {
            sendInventorySync(windowId, true, fullWindowEntries(windowId));
        }

        // ---- station crafting ----
        /** Recipe being crafted on this connection (null = idle). */
        private Recipe craftRecipe;
        /** Sim ticks left until the craft completes. */
        private int craftTicksLeft;

        /** The whole recipe book, pushed on join (before any CRAFT_REQUEST). */
        private void sendRecipeSync() {
            RecipeSyncPacket p = new RecipeSyncPacket();
            p.recipes.addAll(RecipeRegistry.all());
            send(p);
        }

        private void sendCraftResult(String recipeId, boolean ok, String message) {
            CraftResultPacket p = new CraftResultPacket();
            p.recipeId = recipeId;
            p.ok = ok;
            p.message = message == null ? "" : message;
            send(p);
        }

        /** A CRAFT_REQUEST: validate against the live inventory, consume the
         *  inputs, and let tickCrafting() deliver the output after the
         *  recipe's time. Every rejection answers with a reason. */
        private void handleCraftRequest(String recipeId) {
            PlayerEntity pe = playerEntity;
            if (pe == null || !joined) return;
            Recipe r = RecipeRegistry.byId(recipeId);
            if (r == null) {
                sendCraftResult(recipeId, false, "unknown recipe");
                return;
            }
            if (craftRecipe != null) {
                sendCraftResult(recipeId, false, "busy");
                return;
            }
            Inventory inv = pe.inventory();
            for (Recipe.Ingredient in : r.inputs) {
                if (countItem(inv, in.item) < in.count) {
                    sendCraftResult(recipeId, false, "missing " + Recipe.pretty(in.item));
                    return;
                }
            }
            for (Recipe.Ingredient in : r.inputs) {
                consumeItem(inv, in.item, in.count);
            }
            craftRecipe = r;
            craftTicksLeft = Math.max(1, Math.round(r.seconds * 20f));
            sendCraftResult(recipeId, true, "");
        }

        /** Total count of a material across every slot of an inventory. */
        private int countItem(Inventory inv, String material) {
            int n = 0;
            for (int i = 0; i < inv.size(); i++) {
                ItemStack s = inv.get(i);
                if (s != null && s.material().itemName().equals(material)) n += s.count();
            }
            return n;
        }

        /** Remove `count` of a material, draining the LAST slots first so the
         *  hotbar (slots 40..49) is spent last. */
        private void consumeItem(Inventory inv, String material, int count) {
            int left = count;
            for (int i = inv.size() - 1; i >= 0 && left > 0; i--) {
                ItemStack s = inv.get(i);
                if (s == null || !s.material().itemName().equals(material)) continue;
                int take = Math.min(left, s.count());
                left -= take;
                if (s.count() - take <= 0) inv.set(i, null);
                else {
                    s.setCount(s.count() - take);
                    inv.set(i, s);
                }
            }
        }

        /** v12: pushes the custom (non-block) material definitions so the
         *  client can resolve the material ids in stacks that follow. */
        private void sendItemRegistry() {
            java.util.List<Material> customs = new java.util.ArrayList<>();
            for (Material m : Material.all()) {
                if (m.block() == null) customs.add(m);
            }
            ItemRegistryPacket p = new ItemRegistryPacket();
            for (Material m : customs) {
                p.defs.add(new Material.SyncedDef(m.itemName(), m.id(),
                        m.modelPath(), m.texturePath(), m.maxStack(),
                        m.tags(), m.behavior(), m.behaviorTarget(), m.animated()));
            }
            send(p);
        }

        /** v16: pushes the plugin block definitions. Sent after the asset
         *  push so the client can load each block's model JSON from its
         *  asset cache as it registers. */
        private void sendBlockRegistry() {
            java.util.List<net.openvoxel.engine.world.block.BlockRegistry.SyncedDef> defs =
                    net.openvoxel.server.api.block.BlockDef.registered();
            if (defs.isEmpty()) return;
            net.openvoxel.engine.net.packet.BlockRegistryPacket p =
                    new net.openvoxel.engine.net.packet.BlockRegistryPacket();
            p.defs.addAll(defs);
            send(p);
        }

        /** Left click: pick up the whole stack / place the whole cursor /
         *  merge into a stackable slot / swap different stacks (only when
         *  the cursor stack may sit in the slot). */
        private void clickLeft(SlotRef ref) {
            ItemStack slot = getSlot(ref);
            if (cursorStack == null) {
                if (slot == null) return; // empty click on an empty slot
                cursorStack = slot; // pick up the whole stack
                putSlot(ref, null);
            } else if (slot == null) {
                if (setSlot(ref, cursorStack)) cursorStack = null; // filter decides
            } else if (cursorStack.isStackableWith(slot)) {
                int move = Math.min(cursorStack.count(), slot.maxStack() - slot.count());
                if (move > 0) {
                    slot.setCount(slot.count() + move);
                    putSlot(ref, slot);
                    decCursor(move);
                }
            } else {
                // Different stacks: swap — set() rejects it when the cursor
                // stack doesn't pass the slot's filter.
                ItemStack old = slot;
                if (setSlot(ref, cursorStack)) cursorStack = old;
            }
        }

        /** Right click: pick up half (cursor ceil, slot floor) / place a
         *  single item / move one into a stackable slot. Both occupied and
         *  different stacks: nothing (MC-style). */
        private void clickRight(SlotRef ref) {
            ItemStack slot = getSlot(ref);
            if (cursorStack == null) {
                if (slot == null) return;
                int take = (slot.count() + 1) / 2;
                ItemStack half = slot.copy();
                half.setCount(take);
                cursorStack = half;
                int remain = slot.count() - take;
                if (remain > 0) { slot.setCount(remain); putSlot(ref, slot); }
                else putSlot(ref, null);
            } else if (slot == null) {
                // Place ONE from the cursor — the slot's filter decides.
                ItemStack one = cursorStack.copy();
                one.setCount(1);
                if (setSlot(ref, one)) decCursor(1);
            } else if (cursorStack.isStackableWith(slot) && slot.count() < slot.maxStack()) {
                slot.setCount(slot.count() + 1);
                putSlot(ref, slot);
                decCursor(1);
            }
        }

        /** Shift: move the whole stack to the OTHER inventory (container →
         *  player storage, player storage → container). add() merges
         *  anywhere in the destination and enforces its filter, so the
         *  whole destination region rides the delta. The leftover (add's
         *  return) stays in the clicked slot. */
        private void clickShift(int windowId, SlotRef ref,
                                java.util.Map<Integer, ItemStack> touched) {
            if (windowId == 0 || ref.handId != 0) return; // window 0 / hands: no shift moves
            ItemStack stack = getSlot(ref);
            ContainerBlockEntity be = openContainer;
            PlayerEntity pe = playerEntity;
            if (stack == null || be == null || pe == null) return;
            Inventory containerInv = be.inventory();
            boolean fromContainer = ref.inv == containerInv;
            Inventory dest = fromContainer ? pe.inventory() : containerInv;
            int left = dest.add(stack);
            if (left == stack.count()) return; // full or filtered out: nothing moved
            if (left > 0) {
                stack.setCount(left);
                putSlot(ref, stack);
            } else {
                putSlot(ref, null);
            }
            int base = fromContainer ? containerInv.size() : 0;
            for (int i = 0; i < dest.size(); i++) touched.put(base + i, dest.get(i));
        }

        /** Drop (phase 5): the whole stack (CLICK_DROP) or a 1-count copy
         *  (CLICK_DROP_ONE) is thrown from the player's hands along their
         *  view. A plugin veto (EntitySpawnEvent) leaves the slot
         *  untouched; handleSlotClick's delta heals the client either way. */
        private void clickDrop(int action, SlotRef ref) {
            ItemStack slot = getSlot(ref);
            if (slot == null) return;
            ItemStack thrown = action == Protocol.CLICK_DROP ? slot : slot.copy();
            if (action == Protocol.CLICK_DROP_ONE) thrown.setCount(1);
            if (plugins != null && pluginPlayer != null) {
                ItemDropEvent de = new ItemDropEvent(pluginPlayer, thrown);
                plugins.post(de);
                if (de.isCancelled()) return; // slot untouched; delta heals the client
            }
            if (dropFromPlayer(this, thrown) == null) return; // vetoed: slot stays
            if (action == Protocol.CLICK_DROP) {
                putSlot(ref, null); // the drop entity owns the stack now
            } else {
                slot.setCount(slot.count() - 1);
                putSlot(ref, slot.count() > 0 ? slot : null);
            }
        }

        /** Outside click (SLOT_OUTSIDE): throw the cursor stack into the
         *  world along the player's view. CLICK_DROP = the whole stack,
         *  CLICK_DROP_ONE = a single item (client maps left/right button).
         *  A plugin veto (ItemDropEvent/EntitySpawnEvent) leaves the
         *  cursor untouched; the delta heals the client either way. */
        private void clickDropCursor(int action) {
            if (cursorStack == null) return;
            if (action != Protocol.CLICK_DROP && action != Protocol.CLICK_DROP_ONE) return;
            ItemStack thrown = action == Protocol.CLICK_DROP ? cursorStack : cursorStack.copy();
            if (action == Protocol.CLICK_DROP_ONE) thrown.setCount(1);
            if (plugins != null && pluginPlayer != null) {
                ItemDropEvent de = new ItemDropEvent(pluginPlayer, thrown);
                plugins.post(de);
                if (de.isCancelled()) return; // cursor untouched; delta heals
            }
            if (dropFromPlayer(this, thrown) == null) return; // vetoed: cursor stays
            if (action == Protocol.CLICK_DROP) {
                cursorStack = null; // the drop entity owns the stack now
            } else {
                cursorStack.setCount(cursorStack.count() - 1);
                if (cursorStack.count() <= 0) cursorStack = null;
            }
        }

        /** SLOT_CLICK dispatch: the client renders nothing the server
         *  didn't confirm — validate, resolve, apply MC-style cursor
         *  semantics, then answer with a delta of everything the click
         *  touched (which also heals rejected and no-op clicks). */
        /** Middle-click pick block. Creative grants a single item in the main
         *  hand; survival never grants anything: it points the hotbar selector
         *  at the item if it is already in the hotbar, otherwise swaps it into
         *  the selected hotbar slot, otherwise does nothing. */
        private void handlePickBlock(int typeId) {
            PlayerEntity pe = playerEntity;
            if (!joined || pe == null || pe.dead) return;
            Block bt = BlockRegistry.byId(typeId);
            if (bt == BlockRegistry.AIR) return;
            Block picked = bt.pickResult() != bt ? bt.pickResult() : bt;
            Material mat = Material.byName(
                    "block:" + picked.getName());
            if (mat == null) return;
            ItemStack wanted = ItemFactory.create(mat).count(1).build();
            if (pe.gameMode == net.openvoxel.engine.net.Protocol.MODE_CREATIVE) {
                pe.setMainHand(wanted);
                return;
            }
            Inventory inv = pe.inventory();
            int hotStart = PlayerEntity.MAIN_HAND_SLOT;
            int hotEnd = Math.min(hotStart + 10, inv.size());
            int selSlot = hotStart + pe.hotbarSelection();
            if (selSlot >= inv.size()) return;
            // 1) already in the hotbar -> just move the selector to it.
            for (int i = hotStart; i < hotEnd; i++) {
                ItemStack s = inv.get(i);
                if (s != null && s.material() == mat) {
                    if (pe.hotbarSelection() != i - hotStart) {
                        pe.setHotbarSelection(i - hotStart);
                        inventoryDirty = true; // the sync carries the selection
                    }
                    return;
                }
            }
            // 2) in the main inventory -> swap it into the selected hotbar slot.
            for (int i = 0; i < hotStart && i < inv.size(); i++) {
                ItemStack s = inv.get(i);
                if (s != null && s.material() == mat) {
                    ItemStack displaced = inv.get(selSlot);
                    inv.set(i, displaced);
                    inv.set(selSlot, s);
                    return;
                }
            }
            // 3) not carried -> nothing to pick.
        }

        private void handleSlotClick(int windowId, int slotId, int action) {
            PlayerEntity pe = playerEntity;
            if (!joined || pe == null || pe.dead) return;
            if (windowId != 0 && windowId != openWindowId) return; // stale/forged window id
            ContainerBlockEntity be = null;
            if (windowId != 0) {
                be = openContainer;
                if (be == null || world.getBlockEntity(be.x, be.y, be.z) != be) {
                    // The container block is gone (broken while open).
                    closeContainerWindow(true);
                    return;
                }
            }
            if (plugins != null && pluginPlayer != null) {
                InventoryClickEvent ice = new InventoryClickEvent(pluginPlayer, windowId, slotId, action);
                plugins.post(ice);
                if (ice.isCancelled()) {
                    sendFullSync(windowId); // heal the client's optimistic view
                    return;
                }
            }
            // Shared-container clicks serialize on the container's
            // inventory: two players working one chest must never
            // interleave a read-modify-write — that's how items get
            // duplicated or lost.
            if (be != null) {
                synchronized (be.inventory()) { applySlotClick(windowId, slotId, action); }
            } else {
                applySlotClick(windowId, slotId, action);
            }
        }

        /** The click itself (container lock already held when one is
         *  involved). Resolve, mutate, delta-sync. */
        private void applySlotClick(int windowId, int slotId, int action) {
            PlayerEntity pe = playerEntity;
            // Hand identity is compared across the click: a changed hand
            // stack relays to the other clients, which render the held
            // item (count-only mutations reuse the instance and change
            // nothing visually).
            ItemStack mainBefore = pe.mainHand(), offBefore = pe.offHand();
            java.util.Map<Integer, ItemStack> touched = new java.util.LinkedHashMap<>();
            if (slotId == Protocol.SLOT_OUTSIDE) {
                // Clicked beyond the window with a stack on the cursor:
                // throw it into the world. No slot resolves — only the
                // cursor changes, which rides the delta below.
                clickDropCursor(action);
                if (pe.mainHand() != mainBefore || pe.offHand() != offBefore)
                    broadcastHands(this);
                touched.put(Protocol.SLOT_CURSOR, cursorStack);
                sendInventorySync(windowId, false, touched);
                return;
            }
            SlotRef ref = resolveSlot(windowId, slotId);
            if (ref == null) {
                // Out-of-range slot: ignore the click, heal the client's view.
                sendFullSync(windowId);
                return;
            }
            switch (action) {
                case Protocol.CLICK_LEFT: clickLeft(ref); break;
                case Protocol.CLICK_RIGHT: clickRight(ref); break;
                case Protocol.CLICK_SHIFT: clickShift(windowId, ref, touched); break;
                case Protocol.CLICK_DROP:
                case Protocol.CLICK_DROP_ONE:
                    clickDrop(action, ref);
                    break;
                case Protocol.CLICK_HOTBAR:
                    clickHotbarSelect(windowId, ref, touched);
                    break;
                default: break; // unknown action: same corrective delta
            }
            if (pe.mainHand() != mainBefore || pe.offHand() != offBefore)
                broadcastHands(this);
            // The clicked slot and the cursor ALWAYS ride the delta — the
            // client can't predict either one.
            touched.put(slotId, getSlot(ref));
            touched.put(Protocol.SLOT_CURSOR, cursorStack);
            sendInventorySync(windowId, false, touched);
        }

        /** Hotbar wheel selection: pure pointer -- the player's selection
         *  moves to the clicked hotbar row slot (40-49, window 0) and the
         *  main hand reads through it. No stack moves; the new selection
         *  rides the sync that always follows. */
        private void clickHotbarSelect(int windowId, SlotRef ref,
                                       java.util.Map<Integer, ItemStack> touched) {
            PlayerEntity pe = playerEntity;
            if (windowId != 0 || ref.inv == null || pe == null) return;
            int slotId = ref.local;
            if (slotId < 40 || slotId >= 50 || slotId >= pe.inventory().size()) return;
            pe.setHotbarSelection(slotId - 40);
        }

        /** Client asked to open the container block at (x, y, z). Validates
         *  reach and that the block entity really is a container, then
         *  opens the window: CONTAINER_OPEN + a full sync of its layout. */
        private void openContainerWindow(int x, int y, int z) {
            openContainerWindow(x, y, z, true);
        }

        /** Plugin-initiated open: trusted, so no reach check. */
        boolean openContainerFromPlugin(int x, int y, int z) {
            return openContainerWindow(x, y, z, false);
        }

        private boolean openContainerWindow(int x, int y, int z, boolean checkReach) {
            PlayerEntity pe = playerEntity;
            if (!joined || pe == null || pe.dead) return false;
            // Reach: Chebyshev distance to the block center (8 blocks,
            // generous for lag) — mirrors the SET_BLOCK reach check.
            if (checkReach && hasPos) {
                double dx = Math.abs(px - (x + 0.5));
                double dy = Math.abs(py - (y + 0.5));
                double dz = Math.abs(pz - (z + 0.5));
                if (Math.max(dx, Math.max(dy, dz)) > 8.0) return false;
            }
            BlockEntity be = world.getBlockEntity(x, y, z);
            if (!(be instanceof ContainerBlockEntity)) return false;
            if (plugins != null && pluginPlayer != null) {
                ContainerBlockEntity cbe = (ContainerBlockEntity) be;
                ContainerOpenEvent coe = new ContainerOpenEvent(pluginPlayer, x, y, z,
                        cbe.customName() != null ? cbe.customName() : "Container",
                        cbe.inventory().size());
                plugins.post(coe);
                if (coe.isCancelled()) return false;
            }
            if (openWindowId != 0) closeContainerWindow(false); // replace the open window
            openContainer = (ContainerBlockEntity) be;
            openWindowId = nextWindowId;
            nextWindowId = nextWindowId >= 0xffff ? 1 : nextWindowId + 1;
            watchContainer(openContainer, this);
            Inventory inv = openContainer.inventory();
            String title = openContainer.customName() != null
                    ? openContainer.customName() : "Container";
            ContainerOpenPacket cop = new ContainerOpenPacket();
            cop.windowId = openWindowId;
            cop.title = title;
            cop.size = inv.size();
            send(cop);
            sendFullSync(openWindowId);
            return true;
        }

        /** Tears down the open window (client ESC, window replace,
         *  disconnect): unregisters the resync hook, returns the cursor
         *  stack to the player inventory, and resyncs window 0, whose
         *  contents the cursor return may have changed. echo=true also
         *  tells the client to close its side (server-initiated); the
         *  client-initiated path passes false so a close isn't answered
         *  with a close. */
        void closeContainerWindow(boolean echo) {
            int wid = openWindowId;
            ContainerBlockEntity be = openContainer;
            openWindowId = 0;
            openContainer = null;
            containerDirty = false;
            if (be != null) unwatchContainer(be, this);
            returnCursor();
            if (wid != 0 && plugins != null && pluginPlayer != null)
                plugins.post(new ContainerCloseEvent(pluginPlayer, wid));
            if (echo && wid != 0) {
                ContainerClosePacket ccp = new ContainerClosePacket();
                ccp.windowId = wid;
                send(ccp);
            }
            sendFullSync(0);
        }

        /** Puts the cursor stack back into the player inventory; whatever
         *  doesn't fit is tossed onto the ground (phase 5). */
        private void returnCursor() {
            PlayerEntity pe = playerEntity;
            if (cursorStack == null || pe == null) return;
            int left = pe.inventory().add(cursorStack);
            if (left > 0) {
                cursorStack.setCount(left);
                dropFromPlayer(this, cursorStack);
            }
            cursorStack = null;
        }

        ClientConn(Socket s) throws IOException {
            this.socket = s;
            this.in = new DataInputStream(s.getInputStream());
            this.out = new DataOutputStream(s.getOutputStream());
            Thread w = new Thread(this::writerLoop, "writer-" + s.getRemoteSocketAddress());
            w.setDaemon(true);
            w.start();
        }

        /** Player identity for plugins; null until the player has joined. */
        Player pluginPlayer() { return pluginPlayer; }

        private void writerLoop() {
            try {
                while (true) {
                    byte[] frame = outbox.take();
                    if (frame == CLOSE) break;
                    Protocol.writeFrame(out, frame);
                }
            } catch (IOException | InterruptedException ignored) {
            } finally {
                forceClose(); // unblock the read loop; its finally removes us
            }
        }

        /** Queue a frame. A briefly slow client gets up to 5 s of backpressure;
         *  a permanently stuck one is dropped instead of stalling the server. */
        void send(byte[] frame) {
            // v15: pre-login connections receive NOTHING but the handshake.
            // This is the structural gate — every server frame (join data,
            // broadcasts, block updates, weather) funnels through here, so
            // a mid-login client can never have a stray frame queued ahead
            // of its HELLO_ACK, no matter which thread fires.
            if (!loggedIn) {
                if (DEBUG) System.out.println("[server] dropped pre-login frame to " + username);
                return;
            }
            try {
                if (!outbox.offer(frame, 5, java.util.concurrent.TimeUnit.SECONDS)) {
                    System.out.println("[server] " + username + " too slow, dropping");
                    forceClose();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                forceClose();
            }
        }

        void send(Packet p) { send(enc(p)); }

        /** Handshake frames ONLY (HELLO_ACK, PONG, pre-login KICK): the
         *  one send path allowed before login completes. */
        void sendHandshake(byte[] frame) {
            try {
                if (!outbox.offer(frame, 5, java.util.concurrent.TimeUnit.SECONDS)) {
                    forceClose();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                forceClose();
            }
        }

        void sendHandshake(Packet p) { sendHandshake(enc(p)); }

        /** Graceful close: queued behind pending frames so e.g. KICK is delivered. */
        void close() {
            outbox.offer(CLOSE);
        }

        /** Immediate close: unblocks any stuck writer/reader right now. */
        void forceClose() {
            try { socket.close(); } catch (IOException ignored) {}
        }

        /** Encodes + deflates one chunk into a CHUNK frame. Runs on pool
         *  threads; the deflater and the compression scratch buffer are
         *  per-connection and reused (the old code allocated a fresh
         *  Deflater with native state and a ~1MB buffer per chunk). The
         *  exact-size copy stays: the packet holds a whole array. */
        byte[] buildChunkFrame(int cx, int cz, Chunk chunk) {
            byte[] raw = ChunkCodec.encode(chunk);
            byte[] comp;
            int compLen;
            synchronized (chunkDeflater) {
                if (chunkCompBuf == null || chunkCompBuf.length < raw.length + 64) {
                    chunkCompBuf = new byte[raw.length + 64]; // grows once, then reused
                }
                chunkDeflater.reset();
                chunkDeflater.setInput(raw);
                chunkDeflater.finish();
                compLen = chunkDeflater.deflate(chunkCompBuf);
                comp = java.util.Arrays.copyOf(chunkCompBuf, compLen);
            }
            ChunkPacket p = new ChunkPacket();
            p.chunkX = cx; p.chunkZ = cz;
            p.rawLength = raw.length;
            p.compressed = comp;
            return enc(p);
        }

        /** BLOCK_UPDATE send that preserves chunk-vs-update ordering: if
         *  this chunk's full CHUNK frame is still in flight, the update is
         *  held until the frame is queued, so the (older) chunk data can
         *  never overwrite a newer edit on the client. */
        void sendBlockUpdate(long chunkKey, byte[] frame) {
            synchronized (streamLock) {
                if (pendingChunks.contains(chunkKey)) {
                    heldUpdates.computeIfAbsent(chunkKey, k -> new java.util.ArrayList<>()).add(frame);
                    return;
                }
            }
            send(frame);
        }

        /** Forget chunks outside the current view so sentChunks doesn't grow forever. */
        private void pruneSentChunks(int ccx, int ccz) {
            final int limit = viewDistance + 1; // matches client unload distance
            sentChunks.removeIf(k -> Math.abs((int) (k >> 32) - ccx) > limit
                    || Math.abs((int) (long) k - ccz) > limit);
        }

        @Override
        public void run() {
            try {
                // First frame: PING = server-list probe (answer + close), else HELLO.
                byte[] first = Protocol.readFrame(in);
                if (first == null) return;
                if ((first[0] & 0xff) == Protocol.PING) {
                    int online = 0;
                    for (ClientConn c : clients) if (c.pluginPlayer() != null) online++;
                    sendHandshake(PongPacket.probe(online, MAX_PLAYERS));
                    close();
                    return;
                }
                if ((first[0] & 0xff) != Protocol.HELLO) return;
                HelloPacket hello = (HelloPacket) Packets.decode(first);
                String clientVersion = hello.version;
                username = hello.username;
                uuid = hello.uuid;
                String token = hello.token;
                String clientServerId = hello.serverId;

                String myVersion = net.openvoxel.engine.EngineVersion.get();
                if (!myVersion.equals(clientVersion)) {
                    // Player-facing: say WHO is out of date and WHAT version
                    // the server expects, in launcher terms. An old-format
                    // client (pre game-version HELLO) parses as an empty or
                    // garbage version -> core 0.0.0 -> "update your game",
                    // which is the correct advice for it.
                    int cmp = net.openvoxel.engine.EngineVersion.compareCore(myVersion, clientVersion);
                    String msg;
                    if (cmp > 0) {
                        msg = "This server runs a newer game version (" + myVersion
                                + "). Update your game in the launcher and reconnect.";
                    } else if (cmp < 0) {
                        msg = "This server runs an older game version (" + myVersion
                                + "). Select version " + myVersion
                                + " in the launcher to join.";
                    } else {
                        msg = "This server runs " + myVersion
                                + " but your client is a different build ("
                                + clientVersion + "). Select version "
                                + myVersion + " in the launcher to join.";
                    }
                    kick(msg);
                    return;
                }
                // PrePlayerLoginEvent: the earliest plugin gate — BEFORE the
                // session token is verified, before a Player exists, before
                // any world state is touched. Handlers get identity strings
                // only (username/uuid/ip); the player is not placed or
                // processed yet, so no Player object can exist here. This
                // is the ban-plugin hook: cancel to reject cheap and early.
                if (plugins != null) {
                    PrePlayerLoginEvent pre = new PrePlayerLoginEvent(
                            username, uuid, socket.getInetAddress().getHostAddress());
                    plugins.post(pre);
                    if (pre.isCancelled()) { kick(pre.getKickReason()); return; }
                }
                // --server-id configured: enforce exact match (catches operator
                // misconfig). Unset: trust the id the client derived from its
                // server list — the hasJoined check binds it to the join intent.
                if (onlineMode && serverId != null && !serverId.isEmpty()
                        && !serverId.equals(clientServerId)) { kick("server-id mismatch"); return; }
                String effectiveId = (serverId != null && !serverId.isEmpty()) ? serverId : clientServerId;
                String ip = socket.getInetAddress().getHostAddress();
                if (onlineMode) {
                    // Gate 1: the session token itself must be valid and owned
                    // by the claimed username. Auth server unreachable = no join.
                    if (!verifyToken(username, token, ip)) { kick("invalid session token"); return; }
                    // Gate 2: the player must have registered a join intent for
                    // THIS server (one-shot, IP-bound) — binds the session here.
                    if (!verifySession(username, ip, effectiveId)) { kick("session verification failed"); return; }
                }

                // No duplicate identities online at once.
                for (ClientConn c : clients) {
                    if (c != this && c.pluginPlayer() != null
                            && c.username.equalsIgnoreCase(username)) {
                        kick("already playing from another connection");
                        return;
                    }
                }

                // Plugin join gate (dedicated servers only).
        pluginPlayer = new PlayerImpl(username, uuid, ip);
                // Direct messages wait for the join to complete (handshake
                // stays clean); the sink re-checks at send time.
                pluginPlayer.messageSink = msg -> {
                    if (joined) send(ChatPacket.fromServer("", msg));
                };
                // Game-mode push (setGameMode / /gamemode): rides the same
                // join-completeness re-check as chat.
                pluginPlayer.gameModeSink = (pl, mode) -> {
                    if (!joined) return;
                    GameModePacket gm = new GameModePacket();
                    gm.mode = mode;
                    send(gm);
                };
                // Health API: authoritative set + heal (heal fires
                // EntityRegainHealthEvent CUSTOM, setHealth(0) kills through
                // the damage path).
                pluginPlayer.healthSink = (pl, h) -> setHealthFromApi(pl, h);
                pluginPlayer.healSink = (pl, amt) -> healFromApi(pl, amt);
                // Pose bits (sneak/sprint) for Player.isSneaking/isSprinting.
                pluginPlayer.poseSink = pl -> poseFlags;
                // Plugin give(): fills the inventory, tosses the overflow at
                // the player's feet like any world drop (also see /give).
                pluginPlayer.giveSink = (pl, stack) -> {
                    PlayerEntity pe = playerEntity;
                    if (!joined || pe == null) return stack.count();
                    int left = pe.inventory().add(stack);
                    if (left > 0) {
                        ItemStack overflow = stack.copy();
                        overflow.setCount(left);
                        spawnDrop(overflow, px, py + 1.5, pz, 0, 1.5, 0);
                    }
                    return left;
                };
                // Teleports wait for the join like chat does; flag 0 = keep
                // the client's respawn point where it was.
                pluginPlayer.teleportSink = loc -> {
                    if (!joined) return;
                    // Snap the cached position so in-flight PLAYER_POS packets
                    // from before the teleport don't resurrect the old spot in
                    // what we relay, and others see the jump NOW (no slide).
                    px = loc.getX(); py = loc.getY(); pz = loc.getZ();
                    yaw = loc.getYaw(); pitch = loc.getPitch();
                    hasPos = true;
                     send(snap(px, py, pz, 0));
                     broadcastState();
                 };
                // Plugin veto/redirect for plugin-initiated teleports.
                pluginPlayer.teleportGate = loc -> {
                    PluginManager pm = plugins;
                    if (pm == null) return loc;
                    PlayerTeleportEvent e = new PlayerTeleportEvent(
                            pluginPlayer, pluginPlayer.getLocation(), loc);
                    pm.post(e);
                    return e.isCancelled() ? null : e.getTo();
                };
                // Riding/sitting: Player.startRiding/stopRiding/setSitting
                // route here.
                pluginPlayer.rideSink = (pl, vehicle) ->
                        mount(pl.getEntity(), vehicle);
                pluginPlayer.dismountSink = pl -> {
                    if (pl.getEntity() != null) dismount(pl.getEntity());
                };
                pluginPlayer.sitSink = (pl, sit) -> {
                    if (pl.getEntity() != null) setSitting(pl.getEntity(), sit);
                };
                // Server-driven UI (v9): open replaces, close is silent
                // (no "close" event fires back for server closes). Events
                // route only to the UI's holder plugin.
                pluginPlayer.uiSink = (pl, ui) -> {
                    if (!joined) return;
                    Ui replaced = openUi;
                    openUiId++;
                    openUi = ui;
                    // Assets first: the client needs them cached before
                    // the UI_OPEN arrives and the screen renders.
                    for (Map.Entry<String, byte[]> asset : ui.getAssets().entrySet()) {
                        UiAssetPacket uap = new UiAssetPacket();
                        uap.assetId = asset.getKey();
                        uap.png = asset.getValue();
                        send(uap);
                    }
                    UiOpenPacket uop = new UiOpenPacket();
                    uop.uiId = openUiId;
                    ui.fill(uop);
                    send(uop);
                    // A different plugin's UI was open: tell its holder it
                    // lost the screen (same-plugin reopens are the holder's
                    // own flow, no notification needed).
                    if (replaced != null && replaced.getHolder() != ui.getHolder()
                            && plugins != null) {
                        plugins.postToPlugin(replaced.getHolder(),
                                new PlayerUiEvent(pl, replaced, openUiId - 1,
                                        "", "close", "replaced"));
                    }
                };
                pluginPlayer.uiCloseSink = pl -> {
                    if (!joined || openUiId == 0) return;
                    UiClosePacket ucp = new UiClosePacket();
                    ucp.uiId = openUiId;
                    send(ucp);
                    openUiId = 0;
                    openUi = null;
                };
                pluginPlayer.uiUpdateSink = (pl, upd) -> {
                    if (!joined || openUiId == 0) return;
                    UiUpdatePacket uup = new UiUpdatePacket();
                    uup.uiId = openUiId;
                    uup.elementId = upd.elementId;
                    uup.text = upd.text;
                    uup.value = upd.value;
                    send(uup);
                };
                // Returning player: resume from their saved entity (position,
                // health). Died before quitting / brand new: fresh spawn.
                PlayerEntity pe = world.findPlayer(uuid, username);
                boolean returning = pe != null && !pe.dead && pe.health > 0f;
                if (pe == null) {
                    pe = new PlayerEntity();
                    world.addEntity(pe);
                }
                pe.uuid = uuid; pe.username = username;
                double jx = SPAWN_X, jz = SPAWN_Z;
                double jy = findSpawnY();
                if (returning) {
                    // Saved positions are untrusted: a past bug (or hacked
                    // client) can persist coordinates that freeze the client
                    // on restore. Out-of-range falls back to spawn.
                    jx = clampPosition(pe.position.x, SPAWN_X);
                    jz = clampPosition(pe.position.z, SPAWN_Z);
                    jy = Double.isFinite(pe.position.y)
                            && pe.position.y >= PLAYER_Y_MIN && pe.position.y <= PLAYER_Y_MAX
                            ? pe.position.y : findSpawnY();
                } else {
                    pe.health = pe.maxHealth; pe.dead = false;
                }
                // The server default wins on EVERY join. Game mode is
                // server-owned state: there is no per-player authority
                // source yet (no op system), and a returning player's
                // entity may predate the field entirely (loaded as the
                // creative initializer) — which would silently exempt
                // every existing player from a survival server.
                pe.gameMode = defaultGameMode;
                 pe.position.set(jx, jy, jz);
                 pe.setSitting(false); // entities are reused across joins
                 playerEntity = pe;
                 pluginPlayer.attachEntity(pe);
                // PlayerLoginEvent: auth passed, the entity is placed and
                // attached — the Player object is live (position, game mode,
                // inventory) but the world has not streamed. Cancel to
                // reject before the join sequence; the KICK is delivered as
                // the handshake response, which the client handles cleanly.
                // (PrePlayerLoginEvent above is the pre-state ban hook.)
                if (plugins != null) {
                    PlayerLoginEvent login = new PlayerLoginEvent(pluginPlayer);
                    plugins.post(login);
                    if (login.isCancelled()) { kick(login.getKickReason()); return; }
                }
                // Server view-distance cap: the client clamps its
                // render-distance setting to this (can't see further
                // than the server streams). EOF-tolerant on read.
                HelloAckPacket ack = new HelloAckPacket();
                ack.accepted = true;
                ack.message = "welcome";
                ack.spawnX = jx; ack.spawnY = jy; ack.spawnZ = jz;
                ack.seed = world.getSeed();
                ack.health = pe.health;
                ack.viewDistanceCap = VIEW_DISTANCE;
                sendHandshake(ack);
                // Login completes only when the client confirms the ack
                // (v15). Until HELLO_CONFIRM arrives NOTHING else is sent to
                // this connection and every broadcast skips it (see
                // broadcastToJoined) — a sim-thread frame (entity spawn/
                // remove, block update, weather) landing in the outbox
                // ahead of HELLO_ACK used to be read by the client as the
                // handshake response ("unexpected handshake response 15")
                // and break the join. The pre-auth 15 s read timeout still
                // covers this read: a client that never confirms is dropped.
                byte[] confirm = Protocol.readFrame(in);
                if (confirm == null || (confirm[0] & 0xff) != Protocol.HELLO_CONFIRM) {
                    return; // dropped, silent, or garbage: not logged in
                }
                loggedIn = true; // login phase: the join sequence may flow
                socket.setSoTimeout(0); // logged in: no read timeout from here on
                // Authoritative game mode: the client gates its creative
                // palette on this, and CREATIVE_SET_HELD below enforces it.
                GameModePacket gm = new GameModePacket();
                gm.mode = pe.gameMode;
                send(gm);
                // v12: push the custom item registry after HELLO_ACK (the
                // client handshake expects the ack first) but before any
                // stack-bearing packet (INV sync, hands, drops) so the
                // client can resolve material ids. Block items are never
                // synced - the client derives them from the shared
                // Block enum.
                sendItemRegistry();
                // Station crafting: the recipe book rides right behind the
                // item registry so the client can resolve every recipe's
                // materials before the bench screen ever opens.
                sendRecipeSync();
                // Plugin item assets (textures/models from plugin jars)
                // ride behind the registry so their paths resolve on
                // arrival (v14).
                for (PluginAssets.Entry asset : PluginAssets.entries()) {
                    byte[] bytes = asset.readBytes();
                    if (bytes == null) {
                        System.out.println("[items] plugin asset missing from jar: "
                                + asset.servedPath());
                        continue;
                    }
                    AssetPacket ap = new AssetPacket();
                    ap.path = asset.servedPath();
                    ap.bytes = bytes;
                    send(ap);
                }
                // v16: plugin block definitions ride right behind the asset
                // push (their model JSON is already in the client's cache)
                // and ahead of every chunk packet.
                sendBlockRegistry();
                // Join announcement, atomic: the loop covers players who
                // announced before us, the broadcast covers everyone after —
                // the lock makes "before" well-defined, so no duplicates.
                synchronized (joinLock) {
                    joined = true;
                    // Sky state is position-independent — send immediately so
                    // the joiner's clock and clouds are right from frame one.
                    TimePacket tp = new TimePacket();
                    tp.worldTicks = worldTicks;
                    send(tp);
                    lastClouds = Math.round(cloudCover * 255f);
                    CloudsPacket cp = new CloudsPacket();
                    cp.cover = lastClouds;
                    send(cp);
                    // Drops and falling blocks that already exist (persisted
                    // across a restart, or spawned before this join) are only
                    // broadcast at spawn time — hand them to the joiner here
                    // or they stay invisible until they respawn.
                    for (ItemEntity drop : itemEntities.values()) {
                        send(dropSpawnPacket(drop));
                    }
                    for (FallingBlockEntity fb : fallingEntities.values()) {
                        send(fallingSpawnPacket(fb));
                    }
                    for (Entity e : world.entities()) {
                        if (e instanceof DebugEntity) send(debugSpawnPacket((DebugEntity) e));
                    }
                    for (ClientConn c : clients) {
                        if (c == this || !c.joined) continue;
                        // Trailing entityId (v10): lets the joiner bind
                        // ENTITY_HANDS' numeric ids to remote players.
                        PlayerJoinPacket jp = new PlayerJoinPacket();
                        jp.uuid = c.uuid;
                        jp.username = c.username;
                        jp.entityId = c.playerEntity != null ? c.playerEntity.entityId : 0;
                        send(jp);
                         if (c.hasPos) {
                             send(c.stateFrame());
                         }
                         // Hands ride the join: the joiner renders everyone
                         // else's held items from ENTITY_HANDS (a rejoining
                         // player may have persisted them).
                         byte[] hands = c.handsFrame();
                         if (hands != null) send(hands);
                    }
                    PlayerJoinPacket self = new PlayerJoinPacket();
                    self.uuid = uuid;
                    self.username = username;
                    self.entityId = playerEntity != null ? playerEntity.entityId : 0;
                    broadcastToOthers(self);
                    broadcastHands(this); // our hands, for everyone else
                    broadcastChat(null, username + " joined the game");
                }
                // PlayerJoinEvent: the player is FULLY joined — entity in
                // the world, join sequence complete, joined=true. This is
                // where welcome messages and join-time plugin work belong:
                // direct messages and game-mode pushes deliver from here
                // (their sinks re-check joined at send time). Cancel kicks
                // the freshly joined player.
                if (plugins != null) {
                    PlayerJoinEvent join = new PlayerJoinEvent(pluginPlayer);
                    plugins.post(join);
                    if (join.isCancelled()) { kick(join.getKickReason()); return; }
                }
                // v10: server-authoritative inventory — flag a resync on
                // any engine-side mutation, then hand the client its full
                // window 0 (the entity's stacks persisted across restarts).
                playerEntity.inventory().setDirtyListener(() -> inventoryDirty = true);
                sendFullSync(0);
        streamChunksAround(this,
                Math.floorDiv((int) jx, Chunk.SIZE),
                Math.floorDiv((int) jz, Chunk.SIZE));
        System.out.println("[server] " + username + " joined (" + ip
                + ", queued " + unsent.size() + " chunks)");

                // Read loop.
                while (running) {
                    byte[] frame = Protocol.readFrame(in);
                    if (frame == null) break;
                    Packet pk = Packets.decode(frame);
                    if (pk == null) continue; // unknown packet: ignore (forward-compat)
                    switch (pk.id()) {
                        case Protocol.SET_BLOCK: {
                            SetBlockPacket sb = (SetBlockPacket) pk;
                            int x = sb.x, y = sb.y, z = sb.z; long state = sb.state;
                            if (y < 0 || y >= Chunk.HEIGHT) break;
                            // Reject edits the player couldn't possibly reach.
                            if (hasPos) {
                                double dx = px - (x + 0.5), dy = py - (y + 0.5), dz = pz - (z + 0.5);
                                if (dx * dx + dy * dy + dz * dz > MAX_REACH_SQ) {
                                    if (DEBUG) System.out.println("[server] rejected out-of-reach edit from "
                                            + username + " @ " + x + "," + y + "," + z);
                                    break;
                                }
                            }
                            // v11 server authority: placements must match the
                            // main hand. The client computes orientation, but
                            // WHICH block may appear is the server's call.
                            long prev = world.getBlock(x, y, z).getState();
                            // Placement vs in-place state change: a PLACEMENT
                            // puts a block into an empty (or liquid) cell, so
                            // the main-hand match and item consumption apply.
                            // An edit that only flips state bits on an existing
                            // block — a door toggle — is neither a placement
                            // nor a consumption: the hand check would reject
                            // toggling a door with an empty hand (its lower
                            // half got healed back while the upper half's
                            // structural check passed — the desynced door),
                            // and the consumption check would eat an item per
                            // toggle.
                            boolean isPlacement = BlockState.typeId(prev) == BlockRegistry.AIR.getId()
                                    || BlockRegistry.byId(BlockState.typeId(prev)).isLiquid();
                            if (isPlacement
                                    && BlockState.typeId(state) != BlockRegistry.AIR.getId()
                                    && playerEntity != null) {
                                ItemStack hand = playerEntity.mainHand();
                                int placedType = BlockState.typeId(state);
                                Block heldBlock = hand != null && hand.material() != null
                                        && hand.material().behavior() == Material.Behavior.PLACE_BLOCK
                                        ? hand.material().block() : null;
                                boolean allowed = heldBlock != null
                                        && heldBlock.getId() == placedType;
                                if (!allowed) {
                                    // Rejected: heal the optimistic prediction. Routed
                                    // through sendBlockUpdate so it lands AFTER the chunk
                                    // frame if that chunk is still streaming to this client.
                                    BlockUpdatePacket heal = new BlockUpdatePacket();
                                    heal.x = x; heal.y = y; heal.z = z;
                                    heal.state = world.getBlock(x, y, z).getState();
                                    sendBlockUpdate(
                                            ChunkKey.key(Math.floorDiv(x, Chunk.SIZE),
                                                         Math.floorDiv(z, Chunk.SIZE)),
                                            enc(heal));
                                    break;
                                }
                            }
                            if (plugins != null) {
                                boolean isAir = BlockState.typeId(state)
                                        == BlockRegistry.AIR.getId();
                                // Interact fires first: cancelling it stops the
                                // whole interaction, not just the world edit.
                                PlayerInteractEvent ie = new PlayerInteractEvent(pluginPlayer,
                                        isAir ? PlayerInteractEvent.Action.LEFT_CLICK_BLOCK
                                              : PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                                        x, y, z);
                                plugins.post(ie);
                                if (ie.isCancelled()) break;
                                if (isAir) {
                                    BlockBreakEvent e = new BlockBreakEvent(pluginPlayer, x, y, z, prev);
                                    plugins.post(e);
                                    if (e.isCancelled()) break;
                                } else {
                                    BlockPlaceEvent e = new BlockPlaceEvent(pluginPlayer, x, y, z, prev, state);
                                    plugins.post(e);
                                    if (e.isCancelled()) break;
                                    state = e.getNewState();
                                }
                            }
                            // Survival block drops: a broken block leaves its
                            // item on the ground (creative breaks drop nothing,
                            // matching MC). The item is the block's implicit
                            // place-block material (BLOCK_ITEM_BASE + id).
                            if (playerEntity != null
                                    && playerEntity.gameMode == Protocol.MODE_SURVIVAL
                                    && BlockState.typeId(state) == BlockRegistry.AIR.getId()) {
                                int prevTid = BlockState.typeId(prev);
                                Block prevType = BlockRegistry.byId(prevTid);
                                // No drop for air or liquids.
                                if (prevTid != BlockRegistry.AIR.getId()
                                        && !prevType.isLiquid()) {
                                    Material mat = Material.byId(
                                            Material.BLOCK_ITEM_BASE + prevTid);
                                    if (mat != null) {
                                        spawnDrop(
                                                ItemFactory.create(mat).count(1).build(),
                                                x + 0.5, y + 0.5, z + 0.5,
                                                (Math.random() - 0.5) * 1.5, 1.5,
                                                (Math.random() - 0.5) * 1.5);
                                    }
                                }
                            }
                            // Survival placement consumes one item from the
                            // main hand — without this the player keeps the
                            // stack and every placement duplicates it.
                            // Inventory.set flags the dirty listener, which
                            // tickInventorySync turns into an INVENTORY_SYNC
                            // so the client HUD catches up within a tick.
                            if (isPlacement
                                    && playerEntity != null
                                    && playerEntity.gameMode == net.openvoxel.engine.net.Protocol.MODE_SURVIVAL
                                    && BlockState.typeId(state) != BlockRegistry.AIR.getId()) {
                                ItemStack hand = playerEntity.mainHand();
                                if (hand != null) {
                                    int slot = net.openvoxel.engine.entity.PlayerEntity.MAIN_HAND_SLOT
                                            + playerEntity.hotbarSelection();
                                    if (hand.count() > 1) {
                                        hand.setCount(hand.count() - 1);
                                        playerEntity.inventory().set(slot, hand);
                                    } else {
                                        playerEntity.inventory().set(slot, null);
                                    }
                                }
                            }
                            applyEdit(x, y, z, state);
                            if (DEBUG) System.out.println("[server] " + username + " "
                                    + (state == 0 ? "broke" : "placed " + state)
                                    + " @ " + x + "," + y + "," + z);
                            break;
                        }
                        case Protocol.CREATIVE_SET_HELD: {
                            // Creative palette grant (v11): the palette only
                            // renders; the server owns the hand. INV sync
                            // (dirty listener) confirms it to the client.
                            // THE GATE: creative-only, from the server's own
                            // state — never from anything the client claims.
                            // A survival player sending this raw gets nothing.
                            int typeId = ((CreativeSetHeldPacket) pk).blockTypeId;
                            PlayerEntity cpe = playerEntity;
                            if (!joined || cpe == null || cpe.dead) break;
                            if (cpe.gameMode != net.openvoxel.engine.net.Protocol.MODE_CREATIVE) {
                                if (DEBUG) System.out.println("[server] rejected CREATIVE_SET_HELD from survival player " + username);
                                break;
                            }
                            Block bt = BlockRegistry.byId(typeId);
                            if (bt == BlockRegistry.AIR) break;
                            cpe.setMainHand(ItemFactory.create(
                                    "block:" + bt.getName())
                                    .count(1).build());
                            break;
                        }
                        case Protocol.PICK_BLOCK: {
                            handlePickBlock(((PickBlockPacket) pk).blockTypeId);
                            break;
                        }
                        case Protocol.PLAYER_POS: {
                            // Parse into locals first: a plugin can veto the
                            // whole update (PlayerMoveEvent), so nothing is
                            // committed until the event bus has spoken.
                            // v15 compact layout: f32 positions, integer
                            // centidegree angles, no legacy health field.
                            PlayerPosPacket pp = (PlayerPosPacket) pk;
                            double npx = pp.x, npy = pp.y, npz = pp.z;
                            // Client-reported positions are untrusted: they
                            // get mirrored onto the saved entity and relayed
                            // to everyone else, so garbage here poisons the
                            // save file and every other client. Clamp.
                            npx = clampPosition(npx, hasPos ? px : SPAWN_X);
                            npz = clampPosition(npz, hasPos ? pz : SPAWN_Z);
                            npy = Double.isFinite(npy)
                                    ? Math.max(PLAYER_Y_MIN, Math.min(PLAYER_Y_MAX, npy))
                                    : findSpawnY();
                            double nyaw = pp.yawDegrees();
                            double npitch = pp.pitchDegrees();
                            int npose = pp.poseFlags;
                             // Riding: the vehicle owns the rider's position.
                             // The client's coordinates are ignored (it is
                             // only along for the ride); yaw/pitch still
                             // come from the client (they look around from
                             // the seat). Everyone sees the riding pose.
                             Entity vehicle =
                                     playerEntity != null ? playerEntity.getVehicle() : null;
                             if (vehicle != null) {
                                 px = vehicle.position.x;
                                 py = vehicle.position.y + vehicle.rideOffsetY();
                                 pz = vehicle.position.z;
                                 yaw = (float) nyaw; pitch = (float) npitch;
                                 poseFlags = Protocol.POSE_RIDING;
                                 playerEntity.position.set(px, py, pz);
                                 playerEntity.yaw = yaw; playerEntity.pitch = pitch;
                                 hasPos = true;
                                 broadcastState();
                                 int rcx = (int) Math.floor(px / Chunk.SIZE);
                                 int rcz = (int) Math.floor(pz / Chunk.SIZE);
                                 if (rcx != lastChunkX || rcz != lastChunkZ) {
                                     int pcx = lastChunkX, pcz = lastChunkZ;
                                     lastChunkX = rcx; lastChunkZ = rcz;
                                     onChunkCrossing(this, rcx, rcz, pcx, pcz);
                                     pruneSentChunks(rcx, rcz);
                                 }
                                 break;
                             }
                             // Sitting (no vehicle): the seat owns the
                             // position too — coordinates are ignored and
                             // everyone sees the sitting pose.
                             if (playerEntity != null && playerEntity.isSitting()) {
                                 px = playerEntity.position.x;
                                 py = playerEntity.position.y;
                                 pz = playerEntity.position.z;
                                 yaw = (float) nyaw; pitch = (float) npitch;
                                 poseFlags = Protocol.POSE_SITTING;
                                 playerEntity.yaw = yaw; playerEntity.pitch = pitch;
                                 hasPos = true;
                                 broadcastState();
                                 break;
                             }
                            // One event for the whole update: position, facing,
                            // AND pose (sneak/sprint) ride the same packet, so
                            // pose edges are move events — compare isSneaking()
                            // to wasSneaking() to see a toggle. There is no
                            // separate toggle event: firing one for a shift in
                            // place (no movement) just invites bugs and extra
                            // packets.
                            if (plugins != null && pluginPlayer != null && hasPos) {
                                boolean wasSneak = (poseFlags & Protocol.POSE_CROUCH) != 0;
                                boolean isSneak = (npose & Protocol.POSE_CROUCH) != 0;
                                boolean wasSprint = (poseFlags & Protocol.POSE_SPRINT) != 0;
                                boolean isSprint = (npose & Protocol.POSE_SPRINT) != 0;
                                if (npx != px || npy != py || npz != pz
                                        || nyaw != yaw || npitch != pitch
                                        || isSneak != wasSneak || isSprint != wasSprint) {
                                    PlayerMoveEvent me = new PlayerMoveEvent(pluginPlayer,
                                            new Location(px, py, pz, yaw, pitch),
                                            new Location(npx, npy, npz, (float) nyaw, (float) npitch),
                                            wasSneak, isSneak, wasSprint, isSprint);
                                    plugins.post(me);
                                    if (me.isCancelled()) {
                                        // Reject AND snap the client back —
                                        // silently ignoring the packet would
                                        // leave them walking locally while the
                                        // server (and everyone else) sees a
                                        // frozen player. Breaking here keeps
                                        // the old pose flags too.
                                        send(snap(px, py, pz, 0));
                                        break;
                                    }
                                }
                            }
                            px = npx; py = npy; pz = npz;
                            yaw = (float) nyaw; pitch = (float) npitch;
                            poseFlags = npose;
                            hasPos = true;
                            // Mirror onto the world entity — it is what gets
                            // saved. Health is server-authoritative since v6;
                            // the client stopped sending it in v15.
                            if (playerEntity != null) {
                                playerEntity.position.set(px, py, pz);
                                playerEntity.yaw = yaw; playerEntity.pitch = pitch;
                            }
                             // Relay to other players (they render each
                             // other) — but only when something actually
                             // changed, so idle heartbeats cost nothing.
                             if (Math.abs(px - lastRelayX) > 0.004
                                     || Math.abs(py - lastRelayY) > 0.004
                                     || Math.abs(pz - lastRelayZ) > 0.004
                                     || Math.abs(yaw - lastRelayYaw) > 0.01f
                                     || Math.abs(pitch - lastRelayPitch) > 0.01f
                                     || poseFlags != lastRelayFlags) {
                                 lastRelayX = px; lastRelayY = py; lastRelayZ = pz;
                                 lastRelayYaw = yaw; lastRelayPitch = pitch;
                                 lastRelayFlags = poseFlags;
                                 broadcastState();
                             }
                             int ccx = (int) Math.floor(px / Chunk.SIZE);
                            int ccz = (int) Math.floor(pz / Chunk.SIZE);
                            if (ccx != lastChunkX || ccz != lastChunkZ) {
                                int pcx = lastChunkX, pcz = lastChunkZ;
                                lastChunkX = ccx; lastChunkZ = ccz;
                                onChunkCrossing(this, ccx, ccz, pcx, pcz);
                                pruneSentChunks(ccx, ccz);
                            }
                            break;
                        }
                        case Protocol.PLAYER_SWING: {
                            // Interact arm swing: plugins see it first
                            // (animation + air-interact), then it's relayed.
                            if (plugins != null && pluginPlayer != null) {
                                plugins.post(new PlayerAnimationEvent(pluginPlayer));
                                PlayerInteractEvent ie = new PlayerInteractEvent(
                                        pluginPlayer, PlayerInteractEvent.Action.LEFT_CLICK_AIR);
                                plugins.post(ie);
                                if (ie.isCancelled()) break;
                            }
                            PlayerSwingPacket swing = new PlayerSwingPacket();
                            swing.entityId = playerEntity != null ? playerEntity.entityId : 0;
                            broadcastToOthers(swing);
                            break;
                        }
                         case Protocol.ENTITY_RIDE: {
                             // Stand-up request (sneak while riding or
                             // sitting, v8): dismount, or unsit.
                             if (playerEntity != null) {
                                 if (playerEntity.getVehicle() != null) dismount(playerEntity);
                                 else if (playerEntity.isSitting()) setSitting(playerEntity, false);
                             }
                             break;
                         }
                         case Protocol.PING: {
                            // In-game RTT probe: echo the client's timestamp
                            // back verbatim (the pre-join PING above is the
                            // server-list probe and carries online/max).
                            long ts = ((PingPacket) pk).timestamp;
                            PongPacket pong = new PongPacket();
                            pong.timestamp = ts;
                            send(pong);
                            break;
                        }
                        case Protocol.SET_RENDER_DISTANCE: {
                            // Client's effective render distance (settings
                            // slider / server cap). Stream and prune by the
                            // SAME distance the client unloads by, or
                            // sentChunks drifts from what the client holds.
                            viewDistance = Math.max(2, Math.min(VIEW_DISTANCE,
                                    ((SetRenderDistancePacket) pk).distance));
                            if (hasPos && lastChunkX != Integer.MIN_VALUE) {
                                streamChunksAround(this, lastChunkX, lastChunkZ);
                                pruneSentChunks(lastChunkX, lastChunkZ);
                            }
                            break;
                        }
                        case Protocol.UI_EVENT: {
                            // Server-UI interaction report (v9). Only the
                            // currently-open UI counts -- stale or forged
                            // events are dropped, every field is
                            // length-checked, and delivery is scoped to
                            // the UI's holder plugin so other plugins
                            // can't snoop or hijack it.
                            UiEventPacket ue = (UiEventPacket) pk;
                            int uiId = ue.uiId;
                            String elementId = ue.elementId;
                            String action = ue.action;
                            String value = ue.value;
                            if (elementId.length() > Protocol.UI_MAX_ID
                                    || action.length() > 16
                                    || value.length() > Protocol.UI_MAX_TEXT) break;
                            Ui ui = openUi;
                            if (plugins != null && pluginPlayer != null && ui != null
                                    && openUiId != 0 && uiId == openUiId) {
                                // A window's [x] reports ("winId", "close", "window"):
                                // the UI itself stays open. Only the whole-UI
                                // close (ESC / closeUi) tears the state down.
                                if ("close".equals(action) && !"window".equals(value)) {
                                    openUiId = 0;
                                    openUi = null;
                                }
                                plugins.postToPlugin(ui.getHolder(), new PlayerUiEvent(
                                        pluginPlayer, ui, uiId, elementId, action, value));
                            }
                            break;
                        }
                        case Protocol.CHAT: {
                            String message = ((ChatPacket) pk).message.trim();
                            if (message.isEmpty() || message.length() > 256) break;
                            // Plugins see command lines before the registry does.
                            if (plugins != null && message.startsWith("/")) {
                                PlayerCommandPreprocessEvent ce =
                                        new PlayerCommandPreprocessEvent(pluginPlayer, message);
                                plugins.post(ce);
                                if (ce.isCancelled()) break;
                                message = ce.getMessage();
                            }
                            // Commands never reach chat or chat events.
                            if (message.startsWith("/")
                                    && commandManager.dispatch(pluginPlayer, message)) break;
                            if (plugins != null) {
                                PlayerChatEvent e = new PlayerChatEvent(pluginPlayer, message);
                                plugins.post(e);
                                if (e.isCancelled()) break;
                                message = e.getMessage();
                            }
                            broadcastChat(username, message);
                            break;
                        }
                        case Protocol.RESPAWN: {
                            // Death-screen respawn request.
                            PlayerEntity rpe = playerEntity;
                            if (rpe == null || !rpe.dead) break;
                            rpe.health = rpe.maxHealth;
                            rpe.dead = false;
                            damageAccum = 0f; regenAccum = 0f; sinceDamage = 999f;
                            double sx = SPAWN_X, sz = SPAWN_Z;
                            double sy = findSpawnY();
                            if (plugins != null && pluginPlayer != null) {
                                PlayerRespawnEvent re = new PlayerRespawnEvent(
                                        pluginPlayer, new Location(sx, sy, sz));
                                plugins.post(re);
                                Location rl = re.getRespawnLocation();
                                sx = rl.getX(); sy = rl.getY(); sz = rl.getZ();
                            }
                            rpe.position.set(sx, sy, sz);
                            px = sx; py = sy; pz = sz; hasPos = true;
                            send(snap(sx, sy, sz, 1)); // bit0: respawn
                            pushHealth();
                            break;
                        }
                        case Protocol.SLOT_CLICK: {
                            // Window click (v10): the server owns every
                            // stack — the click is a request, the answer is
                            // always a corrective sync.
                            SlotClickPacket sc = (SlotClickPacket) pk;
                            handleSlotClick(sc.windowId, sc.slotId, sc.action);
                            break;
                        }
                        case Protocol.OPEN_CONTAINER: {
                            // Client right-clicked a container block.
                            OpenContainerPacket oc = (OpenContainerPacket) pk;
                            int bx = oc.x, by = oc.y, bz = oc.z;
                            openContainerWindow(bx, by, bz);
                            break;
                        }
                        case Protocol.CONTAINER_CLOSE: {
                            // Client closed its window (ESC): tear the
                            // window down without echoing the close.
                            int windowId = ((ContainerClosePacket) pk).windowId;
                            if (windowId != 0 && windowId == openWindowId)
                                closeContainerWindow(false);
                            break;
                        }
                        case Protocol.CRAFT_REQUEST: {
                            handleCraftRequest(((CraftRequestPacket) pk).recipeId);
                            break;
                        }
                        default: break; // unknown packet: ignore (forward-compat)
                    }
                }
             } catch (IOException ignored) {
             } finally {
                 // Leave no dangling ride/sit state: step off our vehicle,
                 // put down anyone riding us (piggyback), stand up.
                 PlayerEntity qe = playerEntity;
                 if (qe != null) {
                     dismount(qe);
                     for (Entity p
                             : new java.util.ArrayList<>(qe.getPassengers())) dismount(p);
                     qe.setSitting(false);
                 }
                 // Return the cursor stack / close any window BEFORE the
                 // quit flush below, so the returned items persist with
                 // the player entity.
                 if (qe != null && (openWindowId != 0 || cursorStack != null))
                     closeContainerWindow(false);
                 if (joined && hasPos) world.saveEntities(); // cheap quit flush
                if (plugins != null && pluginPlayer != null) {
                    plugins.post(new PlayerQuitEvent(pluginPlayer));
                }
                if (joined) {
                    // Tell everyone else this player is gone.
                    PlayerLeavePacket leave = new PlayerLeavePacket();
                    leave.uuid = uuid;
                    broadcastToOthers(leave);
                    broadcastChat(null, username + " left the game");
                }
                clients.remove(this);
                clientThreads.remove(Thread.currentThread());
                // Graceful: let the writer drain PONG/KICK before closing.
                // Only force if the outbox stays full (dead writer already
                // force-closed the socket in that case).
                try {
                    if (!outbox.offer(CLOSE, 2, java.util.concurrent.TimeUnit.SECONDS)) forceClose();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    forceClose();
                }
                if (joined) System.out.println("[server] " + username + " left");
            }
        }

        /** Queue a frame to every joined client except this one. */
        private void broadcastToOthers(byte[] frame) {
            for (ClientConn c : clients) {
                if (c != this && c.joined) c.send(frame);
            }
        }

        private void broadcastToOthers(Packet p) { broadcastToOthers(enc(p)); }

        /** PLAYER_STATE frame carrying this conn's current position/pose. */
        byte[] stateFrame() {
            // Entity id, not the uuid string: this frame rides every
            // movement tick, and the id is already bound via PLAYER_JOIN.
            PlayerStatePacket p = new PlayerStatePacket();
            p.entityId = playerEntity != null ? playerEntity.entityId : 0;
            p.x = (float) px; p.y = (float) py; p.z = (float) pz;
            p.yawWire = Protocol.yawToWire(yaw);
            p.pitchWire = Protocol.pitchToWire(pitch);
            p.flags = poseFlags;
            return enc(p);
        }

        /** ENTITY_HANDS frame carrying this conn's held stacks, or null
         *  before the entity exists. */
        byte[] handsFrame() {
            PlayerEntity pe = playerEntity;
            if (pe == null) return null;
            EntityHandsPacket p = new EntityHandsPacket();
            p.entityId = pe.entityId;
            p.mainHand = pe.mainHand();
            p.offHand = pe.offHand();
            return enc(p);
        }

        /** Relays our current position/pose to everyone else. */
        void broadcastState() { broadcastToOthers(stateFrame()); }

    void kick(String reason) {
        if (plugins != null && joined && pluginPlayer != null)
            plugins.post(new PlayerKickEvent(pluginPlayer, reason));
        // Handshake path: a KICK must be deliverable pre-login too (version
        // mismatch, auth rejection, duplicate identity) — send() refuses
        // frames until HELLO_CONFIRM, which the client never gets to send
        // when it's being kicked.
        KickPacket kp = new KickPacket();
        kp.reason = reason;
        sendHandshake(kp);
            close(); // poison queued AFTER the kick frame, so it gets delivered
            System.out.println("[server] kicked " + username + ": " + reason);
        }
    }

    /** Surface height at spawn: two blocks above the first solid block down from the top. */
    private float findSpawnY() {
        world.getChunk(0, 0); // make sure the spawn chunk exists
        for (int y = Chunk.HEIGHT - 1; y > 0; y--) {
        long state = world.getBlock(8, y, 8).getState();
            Block t = BlockRegistry.byId(
                    BlockState.typeId(state));
            if (t.isSolid() && !t.isLiquid()) return y + 2.0f;
        }
        return 110f; // empty world fallback
    }
}
