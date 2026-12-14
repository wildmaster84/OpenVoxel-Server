package computer;

import net.openvoxel.server.api.event.player.PlayerUiEvent;
import net.openvoxel.server.api.Ui;

/** Wallpaper + taskbar accent, applied live via updateUi. */
public final class SettingsApp implements App {

    static final String[] ACCENTS = {"#2B62CE", "#10B981", "#F59E0B", "#EF4444"};

    @Override public String id() { return "settings"; }
    @Override public String title() { return "Settings"; }
    @Override public String icon() { return "icons/settings.png"; }

    @Override public void declareWindow(Ui.Builder b, ComputerPlugin.Session s) {
        b.window("settings", "Settings", "#0A44C3", "#4589EC").at(56, 30, 34, 38)
         .rect("", "#ECE9D8F2").at(0, 0, 100, 100).inWindow("settings")
         .toggle("s_dark", "Dark wallpaper", s.darkWallpaper)
             .at(6, 8, 88, 14).inWindow("settings")
         .choice("s_accent", "Taskbar", indexOf(s.accent), ACCENTS)
             .at(6, 30, 88, 14).inWindow("settings")
         .label("applies live").at(6, 52, 60, 8)
             .textColor(0x1F1F1F).inWindow("settings");
    }

    @Override public boolean onUi(ComputerPlugin.Session s, PlayerUiEvent e) {
        if ("toggle".equals(e.getAction()) && e.getElementId().equals("s_dark")) {
            s.darkWallpaper = Boolean.parseBoolean(e.getValue());
            s.player.updateUi("wallpaper", null,
                    s.darkWallpaper ? "wallpaper_light" : "wallpaper");
            return true;
        }
        if ("change".equals(e.getAction()) && e.getElementId().equals("s_accent")) {
            s.accent = e.getValue();
            // Recolor the taskbar (middle band color for the default blue).
            s.player.updateUi("taskbar", null, ComputerPlugin.band(s.accent, 1));
            return true;
        }
        return false;
    }

    private static int indexOf(String accent) {
        for (int i = 0; i < ACCENTS.length; i++) {
            if (ACCENTS[i].equalsIgnoreCase(accent)) return i;
        }
        return 0;
    }
}
