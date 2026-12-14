package net.openvoxel.server.api.event.player;

import net.openvoxel.server.api.event.Cancellable;
import net.openvoxel.server.api.event.Event;

/**
 * Earliest login gate: fires during PRE-LOGIN, right after the HELLO is
 * parsed and the version checked — BEFORE the session token is verified,
 * before a Player exists, before any world state is touched.
 *
 * The player has not been placed or processed by the server at this
 * point, so no Player object can be passed (it would be null) — handlers
 * get only the connection's identity data: username, uuid, ip.
 *
 * This is the ban-plugin hook: cancel to reject the connection before
 * the server spends an auth round-trip or creates anything for the
 * player. The kick reason is what the client sees.
 */
public class PrePlayerLoginEvent extends Event implements Cancellable {
    private final String username;
    private final String uuid;
    private final String ip;
    private boolean cancelled;
    private String kickReason = "rejected by server";

    public PrePlayerLoginEvent(String username, String uuid, String ip) {
        this.username = username;
        this.uuid = uuid;
        this.ip = ip;
    }

    /** Claimed username from the HELLO (unverified at this stage). */
    public String getUsername() { return username; }

    /** Claimed uuid from the HELLO (unverified at this stage). */
    public String getUuid() { return uuid; }

    /** Remote address the connection came from. */
    public String getIp() { return ip; }

    /** Shown to the client when cancelled. */
    public String getKickReason() { return kickReason; }
    public void setKickReason(String reason) {
        if (reason != null && !reason.isEmpty()) this.kickReason = reason;
    }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
