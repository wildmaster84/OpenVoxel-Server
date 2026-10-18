package net.openvoxel.server.plugin.event;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a Listener method as an event handler. The method must be public
 * and take exactly one parameter: a subclass of Event.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface EventHandler {
    EventPriority priority() default EventPriority.NORMAL;

    /** Skip this handler when the event has already been cancelled. */
    boolean ignoreCancelled() default false;
}
