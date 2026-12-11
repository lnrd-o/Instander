package me.instander.mod;

/**
 * Ghost Mode gates for Story Seen, DM Read Receipts, Typing Status, and Live Viewer Heartbeats.
 */
public final class GhostMode {
    // Bypass passive DM read-receipt blocking when the user explicitly taps "Mark as Read"
    private static final ThreadLocal<Integer> EXPLICIT_MARK_READ_DEPTH = ThreadLocal.withInitial(() -> 0);

    private GhostMode() {}

    public static boolean shouldBlockStorySeen() {
        return ModConfig.isGhostStorySeen();
    }

    public static boolean shouldBlockDmSeen() {
        Integer depth = EXPLICIT_MARK_READ_DEPTH.get();
        if (depth != null && depth > 0) {
            return false;
        }
        return ModConfig.isGhostDmSeen();
    }

    public static boolean shouldBlockTyping() {
        return ModConfig.isGhostTyping();
    }

    public static boolean shouldBlockLiveHeartbeat() {
        return ModConfig.isGhostLive();
    }

    public static void beginExplicitMarkRead() {
        Integer cur = EXPLICIT_MARK_READ_DEPTH.get();
        EXPLICIT_MARK_READ_DEPTH.set((cur == null ? 0 : cur) + 1);
    }

    public static void endExplicitMarkRead() {
        Integer cur = EXPLICIT_MARK_READ_DEPTH.get();
        EXPLICIT_MARK_READ_DEPTH.set(Math.max(0, (cur == null ? 0 : cur) - 1));
    }

    /**
     * Checks Tigon URL path in case a secondary code path dispatches a ghost-protected endpoint.
     */
    public static boolean shouldBlockUri(String uri) {
        if (uri == null || uri.isEmpty()) return false;
        if (shouldBlockStorySeen() && uri.contains("media/seen")) {
            return true;
        }
        if (shouldBlockLiveHeartbeat() && uri.contains("heartbeat_and_get_viewer_count")) {
            return true;
        }
        if (shouldBlockTyping() && uri.contains("indicate_activity")) {
            return true;
        }
        return false;
    }
}
