package net.openvoxel.server.api.item;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.openvoxel.engine.item.Material;
import net.openvoxel.server.api.Plugin;
import net.openvoxel.server.api.PluginAssets;

/**
 * Fluent custom-item definition. Start one from
 * {@code VoxelServer.registerItem("sword")} (or {@code getServer()
 * .registerItem(plugin, "sword")}) and finish with {@link #register()}:
 * <pre>{@code
 * registerItem("sword")
 *         .texture("assets/sword.png")   // inside your plugin jar
 *         .maxStack(1)
 *         .register();
 * }</pre>
 *
 * <p>Texture/model paths are resources inside the owning plugin's jar —
 * the server namespaces them on the wire and pushes the bytes to clients
 * at join (protocol v14). Ids auto-assign in registration order; pin one
 * with {@link #id(int)} if a save format ever needs it frozen.
 */
public final class ItemDef {
    private final String name;
    private Plugin owner;
    private int id; // 0 = auto-assign
    private String model;
    private String texture;
    private int maxStack = 64;
    private final Set<String> tags = new LinkedHashSet<>();
    private Material.Behavior behavior = Material.Behavior.NONE;
    private String behaviorTarget;
    private boolean animated;

    public ItemDef(String name) { this.name = name; }

    /** The plugin this item belongs to. Its texture/model paths are
     *  resources inside the plugin jar — namespaced on the wire and
     *  pushed to clients at join (protocol v14). */
    public ItemDef ownedBy(Plugin p) { owner = p; return this; }

    /** Pins the wire id (default: auto-assign in registration order). */
    public ItemDef id(int v) { id = v; return this; }
    /** Blockbench model path; omit for a flat icon. */
    public ItemDef model(String v) { model = v; return this; }
    public ItemDef texture(String v) { texture = v; return this; }
    public ItemDef maxStack(int v) { maxStack = v; return this; }
    /** Container filter tags (e.g. "book" for bookshelves). */
    public ItemDef tags(String... v) { tags.addAll(List.of(v)); return this; }
    public ItemDef behavior(Material.Behavior b) { behavior = b; return this; }
    /** Behavior + target (block name / entity type / inventory id). */
    public ItemDef behavior(Material.Behavior b, String target) {
        behavior = b; behaviorTarget = target;
        return this;
    }
    /** Model plays the "animation" key on loop. */
    public ItemDef animated(boolean v) { animated = v; return this; }

    /** Puts the item in the Material registry (idempotent: an item that
     *  already exists — e.g. synced in from a multiplayer session — is
     *  returned as-is). */
    public Material register() {
        String wireModel = model, wireTexture = texture;
        if (owner != null) {
            if (texture != null) {
                wireTexture = PluginAssets.namespace(owner, texture);
                PluginAssets.record(wireTexture, owner, texture);
            }
            if (model != null) {
                wireModel = PluginAssets.namespace(owner, model);
                PluginAssets.record(wireModel, owner, model);
            }
        }
        Material existing = Material.byName(name);
        if (existing != null) return existing;
        return Material.register(name, id, wireModel, wireTexture, maxStack,
                tags, behavior, behaviorTarget, animated);
    }
}
