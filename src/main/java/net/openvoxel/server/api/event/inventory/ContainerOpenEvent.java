package net.openvoxel.server.api.event.inventory;

import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.event.Cancellable;
import net.openvoxel.server.api.event.player.PlayerEvent;

/**
 * A player is about to open a container block's window (chest/bookshelf-
 * style block entity). Cancel to refuse the open — the client never sees
 * the window.
 */
public class ContainerOpenEvent extends PlayerEvent implements Cancellable {
    private final int x, y, z;
    private final String title;
    private final int size;
    private boolean cancelled;

    public ContainerOpenEvent(Player player, int x, int y, int z, String title, int size) {
        super(player);
        this.x = x; this.y = y; this.z = z;
        this.title = title;
        this.size = size;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }
    public String getTitle() { return title; }
    public int getSize() { return size; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
