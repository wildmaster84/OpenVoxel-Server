package server.plugin;

/** Fired when a player disconnects (clean leave, kick, or dropped socket). */
public class PlayerQuitEvent {
    private final Player player;

    public PlayerQuitEvent(Player player) { this.player = player; }

    public Player getPlayer() { return player; }
}
