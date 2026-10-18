package net.openvoxel.server.plugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

/**
 * A YAML configuration tree with Bukkit-style dot-path access. Plugins get
 * one through {@link Plugin#getConfig()}; the file lives at
 * {@code plugins/<PluginName>/config.yml}.
 *
 * <p>Values are YAML scalars (String, Number, Boolean) or nested
 * maps/lists of them. Dot paths walk nested maps: {@code spawn.x} reads
 * the {@code x} key inside the {@code spawn} map.
 *
 * <p>Defaults: a config can carry a default tree (usually the config.yml
 * bundled in the plugin jar). Getters fall back to defaults when the key
 * is not explicitly set, so adding new options in an update never breaks
 * existing user configs.
 */
public final class YamlConfig {
    private Map<String, Object> root = new LinkedHashMap<>();
    private Map<String, Object> defaults;

    private YamlConfig() {}

    /** Loads a config from disk; a missing or unreadable file yields an
     *  empty config (never throws, never blocks server boot). */
    public static YamlConfig load(File file) {
        YamlConfig cfg = new YamlConfig();
        if (file != null && file.isFile()) {
            try (InputStreamReader in = new InputStreamReader(
                    new FileInputStream(file), StandardCharsets.UTF_8)) {
                cfg.root = toMap(new Yaml().load(in));
            } catch (Exception e) {
                System.out.println("[config] failed to parse " + file.getName()
                        + " (" + e.getMessage() + ") -- starting with an empty config");
            }
        }
        return cfg;
    }

    /** Loads a config tree from a stream (used for jar-bundled defaults). */
    public static YamlConfig load(InputStream in) {
        YamlConfig cfg = new YamlConfig();
        cfg.root = toMap(new Yaml().load(new InputStreamReader(in, StandardCharsets.UTF_8)));
        return cfg;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> toMap(Object loaded) {
        return loaded instanceof Map ? (Map<String, Object>) loaded : new LinkedHashMap<>();
    }

    /** Supplies a fallback tree consulted when a key is not explicitly set. */
    public void setDefaults(YamlConfig defaults) {
        this.defaults = defaults == null ? null : defaults.root;
    }

    /** True when the key resolves, from the config or the defaults. */
    public boolean contains(String path) {
        return walk(root, path) != null || (defaults != null && walk(defaults, path) != null);
    }

    /** True only when the key is explicitly set in the config file. */
    public boolean isSet(String path) {
        return walk(root, path) != null;
    }

    /** The value at the path, or {@code def} when unset (or of another type). */
    public Object get(String path, Object def) {
        Object v = walk(root, path);
        if (v == null && defaults != null) v = walk(defaults, path);
        return v == null ? def : v;
    }

    public String getString(String path, String def) {
        Object v = get(path, null);
        return v == null ? def : String.valueOf(v);
    }

    public String getString(String path) { return getString(path, null); }

    public int getInt(String path, int def) {
        Object v = get(path, null);
        if (v instanceof Number) return ((Number) v).intValue();
        if (v instanceof String) {
            try { return Integer.parseInt((String) v); } catch (NumberFormatException ignored) {}
        }
        return def;
    }

    public long getLong(String path, long def) {
        Object v = get(path, null);
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof String) {
            try { return Long.parseLong((String) v); } catch (NumberFormatException ignored) {}
        }
        return def;
    }

    public double getDouble(String path, double def) {
        Object v = get(path, null);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) {
            try { return Double.parseDouble((String) v); } catch (NumberFormatException ignored) {}
        }
        return def;
    }

    public boolean getBoolean(String path, boolean def) {
        Object v = get(path, null);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String) return Boolean.parseBoolean((String) v);
        return def;
    }

    /** A list of strings at the path (scalars are stringified), or an
     *  empty list when unset. */
    public List<String> getStringList(String path) {
        Object v = get(path, null);
        List<String> out = new ArrayList<>();
        if (v instanceof List) {
            for (Object e : (List<?>) v) if (e != null) out.add(String.valueOf(e));
        }
        return out;
    }

    /** Sets a value (scalars, maps, and lists of them are YAML-safe).
     *  Intermediate maps are created as needed; a null value removes the
     *  key. */
    public void set(String path, Object value) {
        if (path == null || path.isEmpty()) throw new IllegalArgumentException("empty path");
        String[] parts = path.split("\\.");
        Map<String, Object> node = root;
        for (int i = 0; i < parts.length - 1; i++) {
            Object next = node.get(parts[i]);
            if (!(next instanceof Map)) {
                next = new LinkedHashMap<String, Object>();
                node.put(parts[i], next);
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> cast = (Map<String, Object>) next;
            node = cast;
        }
        if (value == null) node.remove(parts[parts.length - 1]);
        else node.put(parts[parts.length - 1], value);
    }

    /** Writes the config to disk as block-style YAML (creates parents). */
    public void save(File file) throws IOException {
        if (file.getParentFile() != null) file.getParentFile().mkdirs();
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setIndent(2);
        opts.setPrettyFlow(true);
        try (FileWriter out = new FileWriter(file, StandardCharsets.UTF_8)) {
            out.write(new Yaml(opts).dump(root));
        }
    }

    /** Walks a dot path; returns the value or null when any segment misses. */
    private static Object walk(Map<String, Object> from, String path) {
        if (path == null || path.isEmpty()) return null;
        Object node = from;
        for (String part : path.split("\\.")) {
            if (!(node instanceof Map)) return null;
            node = ((Map<?, ?>) node).get(part);
            if (node == null) return null;
        }
        return node;
    }
}
