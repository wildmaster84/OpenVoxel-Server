package net.openvoxel.server;

import net.openvoxel.engine.item.ItemLoader;
import net.openvoxel.engine.item.Material;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The item registry, in code (protocol v12: no items.json — the server is
 * the holder of the item definitions and pushes them to clients at join
 * via ITEM_REGISTRY).
 *
 * Add an item by adding one line to {@link #registerAll()}:
 * <pre>
 *     item("sword").texture("textures/items/sword.png").maxStack(1).register();
 *     item("key").tags("quest").behavior(Behavior.OPEN_INVENTORY, "chest").register();
 * </pre>
 * Fields are typed — the {@link Material.Behavior} enum, int maxStack, real
 * string tags — so the IDE autocompletes instead of you guessing JSON keys.
 * Ids auto-assign in registration order (stable across restarts as long as
 * the order is); pin one explicitly with {@code .id(n)} if a save or plugin
 * ever needs it frozen.
 */
public final class ServerItems {
    private static boolean done = false;

    private ServerItems() {}

    /** All custom item registration happens here. Called once from
     *  GameServer.start(). Idempotent. */
    public static synchronized void registerAll() {
        if (done) return;
        done = true;
        // Implicit block:* materials from the shared BlockType enum — these
        // are never synced; the client derives the same set locally.
        ItemLoader.registerBlockItems();

        item("book")
                .texture("textures/items/book.png")
                .maxStack(16)
                .tags("book")
                .register();

        item("potion")
                .texture("textures/items/potion.png")
                .maxStack(16)
                .tags("potion")
                .register();
    }

    /** Starts a fluent item definition. */
    public static net.openvoxel.server.api.item.ItemDef item(String name) {
        return new net.openvoxel.server.api.item.ItemDef(name);
    }

}
