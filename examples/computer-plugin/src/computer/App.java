package computer;

import net.openvoxel.server.api.event.player.PlayerUiEvent;
import net.openvoxel.server.api.Ui;

/**
 * One OpenOS application. Apps are stateless singletons; all mutable state
 * lives in the player's Session. The desktop builds one window per open
 * app, and UI events are routed to every open app until one consumes them.
 *
 * <p>Future apps (app store, web browser) plug in by implementing this and
 * registering in ComputerPlugin.onEnable().
 */
public interface App {

    /** Registry id ("term", "files", ...) — also the window id. */
    String id();

    /** Shown in the start menu, window title and desktop label. */
    String title();

    /** Plugin-jar resource path of the desktop/start-menu icon. */
    String icon();

    /** Declares this app's window (and anything else it owns) on the
     *  desktop builder. Called only while the app is open. */
    void declareWindow(Ui.Builder b, ComputerPlugin.Session s);

    /** Handles this app's element ids. @return true if consumed. */
    boolean onUi(ComputerPlugin.Session s, PlayerUiEvent e);

    /** State initialized when the app first opens. */
    default void onOpen(ComputerPlugin.Session s) {}
}
