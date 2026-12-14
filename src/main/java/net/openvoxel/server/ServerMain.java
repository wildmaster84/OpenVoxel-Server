package net.openvoxel.server;

import net.openvoxel.server.api.PluginManager;

import java.io.File;

/**
 * Dedicated headless server.
 *   java -jar openvoxel-net.openvoxel.server.jar [--port 25565] [--seed 2025]
 *       [--online-mode true|false] [--auth-server http://host:8370]
 *       [--server-id id]   optional; unset = derive from the client's server list entry
 *       [--gamemode survival|creative]  default creative; survival locks the
 *       creative item palette server-side (CREATIVE_SET_HELD is rejected)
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
        int defaultGameMode = net.openvoxel.engine.net.Protocol.MODE_CREATIVE;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--port": port = Integer.parseInt(value(args, ++i, arg)); break;
                case "--seed": seed = Long.parseLong(value(args, ++i, arg)); break;
                case "--online-mode": onlineMode = Boolean.parseBoolean(value(args, ++i, arg)); break;
                case "--auth-server": authServer = value(args, ++i, arg); break;
                case "--server-id": serverId = value(args, ++i, arg); break;
                case "--gamemode":
                    String gm = value(args, ++i, arg).toLowerCase(java.util.Locale.ROOT);
                    if (!gm.equals("survival") && !gm.equals("creative")) {
                        System.err.println("--gamemode must be survival or creative, got: " + gm);
                        System.exit(2);
                    }
                    defaultGameMode = net.openvoxel.engine.net.Protocol.MODE_CREATIVE;
                    if (gm.equals("survival"))
                        defaultGameMode = net.openvoxel.engine.net.Protocol.MODE_SURVIVAL;
                    break;
                default:
                    System.err.println("unknown argument: " + arg);
                    System.exit(2);
            }
        }

        GameServer server = new GameServer(seed, onlineMode, authServer, serverId);
        server.setDefaultGameMode(defaultGameMode);
        // Plugin API is dedicated-server only — the integrated singleplayer
        // server (inside the client) never loads plugins and stays vanilla.
        PluginManagerImpl plugins = new PluginManagerImpl();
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
