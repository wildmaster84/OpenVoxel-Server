package net.openvoxel.server.plugin;

/**
 * Per-plugin logger that prefixes every line with the plugin name, so a
 * busy server log stays attributable. Obtain via {@link Plugin#getLogger()}.
 */
public final class PluginLogger {
    private final String prefix;

    PluginLogger(String pluginName) {
        this.prefix = "[" + pluginName + "] ";
    }

    public void info(String message) {
        System.out.println(prefix + message);
    }

    public void warning(String message) {
        System.out.println(prefix + "WARNING: " + message);
    }

    public void severe(String message) {
        System.err.println(prefix + "SEVERE: " + message);
    }

    public void severe(String message, Throwable t) {
        severe(message);
        t.printStackTrace();
    }
}
