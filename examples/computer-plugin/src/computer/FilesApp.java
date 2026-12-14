package computer;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import net.openvoxel.server.api.event.player.PlayerUiEvent;
import net.openvoxel.server.api.Ui;

/**
 * File explorer over the per-player VFS -- the plugin API showcase:
 * breadcrumb bar, live search (rows repaint in place via updateUi, no
 * rebuild per keystroke), sort choice, per-row folder/file icons,
 * New Folder / New File prompt windows, a Del toggle, paging, a disk
 * usage progress bar and a status line. Clicking a text file opens a
 * viewer window.
 */
public final class FilesApp implements App {

    private static final int ROWS = 7;
    private static final long QUOTA_BYTES = 64L * 1024L;
    private static final String[] SORTS = {"Name", "Size"};

    @Override public String id() { return "files"; }
    @Override public String title() { return "Files"; }
    @Override public String icon() { return "icons/files.png"; }

    @Override public void onOpen(ComputerPlugin.Session s) {
        s.filesCwd = s.home;
        s.filesPage = 0;
        s.delMode = false;
        s.filter = "";
        s.sortMode = SORTS[0];
        s.prompt = null;
        s.viewerFile = null;
    }

    /** Filtered + sorted listing of the current directory. */
    private static List<File> visible(ComputerPlugin.Session s) {
        List<File> out = new ArrayList<>();
        String f = s.filter.toLowerCase();
        for (File e : Vfs.list(s.filesCwd)) {
            if (f.isEmpty() || e.getName().toLowerCase().contains(f)) out.add(e);
        }
        if ("Size".equals(s.sortMode)) {
            out.sort((a, c) -> Long.compare(c.length(), a.length()));
        }
        return out;
    }

    @Override public void declareWindow(Ui.Builder b, ComputerPlugin.Session s) {
        b.window("files", "Files", "#0A44C3", "#4589EC").at(28, 10, 44, 68)
         .rect("", "#ECE9D8F2").at(0, 0, 100, 100).inWindow("files");

        // toolbar: breadcrumb + Up
        b.label("f_path", Vfs.rel(s.home, s.filesCwd)).at(2, 2, 66, 8)
                .textColor(0x1F1F1F).inWindow("files");
        b.button("f_up", "Up").at(70, 2, 28, 9).inWindow("files");
        // search + sort + new + del
        b.textField("f_search", "search...", s.filter).at(2, 12, 34, 9).inWindow("files");
        b.choice("f_sort", "", indexOfSort(s.sortMode), SORTS).at(38, 12, 16, 10).inWindow("files");
        b.button("f_newdir", "+Folder").at(56, 12, 20, 9).inWindow("files");
        b.button("f_newfile", "+File").at(78, 12, 20, 9).inWindow("files");
        b.button("f_del", s.delMode ? "Del ON" : "Del off").at(2, 22, 16, 8).inWindow("files");

        List<File> entries = visible(s);
        int pages = Math.max(1, (entries.size() + ROWS - 1) / ROWS);
        if (s.filesPage >= pages) s.filesPage = pages - 1;
        for (int i = 0; i < ROWS; i++) {
            int idx = s.filesPage * ROWS + i;
            int y = 32 + i * 7;
            String name = "", size = "";
            boolean dir = false;
            if (idx < entries.size()) {
                File e = entries.get(idx);
                name = e.getName();
                dir = e.isDirectory();
                size = dir ? "<dir>" : humanSize(e.length());
            }
            b.image("", dir ? "icon.folder" : "icon.file").at(2, y, 5, 6).inWindow("files");
            b.button("f_row" + i, name).at(8, y, 56, 7).inWindow("files");
            b.label("f_size" + i, size).at(66, y, 32, 7)
                    .textColor(0x1F1F1F).inWindow("files");
        }

        // status bar: usage meter + counters + pager
        long used = Vfs.size(s.home);
        b.progress("f_use", "", Math.min(1f, used / (float) QUOTA_BYTES))
                .at(2, 84, 40, 5).inWindow("files");
        b.label("f_stat", entries.size() + " items  " + humanSize(used) + " / "
                + humanSize(QUOTA_BYTES)).at(2, 90, 60, 8)
                .textColor(0x1F1F1F).inWindow("files");
        b.button("f_prev", "<").at(64, 89, 10, 8).inWindow("files");
        b.label("f_page", (s.filesPage + 1) + "/" + pages).at(76, 90, 12, 7)
                .textColor(0x1F1F1F).inWindow("files");
        b.button("f_next", ">").at(90, 89, 10, 8).inWindow("files");

        if (s.viewerFile != null) declareViewer(b, s);
        if (s.prompt != null) declarePrompt(b, s);
    }

    private void declareViewer(Ui.Builder b, ComputerPlugin.Session s) {
        b.window("viewer", s.viewerFile.getName(), "#0A44C3", "#4589EC").at(16, 6, 52, 68)
         .rect("", "#ECE9D8F2").at(0, 0, 100, 100).inWindow("viewer");
        b.label("v_title", Vfs.rel(s.home, s.viewerFile) + "  "
                + humanSize(s.viewerFile.length())).at(3, 2, 94, 7)
                .textColor(0x1F1F1F).inWindow("viewer");
        for (int i = 0; i < 6; i++) {
            b.label("v_line" + i, i < s.viewerLines.size() ? s.viewerLines.get(i) : "")
             .at(3, 12 + i * 10, 94, 8).textColor(0x1F1F1F).inWindow("viewer");
        }
    }

    /** Small modal-ish window for New Folder / New File names. */
    private void declarePrompt(Ui.Builder b, ComputerPlugin.Session s) {
        String t = "dir".equals(s.prompt) ? "New Folder" : "New File";
        b.window("prompt", t, "#0A44C3", "#4589EC").at(34, 30, 30, 24)
         .rect("", "#ECE9D8F2").at(0, 0, 100, 100).inWindow("prompt")
         .label("Name:").at(4, 6, 20, 8).textColor(0x1F1F1F).inWindow("prompt")
         .textField("f_pname", t + " name...", s.promptName).at(4, 18, 92, 12).inWindow("prompt")
         .button("f_pok", "Create").at(4, 70, 44, 16).inWindow("prompt")
         .button("f_pcancel", "Cancel").at(52, 70, 44, 16).inWindow("prompt");
    }

    @Override public boolean onUi(ComputerPlugin.Session s, PlayerUiEvent e) {
        String id = e.getElementId();
        String act = e.getAction();

        // Live search: repaint rows in place, no rebuild.
        if ("text".equals(act) && id.equals("f_search")) {
            String f = e.getValue() == null ? "" : e.getValue();
            if (!f.equals(s.filter)) {
                s.filter = f;
                s.filesPage = 0;
                repaintListing(s);
            }
            return true;
        }
        if ("text".equals(act) && id.equals("f_pname")) {
            s.promptName = e.getValue() == null ? "" : e.getValue().trim();
            return true;
        }
        // Sort: idempotent -- the client flushes choice state before
        // EVERY click, so only rebuild when the selection really changed.
        if ("change".equals(act) && id.equals("f_sort")) {
            if (!e.getValue().equals(s.sortMode)) {
                s.sortMode = e.getValue();
                s.os.openDesktop(s.player);
            }
            return true;
        }
        if (!"click".equals(act)) return false;

        switch (id) {
            case "f_up": {
                if (!s.filesCwd.equals(s.home)) {
                    s.filesCwd = s.filesCwd.getParentFile();
                    s.filesPage = 0;
                }
                s.os.openDesktop(s.player);
                return true;
            }
            case "f_newdir":
            case "f_newfile": {
                s.prompt = id.endsWith("dir") ? "dir" : "file";
                s.promptName = "";
                s.os.openDesktop(s.player);
                return true;
            }
            case "f_pok": {
                String name = s.promptName;
                if (!name.isEmpty() && !name.contains("/") && !name.contains("\\")) {
                    File f = Vfs.resolve(s.home, s.filesCwd, name);
                    if (f != null) {
                        if ("dir".equals(s.prompt)) f.mkdirs();
                        else { try { f.createNewFile(); } catch (java.io.IOException ignored) {} }
                    }
                }
                s.prompt = null;
                s.os.openDesktop(s.player);
                return true;
            }
            case "f_pcancel": {
                s.prompt = null;
                s.os.openDesktop(s.player);
                return true;
            }
            case "f_del": {
                s.delMode = !s.delMode;
                s.player.updateUi("f_del", s.delMode ? "Del ON" : "Del off", null);
                return true;
            }
            case "f_prev": {
                if (s.filesPage > 0) { s.filesPage--; s.os.openDesktop(s.player); }
                return true;
            }
            case "f_next": {
                s.filesPage++;
                s.os.openDesktop(s.player);
                return true;
            }
            default: break;
        }
        if (id.startsWith("f_row")) {
            int idx = s.filesPage * ROWS + Integer.parseInt(id.substring(5));
            List<File> entries = visible(s);
            if (idx >= entries.size()) return true;
            File f = entries.get(idx);
            if (s.delMode) {
                if (!f.equals(s.home)) Vfs.delete(f);
                s.os.openDesktop(s.player);
                return true;
            }
            if (f.isDirectory()) {
                s.filesCwd = f;
                s.filesPage = 0;
                s.filter = "";
                s.os.openDesktop(s.player);
                return true;
            }
            s.viewerFile = f;
            s.viewerLines = Vfs.head(f, 6, 58);
            if (s.viewerLines == null) {
                s.viewerLines = new ArrayList<>();
                s.viewerLines.add("(binary file)");
            }
            s.os.openDesktop(s.player);
            return true;
        }
        return false;
    }

    /** Repaints rows/sizes/pager/status through updateUi -- the no-rebuild
     *  live-update path of the plugin UI API. */
    private void repaintListing(ComputerPlugin.Session s) {
        List<File> entries = visible(s);
        int pages = Math.max(1, (entries.size() + ROWS - 1) / ROWS);
        for (int i = 0; i < ROWS; i++) {
            int idx = s.filesPage * ROWS + i;
            String name = "", size = "";
            if (idx < entries.size()) {
                File e = entries.get(idx);
                name = e.getName();
                size = e.isDirectory() ? "<dir>" : humanSize(e.length());
            }
            s.player.updateUi("f_row" + i, name, null);
            s.player.updateUi("f_size" + i, size, null);
        }
        s.player.updateUi("f_page", (s.filesPage + 1) + "/" + pages, null);
        s.player.updateUi("f_stat", entries.size() + " items", null);
    }

    private static int indexOfSort(String sort) {
        for (int i = 0; i < SORTS.length; i++) {
            if (SORTS[i].equals(sort)) return i;
        }
        return 0;
    }

    private static String humanSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024f);
        return String.format("%.1f MB", bytes / (1024f * 1024f));
    }
}
