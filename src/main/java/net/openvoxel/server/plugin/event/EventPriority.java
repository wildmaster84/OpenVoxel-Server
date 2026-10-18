package net.openvoxel.server.plugin.event;

/**
 * Handler ordering. Lower runs first; MONITOR runs last and observes the
 * final outcome (including cancellation) without changing it.
 */
public enum EventPriority {
    LOWEST,
    LOW,
    NORMAL,
    HIGH,
    HIGHEST,
    MONITOR
}
