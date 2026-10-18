package net.openvoxel.server.plugin.event;

/**
 * Base of every server event. Events are plain objects created by the
 * server and dispatched through the event bus to every Listener method
 * annotated @EventHandler whose parameter type is this event's class OR a
 * superclass of it.
 */
public abstract class Event {

    /** Simple class name, for logging. */
    public String getEventName() {
        return getClass().getSimpleName();
    }
}
