package computer;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import net.openvoxel.server.api.event.player.PlayerUiEvent;
import net.openvoxel.server.api.Ui;

/**
 * Terminal with a real command set over the per-player VFS:
 * help, about, time, echo, clear, exit, pwd, ls, cd, cat, mkdir, rm, write.
 * Output repaints in place via updateUi — no window rebuild per command.
 */
public final class TerminalApp implements App {

    private static final int LINES = 7;

    @Override public String id() { return "term"; }
    @Override public String title() { return "Terminal"; }
    @Override public String icon() { return "icons/terminal.png"; }

    @Override public void onOpen(ComputerPlugin.Session s) {
        s.termLines.clear();
        s.termLines.add("OpenOS Terminal -- type 'help'");
        s.termCwd = s.home;
    }

    @Override public void declareWindow(Ui.Builder b, ComputerPlugin.Session s) {
        b.window("term", "Terminal", "#0A44C3", "#4589EC").at(6, 6, 52, 56)
         .rect("", "#0C0E10F2").at(0, 0, 100, 100).inWindow("term");
        for (int i = 0; i < LINES; i++) {
            b.label("t_out" + i, i < s.termLines.size() ? s.termLines.get(i) : "")
             .at(4, 3 + i * 10, 92, 8).inWindow("term");
        }
        b.textField("t_cmd", "type a command...", "").at(4, 76, 72, 10).inWindow("term");
        b.button("t_run", "Run").at(78, 76, 18, 10).inWindow("term");
    }

    @Override public boolean onUi(ComputerPlugin.Session s, PlayerUiEvent e) {
        if ("text".equals(e.getAction()) && e.getElementId().equals("t_cmd")) {
            s.lastCmd = e.getValue();
            return true;
        }
        if (!"click".equals(e.getAction()) || !e.getElementId().equals("t_run")) {
            return false;
        }
        runCommand(s);
        return true;
    }

    // ---------------------------------------------------------- commands

    private void runCommand(ComputerPlugin.Session s) {
        String cmd = s.lastCmd.trim();
        if (!cmd.isEmpty()) {
            String[] parts = cmd.split("\\s+", 2);
            String arg = parts.length > 1 ? parts[1].trim() : "";
            switch (parts[0].toLowerCase()) {
                case "help":
                    push(s, "help about time echo clear exit");
                    push(s, "pwd ls cd cat mkdir rm write");
                    break;
                case "about": push(s, "OpenOS 1.1 -- files, start menu, apps"); break;
                case "time": push(s, ComputerPlugin.now()); break;
                case "echo": push(s, arg); break;
                case "clear": s.termLines.clear(); break;
                case "exit": {
                    s.os.closeApp(s, "term");
                    return;
                }
                case "pwd": push(s, Vfs.rel(s.home, s.termCwd)); break;
                case "ls": {
                    List<File> entries = Vfs.list(s.termCwd);
                    if (entries.isEmpty()) { push(s, "(empty)"); break; }
                    StringBuilder row = new StringBuilder();
                    int inRow = 0;
                    for (File f : entries) {
                        String cell = (f.isDirectory() ? "/" : "") + f.getName();
                        if (inRow == 3) { push(s, row.toString()); row.setLength(0); inRow = 0; }
                        if (inRow > 0) row.append("  ");
                        row.append(cell);
                        inRow++;
                    }
                    if (row.length() > 0) push(s, row.toString());
                    break;
                }
                case "cd": {
                    if (arg.isEmpty()) { s.termCwd = s.home; break; }
                    File f = Vfs.resolve(s.home, s.termCwd, arg);
                    if (f == null || !f.isDirectory()) { push(s, "no such dir: " + arg); break; }
                    s.termCwd = f;
                    break;
                }
                case "cat": {
                    File f = Vfs.resolve(s.home, s.termCwd, arg);
                    if (f == null || !f.isFile()) { push(s, "no such file: " + arg); break; }
                    List<String> lines = Vfs.head(f, LINES, 90);
                    if (lines == null) { push(s, "binary: " + f.getName()); break; }
                    if (lines.isEmpty()) push(s, "(empty)");
                    for (String line : lines) push(s, line);
                    break;
                }
                case "mkdir": {
                    if (arg.isEmpty() || arg.contains("/") || arg.contains("\\")) {
                        push(s, "usage: mkdir <name>"); break;
                    }
                    File f = Vfs.resolve(s.home, s.termCwd, arg);
                    if (f == null || !f.mkdir()) push(s, "mkdir failed: " + arg);
                    break;
                }
                case "rm": {
                    File f = Vfs.resolve(s.home, s.termCwd, arg);
                    if (f == null || f.equals(s.home)) { push(s, "rm failed: " + arg); break; }
                    String err = Vfs.delete(f);
                    if (err != null) push(s, err);
                    break;
                }
                case "write": {
                    String[] w = arg.split("\\s+", 2);
                    if (w.length < 2 || w[0].contains("/") || w[0].contains("\\")) {
                        push(s, "usage: write <file> <text>"); break;
                    }
                    File f = Vfs.resolve(s.home, s.termCwd, w[0]);
                    if (f == null || f.isDirectory()) { push(s, "write failed: " + w[0]); break; }
                    String err = Vfs.write(f, w[1]);
                    if (err != null) push(s, err);
                    break;
                }
                default: push(s, "unknown: " + parts[0]); break;
            }
        }
        // Repaint output lines in place; clear the input.
        for (int i = 0; i < LINES; i++) {
            s.player.updateUi("t_out" + i,
                    i < s.termLines.size() ? s.termLines.get(i) : "", null);
        }
        s.player.updateUi("t_cmd", null, "");
    }

    private static void push(ComputerPlugin.Session s, String line) {
        s.termLines.add(line);
        while (s.termLines.size() > LINES) s.termLines.remove(0);
    }
}
