package net.openvoxel.server.api.block;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.openvoxel.engine.item.Material;
import net.openvoxel.engine.world.block.Block;
import net.openvoxel.engine.world.block.BlockRegistry;
import net.openvoxel.engine.world.block.RenderLayer;
import net.openvoxel.engine.world.block.blocks.DataBlock;
import net.openvoxel.server.api.Plugin;
import net.openvoxel.server.api.PluginAssets;

/**
 * Fluent custom-block definition. Start one from
 * {@code VoxelServer.registerBlock("potato")} (or {@code getServer()
 * .registerBlock(plugin, "potato")}) and finish with {@link #register()}:
 * <pre>{@code
 * registerBlock("potato")
 *         .models("models/blocks/potato_0.json",   // data 0 = stage 0
 *                 "models/blocks/potato_1.json",
 *                 "models/blocks/potato_2.json",
 *                 "models/blocks/potato_3.json")
 *         .solid(false)
 *         .foliage(true)
 *         .placeableOn("dirt", "grass")
 *         .register();
 * }</pre>
 *
 * <p>Model paths are resources inside the owning plugin's jar. The server
 * namespaces them on the wire, rewrites the model JSON's texture paths to
 * the namespaced copies, and pushes everything to clients at join
 * (protocol v16, BLOCK_REGISTRY + ASSET). Ids auto-assign in registration
 * order; pin one with {@link #id(int)} if a save format ever needs it
 * frozen.
 *
 * <p>The block is data only - growth, drops and harvest are server-side
 * plugin code driven by events ({@code BlockBreakEvent},
 * {@code BlockPlaceEvent}) and the scheduler. Per-cell state lives in
 * {@code BlockState.data(state)} (8 bits, 0..255) and picks the model
 * variant.
 */
public final class BlockDef {
    private static final List<BlockRegistry.SyncedDef> REGISTERED = new ArrayList<>();

    private final String name;
    private Plugin owner;
    private int id; // 0 = auto-assign
    private final List<String> models = new ArrayList<>();
    private boolean solid = true;
    private boolean foliage = false;
    private boolean burnable = false;
    private boolean occludesLight = true;
    private int lightEmission = 0;
    private RenderLayer renderLayer = RenderLayer.OPAQUE;
    private String soundGroup = "stone";
    private int tickDelay = 0;
    private final List<String> placeableOn = new ArrayList<>();

    public BlockDef(String name) { this.name = name; }

    /** The plugin this block belongs to. Its model/texture paths are
     *  resources inside the plugin jar. */
    public BlockDef ownedBy(Plugin p) { owner = p; return this; }

    /** Pins the block id (default: auto-assign in registration order). */
    public BlockDef id(int v) { id = v; return this; }

    /** The single model for every state. */
    public BlockDef model(String path) {
        models.clear();
        models.add(path);
        return this;
    }

    /** One model per {@code BlockState.data(state)} value: index 0 is the
     *  default state, index 1 the next, and so on. */
    public BlockDef models(String... paths) {
        models.clear();
        for (String p : paths) models.add(p);
        return this;
    }

    public BlockDef solid(boolean v) { solid = v; return this; }
    public BlockDef foliage(boolean v) { foliage = v; return this; }
    public BlockDef burnable(boolean v) { burnable = v; return this; }
    public BlockDef occludesLight(boolean v) { occludesLight = v; return this; }
    public BlockDef lightEmission(int v) { lightEmission = v; return this; }
    public BlockDef renderLayer(RenderLayer v) { renderLayer = v; return this; }
    /** Convenience for {@code renderLayer(RenderLayer.TRANSLUCENT)}. */
    public BlockDef translucent() { renderLayer = RenderLayer.TRANSLUCENT; return this; }
    public BlockDef soundGroup(String v) { soundGroup = v; return this; }
    /** Ticks until this block's scheduled tick fires. 0 = never scheduled. */
    public BlockDef tickDelay(int v) { tickDelay = v; return this; }
    /** Blocks this block can sit on (block names). Empty = anywhere. */
    public BlockDef placeableOn(String... names) {
        placeableOn.clear();
        for (String n : names) placeableOn.add(n);
        return this;
    }

    /** Registers the block (idempotent: an existing block with the same
     *  name is returned as-is). */
    public Block register() {
        Block existing = BlockRegistry.byName(name);
        if (existing != null) return existing;

        List<String> wireModels = new ArrayList<>();
        for (String m : models) {
            if (m == null || m.isEmpty()) { wireModels.add(""); continue; }
            if (owner == null) { wireModels.add(m); continue; }
            String wire = PluginAssets.namespace(owner, m);
            byte[] raw = owner.getResourceBytes(m);
            if (raw != null && !PluginAssets.has(wire)) {
                String json = new String(raw, StandardCharsets.UTF_8);
                json = rewriteTextures(owner, json);
                PluginAssets.recordBytes(wire, json.getBytes(StandardCharsets.UTF_8));
            }
            wireModels.add(wire);
        }

        Block[] on = new Block[placeableOn.size()];
        int n = 0;
        for (String s : placeableOn) {
            Block b = BlockRegistry.byName(s);
            if (b != null) on[n++] = b;
        }
        if (n != on.length) {
            Block[] trimmed = new Block[n];
            System.arraycopy(on, 0, trimmed, 0, n);
            on = trimmed;
        }

        Block block = new DataBlock(solid, foliage, burnable, occludesLight,
                lightEmission, renderLayer, soundGroup, tickDelay, null, on);
        int assigned = id > 0 ? id : BlockRegistry.nextFreeId();
        BlockRegistry.register(assigned, name, block);
        Material.registerBlockItem(block);

        REGISTERED.add(new BlockRegistry.SyncedDef(assigned, name, wireModels,
                solid, foliage, burnable, occludesLight, lightEmission,
                renderLayer.ordinal(), soundGroup, tickDelay,
                new ArrayList<>(placeableOn)));
        return block;
    }

    /** Every plugin block registered on this server, in registration order. */
    public static List<BlockRegistry.SyncedDef> registered() {
        return List.copyOf(REGISTERED);
    }

    /**
     * Prefixes every texture path inside the model's "textures" object that
     * exists in the plugin jar with the plugin namespace, and records the
     * texture as an asset. Paths that are engine textures (not in the jar)
     * are left alone, so a plugin model can reuse stone/dirt.
     */
    private static String rewriteTextures(Plugin owner, String json) {
        int idx = json.indexOf("\"textures\"");
        if (idx < 0) return json;
        int open = json.indexOf('{', idx);
        if (open < 0) return json;
        int depth = 0, close = -1;
        for (int i = open; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') { depth--; if (depth == 0) { close = i; break; } }
        }
        if (close < 0) return json;

        String block = json.substring(open, close + 1);
        Matcher m = Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"([^\"]+)\"").matcher(block);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String key = m.group(1);
            String value = m.group(2);
            String replacement = value;
            if (!value.startsWith("#")) {
                byte[] tex = owner.getResourceBytes(value);
                if (tex != null) {
                    String wire = PluginAssets.namespace(owner, value);
                    if (!PluginAssets.has(wire)) PluginAssets.recordBytes(wire, tex);
                    replacement = wire;
                }
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(
                    "\"" + key + "\": \"" + replacement + "\""));
        }
        m.appendTail(sb);
        return json.substring(0, open) + sb + json.substring(close + 1);
    }
}
