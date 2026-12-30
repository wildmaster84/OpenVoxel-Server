package net.openvoxel.server.crafting;

import net.openvoxel.engine.crafting.Recipe;
import net.openvoxel.engine.item.Material;
import net.openvoxel.engine.util.Json;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Station crafting recipes, loaded from {@code recipes/*.json} at server
 * startup. One file per recipe; drop a new .json in and restart to add one.
 *
 * <pre>
 * {
 *   "id": "cut_log",                       // optional: defaults to the file name
 *   "name": "Cut Log",                     // optional: defaults to the id, prettied
 *   "station": "workbench",                // optional, default "workbench"
 *   "time": 0.5,                           // seconds, default 1
 *   "inputs": [ { "item": "block:oak_log", "count": 1 } ],
 *   "output": { "item": "block:slab", "count": 4 }
 * }
 * </pre>
 *
 * Item names are Material names: "block:&lt;blockname&gt;" for block items,
 * or a custom item's name ("book", "potion", ...). A recipe with an unknown
 * item is skipped with a log line instead of failing the load.
 */
public final class RecipeRegistry {

    private static final Map<String, Recipe> BY_ID = new LinkedHashMap<>();

    /** Bundled defaults, copied into an empty recipes/ dir on first run. */
    private static final String[] DEFAULT_FILES = {
            "cut_log", "torches", "stone_slab", "stone_stairs", "gravel", "glass",
            "door", "dirt", "pumpkin", "flower", "snow", "leaves",
    };

    private RecipeRegistry() {}

    public static synchronized void load(File dir) {
        BY_ID.clear();
        if (!dir.isDirectory()) {
            dir.mkdirs();
            seedDefaults(dir);
        }
        File[] files = dir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".json"));
        if (files == null) files = new File[0];
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File f : files) {
            try {
                Recipe r = parse(f);
                if (BY_ID.containsKey(r.id)) {
                    System.out.println("[crafting] duplicate recipe id '" + r.id
                            + "' in " + f.getName() + " - skipped");
                    continue;
                }
                BY_ID.put(r.id, r);
            } catch (Exception e) {
                System.out.println("[crafting] skipped " + f.getName() + ": " + e.getMessage());
            }
        }
        System.out.println("[crafting] loaded " + BY_ID.size()
                + " recipe(s) from " + dir.getAbsolutePath());
    }

    public static synchronized List<Recipe> all() {
        return new ArrayList<>(BY_ID.values());
    }

    public static synchronized Recipe byId(String id) {
        return BY_ID.get(id);
    }

    /** Registers a recipe at runtime (plugin API). A duplicate id is
     *  refused rather than silently replacing the shipped recipe. */
    public static synchronized boolean register(Recipe r) {
        if (r == null || r.id == null || r.id.isBlank()) return false;
        if (BY_ID.containsKey(r.id)) return false;
        if (Material.byName(r.outputItem) == null) return false;
        for (Recipe.Ingredient in : r.inputs) {
            if (in == null || Material.byName(in.item) == null) return false;
        }
        BY_ID.put(r.id, r);
        return true;
    }

    /** Removes a recipe by id. Returns true when one was removed. */
    public static synchronized boolean unregister(String id) {
        return BY_ID.remove(id) != null;
    }

    private static void seedDefaults(File dir) {
        for (String name : DEFAULT_FILES) {
            try (InputStream in = RecipeRegistry.class.getResourceAsStream("/recipes/" + name + ".json")) {
                if (in == null) continue;
                byte[] bytes = in.readAllBytes();
                Files.write(new File(dir, name + ".json").toPath(), bytes);
            } catch (Exception e) {
                System.out.println("[crafting] could not seed " + name + ".json: " + e.getMessage());
            }
        }
    }

    private static Recipe parse(File f) throws Exception {
        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        // Editors on Windows (Notepad, PowerShell) like to prepend a UTF-8 BOM;
        // the JSON parser does not skip it, so strip it here.
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') text = text.substring(1);
        Map<String, Object> o = Json.obj(Json.parse(text));
        if (o == null) throw new IllegalArgumentException("top level must be a JSON object");

        String id = Json.str(o.get("id"));
        if (id == null || id.isBlank()) {
            String n = f.getName();
            id = n.substring(0, n.length() - 5);
        }
        String name = Json.str(o.get("name"));
        if (name == null || name.isBlank()) name = Recipe.pretty(id);
        String station = Json.str(o.get("station"));
        float seconds = (float) Json.num(o.get("time"), 1.0);

        List<Recipe.Ingredient> inputs = new ArrayList<>();
        List<Object> inArr = Json.arr(o.get("inputs"));
        if (inArr == null || inArr.isEmpty())
            throw new IllegalArgumentException("needs a non-empty \"inputs\" array");
        for (Object io : inArr) {
            Map<String, Object> im = Json.obj(io);
            if (im == null) throw new IllegalArgumentException("each input must be an object");
            String item = requireItem(im.get("item"), "input");
            int count = (int) Json.num(im.get("count"), 1);
            if (count < 1) throw new IllegalArgumentException("input count must be >= 1");
            inputs.add(new Recipe.Ingredient(item, count));
        }

        Map<String, Object> out = Json.obj(o.get("output"));
        if (out == null) throw new IllegalArgumentException("needs an \"output\" object");
        String outItem = requireItem(out.get("item"), "output");
        int outCount = (int) Json.num(out.get("count"), 1);
        if (outCount < 1) throw new IllegalArgumentException("output count must be >= 1");

        return new Recipe(id, name, station, seconds, inputs, outItem, outCount);
    }

    private static String requireItem(Object raw, String what) {
        String item = Json.str(raw);
        if (item == null || item.isBlank())
            throw new IllegalArgumentException(what + " needs an \"item\" string");
        if (Material.byName(item) == null)
            throw new IllegalArgumentException("unknown item '" + item + "' (" + what + ")");
        return item;
    }
}
