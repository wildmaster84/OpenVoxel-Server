package server;

import server.plugin.PluginManager;

import java.io.File;

/**
 * Dedicated headless server.
 *   java -jar openvoxel-server.jar [--port 25565] [--seed 2025]
 *       [--online-mode true|false] [--auth-server http://host:8370]
 *       [--server-id id]   optional; unset = derive from the client's server list entry
 */
public class ServerMain {
    public static void main(String[] args) throws Exception {
        // Dedicated servers are always headless: block textures must not touch
        // OpenGL. (The integrated singleplayer server runs inside the client,
        // where GL is up and this stays unset.)
        System.setProperty("openvoxel.headless", "true");

        int port = GameServer.DEFAULT_PORT;
        long seed = 2025L;
        boolean onlineMode = false;
        String authServer = "http://localhost:8370";
        String serverId = ""; // empty = auto: derive from the client's server list entry

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port": port = Integer.parseInt(args[++i]); break;
                case "--seed": seed = Long.parseLong(args[++i]); break;
                case "--online-mode": onlineMode = Boolean.parseBoolean(args[++i]); break;
                case "--auth-server": authServer = args[++i]; break;
                case "--server-id": serverId = args[++i]; break;
            }
        }

        GameServer server = new GameServer(seed, onlineMode, authServer, serverId);
        // Plugin API is dedicated-server only — the integrated singleplayer
        // server (inside the client) never loads plugins and stays vanilla.
        PluginManager plugins = new PluginManager();
        plugins.loadAll(new File("plugins"), server.pluginApi());
        server.enablePlugins(plugins);
        server.start(port);

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        Thread.currentThread().join(); // keep alive
    }
}
