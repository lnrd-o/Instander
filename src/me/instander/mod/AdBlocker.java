package me.instander.mod;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import lxshim._03bl;
import lxshim._04rn;
import lxshim._06AA;
import lxshim._06uU;
import lxshim._06uV;
import lxshim._07bs;
import lxshim._0DaZ;

/**
 * Blocks Instagram analytics/telemetry and ad requests at the Tigon layer,
 * plus client-side feed/reels sponsored item checks.
 */
public final class AdBlocker {
    private static final ExecutorService BLOCK_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final AtomicInteger NEXT_SYNTHETIC_REQ_ID = new AtomicInteger(900000);

    private AdBlocker() {}

    /**
     * Hooked from TigonServiceLayer.startRequestInternal(request, priority, callback).
     * Returns a non-null synthetic _0DaZ cancel token when intercepted, or null to allow normal traffic.
     */
    public static _0DaZ maybeInterceptRequest(_06uU request, _06uV callback) {
        UnfollowerTracker.captureRequestAuth(request);
        if (request == null || request.A09 == null) return null;
        String uri = request.A09.toString();
        if (uri == null || uri.isEmpty()) return null;

        boolean blockGhost = GhostMode.shouldBlockUri(uri);
        boolean blockAnalytics = ModConfig.isBlockAnalytics() && isAnalyticsUri(uri);
        boolean blockAdReq = ModConfig.isBlockAds() && isAdRequestUri(uri);

        if (!blockGhost && !blockAnalytics && !blockAdReq) {
            return null;
        }

        final String responseJson = isTimelineOrFeedListUri(uri)
                ? "{\"items\":[],\"num_results\":0,\"more_available\":false,\"status\":\"ok\"}"
                : "{\"status\":\"ok\"}";

        BlockedRequestToken token = new BlockedRequestToken(NEXT_SYNTHETIC_REQ_ID.incrementAndGet());
        if (callback != null) {
            BLOCK_EXECUTOR.execute(() -> {
                if (token.isCancelled()) return;
                try {
                    _06AA ok = new _06AA("OK", Collections.emptyList(), 200, token.getRequestId());
                    callback.A00(ok, request);
                    byte[] data = responseJson.getBytes(StandardCharsets.UTF_8);
                    callback.A06(request, ByteBuffer.wrap(data));
                    callback.A03(request);
                } catch (Throwable ignored) {
                    try {
                        callback.A05(request, new IOException("Blocked by Instander"));
                    } catch (Throwable ignored2) {}
                }
            });
        }
        return token;
    }

    /**
     * Hooked for Home Feed adapter/repository list checks on LX/07bs items.
     */
    public static boolean isFeedItemBlockedAd(_07bs item) {
        if (!ModConfig.isBlockAds() || item == null) return false;
        _04rn type = item.A0w;
        if (type == null) {
            try {
                type = item.A08();
            } catch (Throwable ignored) {}
        }
        if (type != null) {
            if (type == _04rn.A04 || type == _04rn.A0M || type == _04rn.A0t || type == _04rn.A0W) {
                return true;
            }
        }
        return Boolean.TRUE.equals(item.A19);
    }

    private static boolean isAnalyticsUri(String uri) {
        return uri.contains("/logging_client_events")
                || uri.contains("graph.instagram.com/logging")
                || uri.contains("/api/v1/ads/log")
                || uri.contains("/qpl_")
                || uri.contains("falco")
                || uri.contains("analytics");
    }

    private static boolean isAdRequestUri(String uri) {
        return uri.contains("/api/v1/ads/graphql")
                || uri.contains("feed/injected_reels_media")
                || uri.contains("/ads/async_ads")
                || uri.contains("/api/v1/ads/");
    }

    private static boolean isTimelineOrFeedListUri(String uri) {
        return uri.contains("injected_reels_media")
                || uri.contains("/ads/graphql")
                || uri.contains("async_ads");
    }

    private static final class BlockedRequestToken implements _0DaZ {
        private final int requestId;
        private volatile boolean cancelled;

        BlockedRequestToken(int requestId) {
            this.requestId = requestId;
        }

        @Override
        public void HyY(_03bl priority) {}

        @Override
        public void cancel() {
            cancelled = true;
        }

        @Override
        public int getRequestId() {
            return requestId;
        }

        boolean isCancelled() {
            return cancelled;
        }
    }
}
