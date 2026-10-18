package net.openvoxel.server.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Immutable plugin metadata, read from the jar before the plugin class is
 * loaded. Preferred source is {@code plugin.yml}:
 * <pre>{@code
 * name: MyPlugin          # required
 * main: com.example.MyPlugin  # required (Plugin subclass)
 * version: 1.2.0          # default "1.0"
 * description: What it does
 * author: you             # or authors: [you, them]
 * api-version: "1.0"      # plugin API this jar was built against
 * depend: [OtherPlugin]       # hard deps: load after them, refuse without
 * softdepend: [MaybeThere]    # order-only: load after if present
 * }</pre>
 * Legacy {@code plugin.properties} (name=, main=) still loads with all
 * other fields defaulted.
 */
public final class PluginMeta {
    private final String name;
    private final String version;
    private final String main;
    private final String description;
    private final String apiVersion;
    private final List<String> authors;
    private final List<String> depend;
    private final List<String> softDepend;

    private PluginMeta(String name, String version, String main, String description,
                       String apiVersion, List<String> authors,
                       List<String> depend, List<String> softDepend) {
        this.name = name;
        this.version = version;
        this.main = main;
        this.description = description;
        this.apiVersion = apiVersion;
        this.authors = Collections.unmodifiableList(new ArrayList<>(authors));
        this.depend = Collections.unmodifiableList(new ArrayList<>(depend));
        this.softDepend = Collections.unmodifiableList(new ArrayList<>(softDepend));
    }

    /** Parses a plugin.yml document. */
    public static PluginMeta fromYaml(Map<String, Object> y) {
        String author = str(y.get("author"));
        List<String> authors = list(y.get("authors"));
        if (author != null && !author.isEmpty()) authors.add(0, author);
        return new PluginMeta(
                str(y.get("name")),
                defaulted(str(y.get("version")), "1.0"),
                str(y.get("main")),
                defaulted(str(y.get("description")), ""),
                defaulted(str(y.get("api-version")), PluginManager.API_VERSION),
                authors, list(y.get("depend")), list(y.get("softdepend")));
    }

    /** Adapts a legacy plugin.properties document (name/main only). */
    public static PluginMeta fromProperties(Properties p) {
        return new PluginMeta(
                defaulted(p.getProperty("name"), "").trim(),
                "1.0",
                defaulted(p.getProperty("main"), "").trim(),
                "", PluginManager.API_VERSION,
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static String defaulted(String s, String def) { return s == null || s.isEmpty() ? def : s; }

    /** Accepts a YAML list or a single scalar; returns a mutable list. */
    private static List<String> list(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof List) {
            for (Object e : (List<?>) o) if (e != null) out.add(String.valueOf(e));
        } else if (o != null && !String.valueOf(o).isEmpty()) {
            out.add(String.valueOf(o));
        }
        return out;
    }

    /** Plugin name (required). */
    public String getName() { return name; }
    /** Plugin version string (default "1.0"). */
    public String getVersion() { return version; }
    /** Fully-qualified Plugin subclass (required). */
    public String getMain() { return main; }
    /** One-line description, may be empty. */
    public String getDescription() { return description; }
    /** Plugin API version the jar targets. */
    public String getApiVersion() { return apiVersion; }
    /** Authors (may be empty). */
    public List<String> getAuthors() { return authors; }
    /** Hard dependencies (plugin names); the jar is skipped without them. */
    public List<String> getDepend() { return depend; }
    /** Soft dependencies: load-order hints, ignored when absent. */
    public List<String> getSoftDepend() { return softDepend; }
}
