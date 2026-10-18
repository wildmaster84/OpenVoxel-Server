package net.openvoxel.server.plugin.event;

/**
 * An event that handlers can veto. The bus skips remaining non-MONITOR
 * handlers marked ignoreCancelled once cancelled; MONITOR handlers always
 * see the final state and must not modify the event.
 */
public interface Cancellable {
    boolean isCancelled();
    void setCancelled(boolean cancelled);
}
