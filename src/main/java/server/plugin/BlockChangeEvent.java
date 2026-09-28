package server.plugin;

/** Fired when a player places or breaks a block. Cancel to deny the edit. */
public class BlockChangeEvent {
    private final Player player;
    private final int x, y, z;
    private final int previousState;
    private int newState;
    private boolean cancelled;

    public BlockChangeEvent(Player player, int x, int y, int z,
                            int previousState, int newState) {
        this.player = player;
        this.x = x; this.y = y; this.z = z;
        this.previousState = previousState;
        this.newState = newState;
    }

    public Player getPlayer() { return player; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }
    public int getPreviousState() { return previousState; }
    public int getNewState() { return newState; }

    /** Replace the block the player is placing with a different state. */
    public void setNewState(int state) { this.newState = state; }

    public boolean isCancelled() { return cancelled; }
    public void cancel() { cancelled = true; }
}
