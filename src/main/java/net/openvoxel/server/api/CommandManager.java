package net.openvoxel.server.api;

import java.util.List;

/**
 * Server command registry. Chat messages starting with "/" are routed here
 * instead of to chat. Plugins register with register(label, description,
 * executor); registering an existing label overrides it (a warning is
 * logged) — this is how plugins replace built-ins.
 *
 * <p>Executors run on the sender's connection thread: keep them fast.
 */
public interface CommandManager {
    @FunctionalInterface
    interface CommandExecutor {
        /** @param sender the player who ran the command
         *  @param args whitespace-split arguments after the label */
        void execute(Player sender, String[] args);
    }

    /** Server built-in registration (no owning plugin). */
    void register(String label, String description, CommandExecutor executor);

    /** Plugin command registration. Overriding an existing label logs a
     *  warning and replaces it — last registration wins. */
    void register(String label, String description,
                  CommandExecutor executor, Plugin owner);

    /** Drops every command a plugin owns (on disable). */
    void unregisterAll(Plugin plugin);

    /** Registered commands, registration order. For /help-style listings. */
    List<String> describeAll();
}
