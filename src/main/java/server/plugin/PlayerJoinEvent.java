package server.plugin;

/** Fired when a player has passed auth and is about to join. */
public class PlayerJoinEvent {
    private final Player player;
    private boolean cancelled;
    private String kickReason = "join denied by plugin";

    public PlayerJoinEvent(Player player) { this.player = player; }

    public Player getPlayer() { return player; }

    public boolean isCancelled() { return cancelled; }
    public void cancel() { cancelled = true; }

    /** Message shown when the join is cancelled. */
    public String getKickReason() { return kickReason; }
    public void setKickReason(String reason) { this.kickReason = reason; }
}
