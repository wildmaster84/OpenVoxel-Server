package computer;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The per-player virtual filesystem: real files under the plugin's data
 * folder (<code>OpenOS/home/&lt;player&gt;</code>). Both the file explorer
 * and the terminal operate on it. Every path is canonicalized and jailed
 * to the player's home — no traversal.
 */
public final class Vfs {
    private Vfs() {}

    /** The player's home directory (created on demand). */
    static File home(java.io.File dataFolder, String playerName) {
        File home = new File(dataFolder, "home" + File.separator
                + playerName.replaceAll("[^A-Za-z0-9_.-]", "_"));
        if (!home.exists()) home.mkdirs();
        return home;
    }

    /** Resolves {@code name} inside {@code cwd}, jailed to {@code home}.
     *  ".." climbs but never above home. @return null on escape or bad name. */
    static File resolve(File home, File cwd, String name) {
        if (name == null || name.isEmpty()) return null;
        File f = "..".equals(name) ? cwd.getParentFile() : new File(cwd, name);
        if (f == null) return null;
        try {
            String c = f.getCanonicalPath();
            if (!c.startsWith(home.getCanonicalPath() + File.separator)
                    && !c.equals(home.getCanonicalPath())) {
                return null;
            }
        } catch (IOException e) {
            return null;
        }
        return f;
    }

 /** Lists a directory: directories first, then alphabetical. */
    static List<File> list(File dir) {
        List<File> out = new ArrayList<>();
        File[] entries = dir.listFiles();
        if (entries == null) return out;
        for (File f : entries) out.add(f);
        out.sort((a, c) -> {
            if (a.isDirectory() != c.isDirectory()) return a.isDirectory() ? -1 : 1;
            return a.getName().toLowerCase().compareTo(c.getName().toLowerCase());
        });
        return out;
    }

    /** Display path relative to home ("/", "/docs", "/docs/a.txt"). */
    static String rel(File home, File f) {
        String h, p;
        try {
            h = home.getCanonicalPath();
            p = f.getCanonicalPath();
        } catch (IOException e) {
            return "/" + f.getName();
        }
        if (p.equals(h)) return "/";
        String r = p.substring(h.length()).replace('\\', '/');
        return r.startsWith("/") ? r : "/" + r;
    }

    /** First {@code n} lines of a text file, each capped to {@code w} chars.
     *  @return null when the file can't be read as text. */
    static List<String> head(File f, int n, int w) {
        if (f.length() > 64 * 1024) return null; // "binary: too large"
        List<String> out = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                if (out.size() >= n) break;
                out.add(line.length() > w ? line.substring(0, w - 1) + "…" : line);
            }
        } catch (IOException | RuntimeException e) {
            return null; // undecodable -> treat as binary
        }
        return out;
    }

    /** Writes a small text file. @return error message or null on success. */
    static String write(File f, String text) {
        try {
            Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
            return null;
        } catch (IOException e) {
            return "write failed: " + e.getMessage();
        }
    }

    /** Deletes a file or directory tree. @return error message or null. */
    static String delete(File f) {
        if (f.isDirectory()) {
            File[] entries = f.listFiles();
            if (entries != null) {
                for (File c : entries) {
                    String err = delete(c);
                    if (err != null) return err;
                }
            }
        }
        return f.delete() ? null : "delete failed: " + f.getName();
    }

    /** Recursive size of a file or directory (bounded). */
    static long size(File f) {
        if (f.isFile()) return f.length();
        long total = 0;
        File[] entries = f.listFiles();
        if (entries != null) {
            for (File c : entries) total += size(c);
        }
        return total;
    }
}
