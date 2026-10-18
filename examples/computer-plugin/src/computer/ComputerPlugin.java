package computer;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.Plugin;
import net.openvoxel.server.plugin.VoxelServer;
import net.openvoxel.server.plugin.event.EventHandler;
import net.openvoxel.server.plugin.event.Listener;
import net.openvoxel.server.plugin.event.player.PlayerQuitEvent;
import net.openvoxel.server.plugin.event.player.PlayerUiEvent;
import net.openvoxel.server.plugin.ui.Ui;

/**
 * OpenOS -- a pocket computer, Crayfish-device style, built entirely with
 * the declarative server-UI protocol. The desktop is the root layer;
 * each app is a draggable, overlapping window the client manages
 * (drag/z-order/close chrome is client-side presentation -- this plugin
 * only declares windows and answers events).
 *
 * <p>Demonstrates: PNG image assets, absolute layout, clickable icons,
 * solid rects (taskbar/window chrome), a live taskbar clock (updateUi),
 * an interactive terminal app, and a settings app that re-skins the
 * desktop LIVE (wallpaper swap + taskbar recolor via updateUi).
 *
 * <p>/computer opens the desktop. ESC closes. [x] closes one window.
 */
public class ComputerPlugin extends Plugin implements Listener {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] ACCENTS = {"#3B82F6", "#10B981", "#F59E0B", "#EF4444"};

    /** Per-player computer state. */
    private static final class Session {
        final Player player;
        boolean desktopOpen;
        boolean darkWallpaper = true;
        String accent = ACCENTS[0];
        final Set<String> openApps = new LinkedHashSet<>(); // "term"/"files"/"settings"
        // terminal app
        final List<String> termLines = new ArrayList<>();
        String lastCmd = "";
        Session(Player p) { this.player = p; }
    }

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        VoxelServer.getPluginManager().registerEvents(this, this);
        VoxelServer.getCommandManager().register("computer",
                "open your pocket computer", (sender, args) -> openDesktop(sender), this);
        getLogger().info("OpenOS ready -- /computer to boot");
    }

    @Override
    public void onDisable() {
        sessions.clear();
    }

    // ---------- desktop (root layer + one window per open app) ----------

    private void openDesktop(Player p) {
        Session s = sessions.computeIfAbsent(p.getUuid(), k -> new Session(p));
        s.desktopOpen = true;
        Ui.Builder b = Ui.builder(this, "OpenOS")
                .windowSize(80, 80)
                .asset("wallpaper", res("icons/wallpaper.png"))
                .asset("wallpaper_light", res("icons/wallpaper_light.png"))
                .asset("icon.terminal", res("icons/terminal.png"))
                .asset("icon.files", res("icons/files.png"))
                .asset("icon.settings", res("icons/settings.png"))
                .image("wallpaper", s.darkWallpaper ? "wallpaper" : "wallpaper_light")
                    .at(0, 0, 100, 100)
                .rect("taskbar", s.accent).at(0, 94, 100, 6)
                .label("OpenOS").at(2, 95, 12, 4)
                .label("clock", now()).at(90, 95, 8, 4)
                .image("app.terminal", "icon.terminal").at(8, 8, 10, 14)
                .label("Terminal").at(8, 24, 12, 4)
                .image("app.files", "icon.files").at(24, 8, 10, 14)
                .label("Files").at(24, 24, 12, 4)
                .image("app.settings", "icon.settings").at(40, 8, 10, 14)
                .label("Settings").at(40, 24, 12, 4);
        if (s.openApps.contains("term")) terminalWindow(b, s);
        if (s.openApps.contains("files")) filesWindow(b, p);
        if (s.openApps.contains("settings")) settingsWindow(b, s);
        p.openUi(b.build());
        scheduleClockTick(s);
    }

    /** Live taskbar clock: one scheduler hop per second while the
     *  desktop is open. updateUi misses are harmless, so window switches
     *  need no bookkeeping here. */
    private void scheduleClockTick(Session s) {
        VoxelServer.getScheduler().runLater(this, () -> {
            if (!s.desktopOpen || sessions.get(s.player.getUuid()) != s) return;
            s.player.updateUi("clock", now(), null);
            scheduleClockTick(s);
        }, 20);
    }

    // ---------- app windows (content coords are % of the window) ----------

    private void terminalWindow(Ui.Builder b, Session s) {
        b.window("term", "Terminal").at(12, 10, 55, 62)
         .rect("", "#0C0E10F2").at(0, 0, 100, 100).inWindow("term");
        for (int i = 0; i < 6; i++) {
            String line = i < s.termLines.size() ? s.termLines.get(i) : "";
            b.label("out" + i, line).at(4, 4 + i * 11, 92, 8).inWindow("term");
        }
        b.textField("cmd", "type a command...", "").at(4, 84, 70, 11).inWindow("term")
         .button("run", "Run").at(76, 84, 20, 11).inWindow("term");
    }

    private void filesWindow(Ui.Builder b, Player p) {
        b.window("files", "Files").at(28, 20, 42, 48)
         .rect("", "#16181CF2").at(0, 0, 100, 100).inWindow("files")
         .label("/home/" + p.getName()).at(6, 4, 80, 8).inWindow("files")
         .separator().at(6, 14, 88, 2).inWindow("files")
         .label("world.dat        1.2 KB").at(8, 22, 80, 8).inWindow("files")
         .label("notes.txt          341 B").at(8, 32, 80, 8).inWindow("files")
         .label("reactor.log      8.7 KB").at(8, 42, 80, 8).inWindow("files");
    }

    private void settingsWindow(Ui.Builder b, Session s) {
        b.window("settings", "Settings").at(48, 32, 36, 42)
         .rect("", "#16181CF2").at(0, 0, 100, 100).inWindow("settings")
         .toggle("dark", "Dark wallpaper", s.darkWallpaper)
             .at(6, 8, 88, 14).inWindow("settings")
         .choice("accent", "Taskbar", indexOfAccent(s.accent), ACCENTS)
             .at(6, 28, 88, 14).inWindow("settings")
         .label("applies live").at(6, 48, 60, 8).inWindow("settings");
    }

    // ---------- terminal commands ----------

    private void runCommand(Player p, Session s) {
        String cmd = s.lastCmd.trim();
        if (!cmd.isEmpty()) {
            String[] parts = cmd.split(" ", 2);
            switch (parts[0].toLowerCase()) {
                case "help": push(s, "help about time echo clear exit"); break;
                case "about": push(s, "OpenOS 1.0 -- server-driven UI demo"); break;
                case "time": push(s, now()); break;
                case "echo": push(s, parts.length > 1 ? parts[1] : ""); break;
                case "clear": s.termLines.clear(); break;
                case "exit": {
                    s.openApps.remove("term");
                    openDesktop(p); // server-driven window close: reopen without it
                    return;
                }
                default: push(s, "unknown: " + parts[0]); break;
            }
        }
        // Repaint the output lines in place (no window reopen).
        for (int i = 0; i < 6; i++) {
            p.updateUi("out" + i, i < s.termLines.size() ? s.termLines.get(i) : "", null);
        }
        p.updateUi("cmd", null, ""); // clear the input line
    }

    private static void push(Session s, String line) {
        s.termLines.add(line);
        while (s.termLines.size() > 6) s.termLines.remove(0);
    }

    // ---------- events ----------

    @EventHandler
    public void onUi(PlayerUiEvent e) {
        Player p = e.getPlayer();
        Session s = sessions.get(p.getUuid());
        if (s == null) return;
        switch (e.getAction()) {
            case "click": {
                switch (e.getElementId()) {
                    case "app.terminal": {
                        if (!s.openApps.contains("term")) {
                            s.termLines.clear();
                            s.termLines.add("OpenOS Terminal -- type 'help'");
                        }
                        s.openApps.add("term");
                        openDesktop(p);
                        break;
                    }
                    case "app.files": s.openApps.add("files"); openDesktop(p); break;
                    case "app.settings": s.openApps.add("settings"); openDesktop(p); break;
                    case "run": runCommand(p, s); break;
                    default: break; // wallpaper/taskbar clicks: ignore
                }
                break;
            }
            case "text": {
                if (e.getElementId().equals("cmd")) s.lastCmd = e.getValue();
                break;
            }
            case "toggle": {
                if (e.getElementId().equals("dark")) {
                    s.darkWallpaper = Boolean.parseBoolean(e.getValue());
                    // Re-skin the desktop in place -- no rebuild.
                    p.updateUi("wallpaper", null,
                            s.darkWallpaper ? "wallpaper" : "wallpaper_light");
                }
                break;
            }
            case "change": {
                if (e.getElementId().equals("accent")) {
                    s.accent = e.getValue();
                    p.updateUi("taskbar", null, s.accent); // recolor live
                }
                break;
            }
            case "close": {
                if (e.getValue().equals("window")) {
                    // A window's [x]: the client already hid it; drop it
                    // from the model so the next rebuild omits it.
                    s.openApps.remove(e.getElementId());
                } else {
                    s.desktopOpen = false; // ESC: stop the clock
                }
                break;
            }
            default: break;
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        sessions.remove(e.getPlayer().getUuid());
    }

    // ---------- helpers ----------

    private byte[] res(String path) {
        byte[] b = getResourceBytes(path);
        if (b == null) throw new IllegalStateException("missing bundled asset: " + path);
        return b;
    }

    private static String now() {
        return LocalTime.now().format(CLOCK);
    }

    private static int indexOfAccent(String accent) {
        for (int i = 0; i < ACCENTS.length; i++) {
            if (ACCENTS[i].equalsIgnoreCase(accent)) return i;
        }
        return 0;
    }
}
