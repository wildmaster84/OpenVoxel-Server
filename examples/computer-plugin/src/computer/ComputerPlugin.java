package computer;

import java.io.File;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.openvoxel.engine.input.Key;
import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.Plugin;
import net.openvoxel.server.api.VoxelServer;
import net.openvoxel.server.api.event.EventHandler;
import net.openvoxel.server.api.event.Listener;
import net.openvoxel.server.api.event.player.PlayerInteractEvent;
import net.openvoxel.server.api.event.player.PlayerKeyPressEvent;
import net.openvoxel.server.api.event.player.PlayerQuitEvent;
import net.openvoxel.server.api.event.player.PlayerUiEvent;
import net.openvoxel.server.api.Ui;

/**
 * OpenOS -- a pocket computer built on the server-driven UI protocol.
 * The desktop is the root layer; each app is a draggable window the client
 * manages. Apps are pluggable (see {@link App}); the registry drives the
 * desktop icons, the start menu and event routing.
 *
 * <p>Opens three ways: /computer, the Y key, or using the "computer" item
 * (registered from this plugin's jar via the v12/v14 item APIs).
 *
 * <p>Apps ship with real per-player storage (see {@link Vfs}): the file
 * explorer browses/creates/deletes files, and the terminal's ls/cd/cat/
 * mkdir/rm/write operate on the same filesystem.
 */
public class ComputerPlugin extends Plugin implements Listener {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    /** Per-player computer state. */
    public static final class Session {
        final ComputerPlugin os;
        final Player player;
        final File home;
        boolean desktopOpen;
        boolean darkWallpaper = false; // false = Bliss day, true = dusk
        String accent = SettingsApp.ACCENTS[0];
        boolean startOpen;
        final LinkedHashSet<String> openApps = new LinkedHashSet<>();
        // terminal
        final List<String> termLines = new ArrayList<>();
        File termCwd;
        String lastCmd = "";
        // files
        File filesCwd;
        int filesPage;
        boolean delMode;
        String filter = "";
        String sortMode = "Name";
        String prompt;
        String promptName = "";
        File viewerFile;
        List<String> viewerLines = new ArrayList<>();

        Session(ComputerPlugin os, Player p) {
            this.os = os;
            this.player = p;
            this.home = Vfs.home(os.getDataFolder(), p.getName());
        }
    }

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final List<App> apps = new ArrayList<>();
    private final Map<String, App> byId = new LinkedHashMap<>();

    @Override
    public void onEnable() {
        registerApp(new TerminalApp());
        registerApp(new FilesApp());
        registerApp(new SettingsApp());
        // Future apps (app store, web browser) register here the same way.

        VoxelServer.getPluginManager().registerEvents(this, this);
        VoxelServer.getCommandManager().register("computer",
                "open your pocket computer", (sender, args) -> openDesktop(sender), this);

        // The pocket computer item: icon ships in this jar; using it (right
        // click a block with it held) boots the desktop.
        registerItem("computer")
                .texture("icons/computer.png")
                .maxStack(1)
                .register();

        getLogger().info("OpenOS ready -- /computer, the Y key, or the computer item");
    }

    private void registerApp(App app) {
        apps.add(app);
        byId.put(app.id(), app);
    }

    @Override
    public void onDisable() {
        sessions.clear();
    }

    // ------------------------------------------------------------- desktop

    void openDesktop(Player p) {
        Session s = sessions.computeIfAbsent(p.getUuid(), k -> new Session(this, p));
        s.desktopOpen = true;
        Ui.Builder b = Ui.builder(this, "OpenOS")
                .windowSize(80, 80)
                .asset("wallpaper", res("icons/desktop.png"))
                .asset("wallpaper_light", res("icons/wallpaper_light.png"))
                .asset("icon.folder", res("icons/folder.png"))
                .asset("icon.file", res("icons/file.png"));
        for (App app : apps) b.asset("icon." + app.id(), res(app.icon()));

        // Layout from the UI Builder "desktop" project (854x480 design,
        // converted to panel percent): a centered screen bezel holding the
        // wallpaper desktop, with the taskbar docked at its bottom edge --
        // Start button, pinned app icons, live clock.
        b.rect("screen", "#111624").at(8, 1, 83, 97)
         .image("wallpaper", s.darkWallpaper ? "wallpaper_light" : "wallpaper")
                .at(9, 2, 83, 89)
         .rect("taskbar", band(s.accent, 1)).at(8, 91, 83, 7)
         .button("start", "Start").at(9, 93, 5, 5).textColor(0xFFFFFF)
         .image("pin.files", "icon.files").at(15, 92, 3, 6)
         .image("pin.terminal", "icon.terminal").at(19, 92, 3, 6)
         .label("clock", now()).at(82, 93, 8, 4).textColor(0xFFFFFF);

        // desktop icons, one per registered app (64px design grid)
        int i = 0;
        for (App app : apps) {
            b.image("app." + app.id(), "icon." + app.id()).at(9 + i * 8, 3, 7, 13);
            i++;
        }

        if (s.startOpen) declareStartMenu(b, s);
        for (String id : s.openApps) {
            App app = byId.get(id);
            if (app != null) app.declareWindow(b, s);
        }
        p.openUi(b.build());
        scheduleClockTick(s);
    }

    private void declareStartMenu(Ui.Builder b, Session s) {
        // XP two-panel start menu: dark blue frame, white app list on the
        // left, light blue "places" on the right, Log Off at the bottom.
        b.window("start", "Start", "#0A3BBE", "#2A5AC8").at(1, 44, 28, 50)
         .rect("", "#0A3BBEF2").at(0, 0, 100, 100).inWindow("start")
         .label("user", s.player.getName()).at(5, 3, 60, 8)
             .textColor(0xFFFFFF).inWindow("start")
         .rect("", "#FFFFFF").at(3, 14, 54, 78).inWindow("start")
         .rect("", "#C9D9F1").at(57, 14, 40, 78).inWindow("start");
        int i = 0;
        for (App app : apps) {
            b.button("sm_" + app.id(), app.title()).at(5, 18 + i * 12, 50, 10)
                    .textColor(0x0A246A).inWindow("start");
            i++;
        }
        b.button("place.files", "My Documents").at(59, 18, 36, 10)
                .textColor(0x0A246A).inWindow("start")
         .button("place.computer", "My Computer").at(59, 30, 36, 10)
                .textColor(0x0A246A).inWindow("start")
         .button("place.settings", "Control Panel").at(59, 42, 36, 10)
                .textColor(0x0A246A).inWindow("start")
         .button("logoff", "Log Off").at(59, 80, 36, 10)
                .textColor(0x0A246A).inWindow("start");
    }

    /** Taskbar band color: the XP blue gradient for the default accent,
     *  a flat recolor otherwise. */
    static String band(String accent, int i) {
        if (SettingsApp.ACCENTS[0].equalsIgnoreCase(accent)) {
            return new String[]{"#3673D9", "#2B62CE", "#2158BE"}[i];
        }
        return accent;
    }

    void closeApp(Session s, String id) {
        s.openApps.remove(id);
        if (s.desktopOpen) openDesktop(s.player); // rebuild without the window
    }

    private void openApp(Session s, String id) {
        App app = byId.get(id);
        if (app == null) return;
        if (!s.openApps.contains(id)) app.onOpen(s);
        s.openApps.add(id);
        openDesktop(s.player);
    }

    /** Live taskbar clock while the desktop is open. */
    private void scheduleClockTick(Session s) {
        VoxelServer.getScheduler().runLater(this, () -> {
            if (!s.desktopOpen || sessions.get(s.player.getUuid()) != s) return;
            s.player.updateUi("clock", now(), null);
            scheduleClockTick(s);
        }, 20);
    }

    // -------------------------------------------------------------- events

    @EventHandler
    public void onUi(PlayerUiEvent e) {
        Player p = e.getPlayer();
        Session s = sessions.get(p.getUuid());
        if (s == null) return;

        if ("close".equals(e.getAction())) {
            if ("window".equals(e.getValue())) {
                // A window's [x]: the client already hid it; drop it from
                // the model so the next rebuild omits it.
                String id = e.getElementId();
                if ("start".equals(id)) s.startOpen = false;
                else if ("viewer".equals(id)) s.viewerFile = null;
                else if ("prompt".equals(id)) s.prompt = null;
                else s.openApps.remove(id);
            } else {
                s.desktopOpen = false; // ESC: stop the clock
            }
            return;
        }

        if ("click".equals(e.getAction())) {
            String id = e.getElementId();
            if ("start".equals(id)) {
                s.startOpen = !s.startOpen;
                openDesktop(p);
                return;
            }
            if (id.startsWith("app.")) {
                openApp(s, id.substring(4));
                return;
            }
            if (id.startsWith("pin.")) {
                openApp(s, id.substring(4));
                return;
            }
            if (id.startsWith("sm_")) {
                s.startOpen = false;
                openApp(s, id.substring(3));
                return;
            }
            if (id.startsWith("place.")) {
                s.startOpen = false;
                openApp(s, id.substring(6));
                return;
            }
            if (id.equals("logoff")) {
                s.startOpen = false;
                s.desktopOpen = false;
                p.closeUi();
                return;
            }
        }

        // Route to open apps until one consumes the event.
        for (String openId : s.openApps) {
            App app = byId.get(openId);
            if (app != null && app.onUi(s, e)) return;
        }
    }

    /** Y toggles the computer, from anywhere in the world. */
    @EventHandler
    public void onKey(PlayerKeyPressEvent e) {
        if (e.getKey() != Key.Y) return;
        Player p = e.getPlayer();
        Session s = sessions.get(p.getUuid());
        if (s != null && s.desktopOpen) {
            s.desktopOpen = false;
            p.closeUi();
        } else {
            openDesktop(p);
        }
    }

    /** Using the computer item (right click a block with it held) boots it. */
    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        net.openvoxel.engine.item.ItemStack hand = e.getPlayer().getMainHand();
        if (hand == null || !hand.material().itemName().equals("computer")) return;
        if (e.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        e.setCancelled(true);
        openDesktop(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        sessions.remove(e.getPlayer().getUuid());
    }

    // ------------------------------------------------------------ helpers

    private byte[] res(String path) {
        byte[] b = getResourceBytes(path);
        if (b == null) throw new IllegalStateException("missing bundled asset: " + path);
        return b;
    }

    static String now() {
        return LocalTime.now().format(CLOCK);
    }
}
