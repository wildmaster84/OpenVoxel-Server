package server;

import engine.net.Protocol;
import engine.world.Chunk;
import engine.world.World;
import server.plugin.BlockChangeEvent;
import server.plugin.Player;
import server.plugin.PlayerJoinEvent;
import server.plugin.PlayerQuitEvent;
import server.plugin.PluginManager;
import server.plugin.ServerInterface;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.Deflater;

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
    private static final int VIEW_DISTANCE = 8;

    private final World world;
    private final boolean onlineMode;
    private final String authServer; // e.g. http://localhost:8370
    private final String serverId;   // matches the id clients register join-intents with
    private final List<ClientConn> clients = new CopyOnWriteArrayList<>();
    private volatile boolean running = true;
    private ServerSocket listener;
    private PluginManager plugins; // null = vanilla (integrated server)

    public GameServer(long seed, boolean onlineMode, String authServer, String serverId) {
        this.world = new World(seed);
        this.onlineMode = onlineMode;
        this.authServer = authServer;
        this.serverId = serverId;
    }

    public World getWorld() { return world; }

    /** Dedicated servers call this to enable the plugin API. */
    public void enablePlugins(PluginManager manager) {
        this.plugins = manager;
    }

    /** The plugin-facing API. Used by ServerMain to load plugins. */
    public ServerInterface pluginApi() { return pluginApi; }

    public void start(int port) throws IOException {
        listener = new ServerSocket(port);
        Thread t = new Thread(this::acceptLoop, "openvoxel-server");
        t.setDaemon(true);
        t.start();
        System.out.println("[server] listening on :" + actualPort()
                + (onlineMode ? " (online-mode, server-id="
                    + ((serverId != null && !serverId.isEmpty()) ? serverId : "auto-from-client") + ")"
                    : " (offline-mode)"));
    }

    public int actualPort() { return listener == null ? -1 : listener.getLocalPort(); }

    public void stop() {
        running = false;
        if (plugins != null) plugins.disableAll();
        try { if (listener != null) listener.close(); } catch (IOException ignored) {}
        for (ClientConn c : clients) c.close();
        world.save();
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket s = listener.accept();
                s.setTcpNoDelay(true);
                ClientConn conn = new ClientConn(s);
                clients.add(conn);
                Thread t = new Thread(conn, "client-" + s.getRemoteSocketAddress());
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                if (running) e.printStackTrace();
            }
        }
    }

    // ---------- auth ----------

    /** Verifies a joining player against the session server (hasJoined). */
    private boolean verifySession(String username, String ip, String effectiveServerId) {
        if (!onlineMode) return true;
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
            HttpURLConnection http = (HttpURLConnection)
                    new URL(authServer + "/session/hasJoined?" + query).openConnection();
            http.setConnectTimeout(5000);
            http.setReadTimeout(5000);
            return http.getResponseCode() == 200;
        } catch (Exception e) {
            System.out.println("[server] session check failed for " + username + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Validates the session token the client presented in HELLO directly
     * against the auth server, and checks it belongs to the claimed username.
     * Fails CLOSED: any error (auth server down, bad token) rejects the join.
     */
    private boolean verifyToken(String username, String token) {
        if (token == null || token.isEmpty()) return false;
        try {
            HttpURLConnection http = (HttpURLConnection)
                    new URL(authServer + "/auth/validate").openConnection();
            http.setRequestProperty("Authorization", "Bearer " + token);
            http.setConnectTimeout(5000);
            http.setReadTimeout(5000);
            if (http.getResponseCode() != 200) return false;
            String body = new String(http.getInputStream().readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8);
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("\"username\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
            return m.find() && m.group(1).equals(username);
        } catch (Exception e) {
            System.out.println("[server] token validation error for " + username
                    + ": " + e.getMessage());
            return false;
        }
    }

    private static boolean isLoopback(String ip) {
        return ip == null || ip.equals("127.0.0.1") || ip.equals("::1")
                || ip.equals("0:0:0:0:0:0:0:1") || ip.equals("localhost");
    }

    // ---------- chunk streaming ----------

    /** Sends all chunks within VIEW_DISTANCE of (ccx, ccz) that the client hasn't got. */
    private int streamChunksAround(ClientConn conn, int ccx, int ccz) throws IOException {
        int sent = 0;
        for (int dz = -VIEW_DISTANCE; dz <= VIEW_DISTANCE; dz++) {
            for (int dx = -VIEW_DISTANCE; dx <= VIEW_DISTANCE; dx++) {
                int cx = ccx + dx, cz = ccz + dz;
                if (conn.hasChunk(cx, cz)) continue;
                conn.sendChunk(cx, cz, world.getChunk(cx, cz));
                sent++;
            }
        }
        return sent;
    }

    private void broadcastBlockUpdate(int x, int y, int z, int state) {
        byte[] frame = new Protocol.PayloadWriter().id(Protocol.BLOCK_UPDATE)
                .i32(x).i32(y).i32(z).i32(state).toArray();
        for (ClientConn c : clients) {
            try { Protocol.writeFrame(c.out, frame); } catch (IOException ignored) {}
        }
    }

    /** Plugin view of this server. */
    private final ServerInterface pluginApi = new ServerInterface() {
        @Override public java.util.List<Player> getOnlinePlayers() {
            java.util.List<Player> list = new java.util.ArrayList<>();
            for (ClientConn c : clients) {
                Player p = c.pluginPlayer();
                if (p != null) list.add(p);
            }
            return list;
        }
        @Override public Player getPlayer(String username) {
            for (ClientConn c : clients) {
                Player p = c.pluginPlayer();
                if (p != null && p.getName().equals(username)) return p;
            }
            return null;
        }
        @Override public int getBlock(int x, int y, int z) {
            if (y < 0 || y >= Chunk.HEIGHT) return 0;
            return world.getBlock(x, y, z).getState();
        }
        @Override public void setBlock(int x, int y, int z, int state) {
            if (y < 0 || y >= Chunk.HEIGHT) return;
            world.setBlock(x, y, z, new engine.world.AbstractBlock(state));
            broadcastBlockUpdate(x, y, z, state);
        }
        @Override public void broadcast(String message) {
            // TODO protocol: no chat frame yet — log for now so plugins see it
            System.out.println("[chat] " + message);
        }
        @Override public void kickPlayer(Player player, String reason) {
            for (ClientConn c : clients) {
                Player p = c.pluginPlayer();
                if (p == player) { c.kick(reason); return; }
            }
        }
        @Override public boolean isOnlineMode() { return onlineMode; }
    };

    // ---------- per-client connection ----------

    private class ClientConn implements Runnable {
        final Socket socket;
        final DataInputStream in;
        final DataOutputStream out;
        private final java.util.Set<Long> sentChunks = new java.util.HashSet<>();
        private String username = "?";
        private String uuid = "?";
        private Player pluginPlayer; // set after auth, before join fires
        private int lastChunkX = Integer.MIN_VALUE, lastChunkZ = Integer.MIN_VALUE;

        ClientConn(Socket s) throws IOException {
            this.socket = s;
            this.in = new DataInputStream(s.getInputStream());
            this.out = new DataOutputStream(s.getOutputStream());
        }

        boolean hasChunk(int cx, int cz) {
            return sentChunks.contains(((long) cx << 32) | (cz & 0xffffffffL));
        }

        /** Player identity for plugins; null until the player has joined. */
        Player pluginPlayer() { return pluginPlayer; }

        void sendChunk(int cx, int cz, Chunk chunk) throws IOException {
            // Serialize states in (x*16+z)*256+y order, deflated.
            byte[] raw = new byte[Chunk.SIZE * Chunk.SIZE * Chunk.HEIGHT * 4];
            int p = 0;
            for (int x = 0; x < Chunk.SIZE; x++)
                for (int z = 0; z < Chunk.SIZE; z++)
                    for (int y = 0; y < Chunk.HEIGHT; y++) {
                        int v = chunk.getState(x, y, z);
                        raw[p++] = (byte) (v >>> 24);
                        raw[p++] = (byte) (v >>> 16);
                        raw[p++] = (byte) (v >>> 8);
                        raw[p++] = (byte) v;
                    }
            Deflater def = new Deflater();
            def.setInput(raw);
            def.finish();
            byte[] comp = new byte[raw.length + 64];
            int compLen = def.deflate(comp);
            def.end();

            Protocol.writeFrame(out, new Protocol.PayloadWriter().id(Protocol.CHUNK)
                    .i32(cx).i32(cz)
                    .u32(raw.length).u32(compLen)
                    .bytes(java.util.Arrays.copyOf(comp, compLen))
                    .toArray());
            sentChunks.add(((long) cx << 32) | (cz & 0xffffffffL));
        }

        @Override
        public void run() {
            try {
                // First frame: PING = server-list probe (answer + close), else HELLO.
                byte[] first = Protocol.readFrame(in);
                if (first == null) { close(); return; }
                if ((first[0] & 0xff) == Protocol.PING) {
                    int online = 0;
                    for (ClientConn c : clients) if (c.pluginPlayer() != null) online++;
                    Protocol.writeFrame(out, new Protocol.PayloadWriter().id(Protocol.PONG)
                            .u32(online).u32(MAX_PLAYERS).toArray());
                    close();
                    return;
                }
                if ((first[0] & 0xff) != Protocol.HELLO) { close(); return; }
                byte[] hello = first;
                Protocol.PayloadReader r = new Protocol.PayloadReader(hello, 1);
                int protocol = r.i32();
                username = r.utf();
                uuid = r.utf();
                String token = r.utf();
                String clientServerId = r.utf();

                if (protocol != Protocol.VERSION) { kick("protocol mismatch"); return; }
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
                    if (!verifyToken(username, token)) { kick("invalid session token"); return; }
                    // Gate 2: the player must have registered a join intent for
                    // THIS server (one-shot, IP-bound) — binds the session here.
                    if (!verifySession(username, ip, effectiveId)) { kick("session verification failed"); return; }
                }

                // Plugin join gate (dedicated servers only).
                pluginPlayer = new Player(username, uuid, ip);
                if (plugins != null) {
                    PlayerJoinEvent join = new PlayerJoinEvent(pluginPlayer);
                    plugins.fireJoin(join);
                    if (join.isCancelled()) { kick(join.getKickReason()); return; }
                }

                // Spawn: above the surface at origin.
                float spawnY = 110f; // safe default above terrain; physics settles
                Protocol.writeFrame(out, new Protocol.PayloadWriter().id(Protocol.HELLO_ACK)
                        .u8(1).utf("welcome").f32(8f).f32(spawnY).f32(8f).toArray());
                int sent = streamChunksAround(this, 0, 0);
                System.out.println("[server] " + username + " joined (" + ip
                        + ", streamed " + sent + " chunks)");

                // Read loop.
                while (running) {
                    byte[] frame = Protocol.readFrame(in);
                    if (frame == null) break;
                    Protocol.PayloadReader pr = new Protocol.PayloadReader(frame, 1);
                    switch (frame[0] & 0xff) {
                        case Protocol.SET_BLOCK: {
                            int x = pr.i32(), y = pr.i32(), z = pr.i32(), state = pr.i32();
                            if (y < 0 || y >= Chunk.HEIGHT) break;
                            if (plugins != null) {
                                BlockChangeEvent e = new BlockChangeEvent(pluginPlayer,
                                        x, y, z, world.getBlock(x, y, z).getState(), state);
                                plugins.fireBlockChange(e);
                                if (e.isCancelled()) break;
                                state = e.getNewState();
                            }
                            world.setBlock(x, y, z, new engine.world.AbstractBlock(state));
                            broadcastBlockUpdate(x, y, z, state);
                            System.out.println("[server] " + username + " "
                                    + (state == 0 ? "broke" : "placed " + state)
                                    + " @ " + x + "," + y + "," + z);
                            break;
                        }
                        case Protocol.PLAYER_POS: {
                            float px = pr.f32(); pr.f32(); float pz = pr.f32();
                            int ccx = (int) Math.floor(px / Chunk.SIZE);
                            int ccz = (int) Math.floor(pz / Chunk.SIZE);
                            if (ccx != lastChunkX || ccz != lastChunkZ) {
                                lastChunkX = ccx; lastChunkZ = ccz;
                                streamChunksAround(this, ccx, ccz);
                            }
                            break;
                        }
                        default: break; // unknown packet: ignore (forward-compat)
                    }
                }
            } catch (IOException ignored) {
            } finally {
                if (plugins != null && pluginPlayer != null) {
                    plugins.fireQuit(new PlayerQuitEvent(pluginPlayer));
                }
                clients.remove(this);
                close();
                System.out.println("[server] " + username + " left");
            }
        }

        private void kick(String reason) {
            try {
                Protocol.writeFrame(out, new Protocol.PayloadWriter().id(Protocol.KICK).utf(reason).toArray());
            } catch (IOException ignored) {}
            close();
            System.out.println("[server] kicked " + username + ": " + reason);
        }

        void close() {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }
}
