package net.openvoxel.server.api;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Registry of asset files served to clients (protocol v14). When a plugin
 * registers an item whose texture/model path points at a resource inside
 * the plugin jar, the path is namespaced ({@code plugins/<plugin>/<path>})
 * and recorded here; GameServer pushes the bytes to each client at join
 * via the ASSET packet, and the client caches them on disk.
 */
public final class PluginAssets {
    private PluginAssets() {}

    /** One served file: the wire path the client caches under, plus how to
     *  read the bytes (a resource in the owning plugin's jar). */
    public static final class Entry {
        private final String servedPath;
        private final ClassLoader loader;
        private final String resource;

        Entry(String servedPath, ClassLoader loader, String resource) {
            this.servedPath = servedPath;
            this.loader = loader;
            this.resource = resource;
        }

        public String servedPath() { return servedPath; }

        /** Reads the asset bytes from the plugin jar, or null if missing. */
        public byte[] readBytes() {
            try (InputStream in = loader.getResourceAsStream(resource)) {
                return in != null ? in.readAllBytes() : null;
            } catch (IOException e) {
                return null;
            }
        }
    }

    private static final List<Entry> ENTRIES = new CopyOnWriteArrayList<>();

    /** Records an asset to serve. Called by item registration. */
    public static void record(String servedPath, Plugin owner, String resource) {
        ENTRIES.add(new Entry(servedPath, owner.getClass().getClassLoader(), resource));
    }

    /** All assets to push at join, in registration order. */
    public static List<Entry> entries() {
        return List.copyOf(ENTRIES);
    }

    /** Namespaces a plugin-relative asset path for the wire/cache:
     *  {@code assets/sword.png} from plugin "demo" becomes
     *  {@code plugins/demo/assets/sword.png}. */
    public static String namespace(Plugin owner, String path) {
        return "plugins/" + owner.getName() + "/" + path;
    }
}
