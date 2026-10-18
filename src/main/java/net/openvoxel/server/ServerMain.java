package net.openvoxel.server;

import net.openvoxel.server.plugin.PluginManager;

import java.io.File;

/**
 * Dedicated headless server.
 *   java -jar openvoxel-net.openvoxel.server.jar [--port 25565] [--seed 2025]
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
        String authServer = "https://open-voxel.net";
        String serverId = ""; // empty = auto: derive from the client's server list entry

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--port": port = Integer.parseInt(value(args, ++i, arg)); break;
                case "--seed": seed = Long.parseLong(value(args, ++i, arg)); break;
                case "--online-mode": onlineMode = Boolean.parseBoolean(value(args, ++i, arg)); break;
                case "--auth-server": authServer = value(args, ++i, arg); break;
                case "--server-id": serverId = value(args, ++i, arg); break;
                default:
                    System.err.println("unknown argument: " + arg);
                    System.exit(2);
            }
        }

        GameServer server = new GameServer(seed, onlineMode, authServer, serverId);
        // Plugin API is dedicated-server only — the integrated singleplayer
        // server (inside the client) never loads plugins and stays vanilla.
        PluginManager plugins = new PluginManager();
        server.enablePlugins(plugins);
        plugins.loadAll(new File("plugins"), server.pluginApi());
        server.start(port);

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        Thread.currentThread().join(); // keep alive
    }

    private static String value(String[] args, int i, String flag) {
        if (i >= args.length) {
            System.err.println(flag + " requires a value");
            System.exit(2);
        }
        return args[i];
    }
}
