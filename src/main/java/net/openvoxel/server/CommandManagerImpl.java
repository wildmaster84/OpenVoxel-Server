package net.openvoxel.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.openvoxel.server.api.CommandManager;
import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.Plugin;

/** Server-internal CommandManager implementation. dispatch() is called by
 *  the chat handler; plugins only see {@link CommandManager}. */
public class CommandManagerImpl implements CommandManager {
    private static final class Command {
        final String label;
        final String description;
        final CommandExecutor executor;
        /** Plugin that owns it; null for server built-ins. */
        final Plugin owner;

        Command(String label, String description, CommandExecutor executor, Plugin owner) {
            this.label = label;
            this.description = description;
            this.executor = executor;
            this.owner = owner;
        }
    }

    private final Map<String, Command> commands = new LinkedHashMap<>();

    /** Server built-in registration (no owning plugin). */
    @Override public void register(String label, String description, CommandExecutor executor) {
        register(label, description, executor, null);
    }

    /** Plugin command registration. Overriding an existing label logs a
     *  warning and replaces it — last registration wins. */
    @Override public synchronized void register(String label, String description,
                                      CommandExecutor executor, Plugin owner) {
        String key = label.toLowerCase();
        Command prev = commands.get(key);
        if (prev != null) {
            System.out.println("[commands] /" + key + " overridden by "
                    + (owner != null ? owner.getName() : "server")
                    + (prev.owner != null ? " (was " + prev.owner.getName() + ")" : " (was built-in)"));
        }
        commands.put(key, new Command(key, description, executor, owner));
    }

    /** Drops every command a plugin owns (on disable). */
    @Override public synchronized void unregisterAll(Plugin plugin) {
        commands.values().removeIf(c -> c.owner == plugin);
    }

    /**
     * Routes a "/..." chat line. Returns true if the line was a command
     * (known or not) and should NOT go to chat.
     */
    public boolean dispatch(Player sender, String line) {
        if (!line.startsWith("/")) return false;
        String body = line.substring(1).trim();
        if (body.isEmpty()) return true;
        String[] parts = body.split("\\s+");
        Command cmd;
        synchronized (this) { cmd = commands.get(parts[0].toLowerCase()); }
        if (cmd == null) {
            sender.sendMessage("Unknown command: /" + parts[0]);
            return true;
        }
        String[] args = new String[parts.length - 1];
        System.arraycopy(parts, 1, args, 0, args.length);
        try {
            cmd.executor.execute(sender, args);
        } catch (Throwable t) {
            System.out.println("[commands] /" + cmd.label + " threw:");
            t.printStackTrace();
            sender.sendMessage("Command failed (see server log).");
        }
        return true;
    }

    /** Registered commands, registration order. For /help-style listings. */
    @Override public synchronized List<String> describeAll() {
        List<String> out = new ArrayList<>();
        for (Command c : commands.values()) {
            out.add("/" + c.label + (c.description.isEmpty() ? "" : " - " + c.description));
        }
        return out;
    }
}
