package server.plugin;

import java.util.List;

/** What plugins are allowed to do to the server. */
public interface ServerInterface {
    /** All currently connected players. */
    List<Player> getOnlinePlayers();

    /** Player by username (exact match), or null. */
    Player getPlayer(String username);

    /** Server world block access. */
    int getBlock(int x, int y, int z);
    void setBlock(int x, int y, int z, int state); // broadcast to everyone

    /** Send a chat/system message to every connected player. */
    void broadcast(String message);

    /** Kick a player with a reason. */
    void kickPlayer(Player player, String reason);

    /** True if the server verifies sessions against the auth server. */
    boolean isOnlineMode();
}
