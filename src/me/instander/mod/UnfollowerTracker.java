package me.instander.mod;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import lxshim._03cf;
import lxshim._06AA;
import lxshim._06uU;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Captures active session auth headers from Tigon, passively extracts followers and relationship
 * payloads while browsing Instagram, syncs followers across launches/reopens, diffs snapshots
 * to detect and notify unfollowers, and provides the "Who Stopped Following Me" + Followers UI.
 */
public final class UnfollowerTracker {
    private static final String TAG = "Instander";
    private static final String PREFS_NAME = "instander_unfollower_store";
    private static final String KEY_LAST_ACTIVE_UID = "last_active_uid";
    private static final String UNFOLLOWER_CHANNEL_ID = "instander_unfollowers";
    private static final int UNFOLLOWER_NOTIF_ID = 49100;
    private static final int MAX_CAPTURE_BYTES = 2 * 1024 * 1024;
    private static final long REOPEN_CHECK_MIN_INTERVAL_MS = 90_000L;
    private static final Pattern DS_USER_COOKIE_PATTERN = Pattern.compile("(?:^|;\\s*)ds_user_id=([0-9]+)");
    private static final Pattern FOLLOWERS_PATH_UID_PATTERN = Pattern.compile("/friendships/([0-9]+)/followers/?");
    private static final Pattern SHOW_PATH_UID_PATTERN = Pattern.compile("/friendships/show/([0-9]+)/?");
    private static final Pattern USERS_INFO_UID_PATTERN = Pattern.compile("/users/([0-9]+)/info/?");
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    // lower-case name -> [originalName, value]
    private static final ConcurrentHashMap<String, String[]> sHeaderStore = new ConcurrentHashMap<>();
    private static volatile String sActiveUserId = "";
    private static volatile String sLastApiStatus = "";
    private static volatile long sLastSyncAttemptMs = 0L;
    private static final AtomicBoolean sAuthLogged = new AtomicBoolean(false);
    private static final AtomicBoolean sAutoCheckStarted = new AtomicBoolean(false);
    private static final AtomicBoolean sCheckInProgress = new AtomicBoolean(false);

    private static final ConcurrentHashMap<String, Boolean> sFollowsViewerCache = new ConcurrentHashMap<>();
    private static final Set<String> sFollowsFetchInFlight = Collections.synchronizedSet(new HashSet<>());
    private static final ConcurrentHashMap<Integer, ResponseCapture> sCaptures = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Integer, Integer> sReqPrimaryDispatcher = new ConcurrentHashMap<>();

    // Tracks a full in-app passive scroll of the user's own followers list
    private static final Object PASSIVE_LOCK = new Object();
    private static String sPassiveUid = "";
    private static boolean sPassiveStartedFromFirstPage = false;
    private static final Map<String, String> sPassiveFullPass = new LinkedHashMap<>();

    private enum CaptureKind {
        FOLLOWERS,
        RELATIONSHIP,
        GRAPHQL
    }

    private static final class ResponseCapture {
        final int reqId;
        final String url;
        final CaptureKind kind;
        final boolean gzip;
        final ByteArrayOutputStream baos = new ByteArrayOutputStream(8192);
        boolean overflowed;

        ResponseCapture(int reqId, String url, CaptureKind kind, boolean gzip) {
            this.reqId = reqId;
            this.url = url;
            this.kind = kind;
            this.gzip = gzip;
        }
    }

    public interface FollowStatusCallback {
        void onResult(Boolean followsViewer);
    }

    public interface ReportCallback {
        void onFinished(String summary, boolean error);
    }

    private UnfollowerTracker() {}

    public static boolean isSelfUser(String targetUid) {
        if (targetUid == null || targetUid.isEmpty()) return false;
        String active = resolveEffectiveUserId();
        return active != null && !active.isEmpty() && active.equals(targetUid);
    }

    /**
     * Called from TigonServiceLayer.setupHeaders(_06uU) tail (populates User-Agent, X-IG-App-ID, etc.).
     */
    public static void captureRequestAuth(_06uU request) {
        if (request == null || request.A09 == null) return;
        String host = request.A09.getHost();
        if (host == null || !host.endsWith("instagram.com")) return;
        List<_03cf> rawHeaders = request.A0A;
        if (rawHeaders == null || rawHeaders.isEmpty()) return;

        try {
            List<_03cf> snapshot = new ArrayList<>(rawHeaders);
            for (_03cf h : snapshot) {
                if (h == null || h.A00 == null || h.A01 == null) continue;
                putHeaderIfUseful(h.A00, h.A01);
            }
        } catch (Throwable ignored) {
            return;
        }
        onHeadersUpdated();
    }

    /**
     * Called right before IGTigonAuthHandler.getAllHeaders(url) returns the auth header map
     * containing Authorization (Bearer IGT:2:...), X-MID, and IG-U-* session headers.
     */
    public static void captureAuthHeaders(String url, Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) return;
        try {
            if (url != null && !url.contains("instagram.com")) return;
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    putHeaderIfUseful(e.getKey(), e.getValue());
                }
            }
        } catch (Throwable ignored) {
            return;
        }
        onHeadersUpdated();
    }

    private static void putHeaderIfUseful(String name, String value) {
        if (name == null || value == null || value.isEmpty()) return;
        String lower = name.toLowerCase(Locale.US);
        if (isUsefulApiHeader(lower)) {
            sHeaderStore.put(lower, new String[]{name, value});
        }
    }

    private static void onHeadersUpdated() {
        String[] authEntry = sHeaderStore.get("authorization");
        String[] cookieEntry = sHeaderStore.get("cookie");
        String[] uidHeaderEntry = sHeaderStore.get("ig-u-ds-user-id");

        String auth = authEntry != null ? authEntry[1] : null;
        String cookie = cookieEntry != null ? cookieEntry[1] : null;
        String directUid = uidHeaderEntry != null ? uidHeaderEntry[1] : null;

        boolean hasSession = (auth != null && !auth.isEmpty())
                || (cookie != null && cookie.contains("sessionid="));
        if (!hasSession) return;

        String uid = extractUserIdFromHeaders(auth, cookie, directUid);
        if (uid == null || uid.isEmpty()) return;

        String prevUid = sActiveUserId;
        sActiveUserId = uid;
        persistLastActiveUid(uid);

        if (sAuthLogged.compareAndSet(false, true) || !uid.equals(prevUid)) {
            Log.i(TAG, "UnfollowerTracker: session ready uid=" + uid + " headers=" + sHeaderStore.keySet());
        }

        if (!uid.equals(prevUid)) {
            sAutoCheckStarted.set(false);
        }

        if (ModConfig.isTrackUnfollowersEnabled() && sAutoCheckStarted.compareAndSet(false, true)) {
            scheduleAutoCheck(3200L);
        }
    }

    public static void onAppForegrounded() {
        if (!ModConfig.isTrackUnfollowersEnabled()) return;
        String uid = resolveEffectiveUserId();
        if (uid == null || uid.isEmpty() || !hasUsableAuthHeaders()) return;
        long now = System.currentTimeMillis();
        if (now - sLastSyncAttemptMs >= REOPEN_CHECK_MIN_INTERVAL_MS) {
            Log.i(TAG, "UnfollowerTracker: app reopened -> scheduling auto unfollower check");
            scheduleAutoCheck(2000L);
        }
    }

    private static boolean isUsefulApiHeader(String lowerName) {
        return "authorization".equals(lowerName)
                || "user-agent".equals(lowerName)
                || "x-ig-app-id".equals(lowerName)
                || "x-ig-www-claim".equals(lowerName)
                || "x-ig-device-id".equals(lowerName)
                || "x-ig-android-id".equals(lowerName)
                || "x-mid".equals(lowerName)
                || "cookie".equals(lowerName)
                || "accept-language".equals(lowerName)
                || lowerName.startsWith("ig-u-");
    }

    private static String extractUserIdFromHeaders(String auth, String cookie, String directUid) {
        if (auth != null && auth.startsWith("Bearer IGT:2:")) {
            try {
                String b64 = auth.substring("Bearer IGT:2:".length()).trim();
                byte[] decoded = Base64.decode(b64, Base64.DEFAULT);
                JSONObject obj = new JSONObject(new String(decoded, StandardCharsets.UTF_8));
                String uid = obj.optString("ds_user_id", "");
                if (!uid.isEmpty()) return uid;
            } catch (Throwable ignored) {}
        }
        if (directUid != null && directUid.matches("[0-9]+")) {
            return directUid;
        }
        if (cookie != null) {
            Matcher m = DS_USER_COOKIE_PATTERN.matcher(cookie);
            if (m.find()) return m.group(1);
        }
        return null;
    }

    private static boolean hasUsableAuthHeaders() {
        String[] auth = sHeaderStore.get("authorization");
        String[] cookie = sHeaderStore.get("cookie");
        return (auth != null && auth[1] != null && !auth[1].isEmpty())
                || (cookie != null && cookie[1] != null && cookie[1].contains("sessionid="));
    }

    private static Map<String, String> snapshotHeaders() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String[] pair : sHeaderStore.values()) {
            if (pair != null && pair.length == 2) {
                out.put(pair[0], pair[1]);
            }
        }
        if (!sHeaderStore.containsKey("x-ig-app-id")) {
            out.put("X-IG-App-ID", "567067343352427");
        }
        if (!sHeaderStore.containsKey("user-agent")) {
            out.put("User-Agent", "Instagram 458.0.0.58.163 Android (35/15; 420dpi; 1080x2340; motorola; motorola edge; racer; qcom; en_US; 386421837)");
        }
        return out;
    }

    private static void scheduleAutoCheck(final long delayMs) {
        EXEC.execute(() -> {
            try {
                Thread.sleep(delayMs);
                runFollowerDiffCheck(false, null);
            } catch (Throwable t) {
                Log.w(TAG, "Auto unfollower check failed", t);
            }
        });
    }

    // ==================== Passive Response Sniffing (LX/06uV) ====================

    public static void onResponseStarted(Object dispatcher, _06AA response, _06uU request) {
        try {
            if (dispatcher == null || response == null || request == null || request.A09 == null) return;
            if (response.A01 < 200 || response.A01 >= 300) return;

            URI uri = request.A09;
            String host = uri.getHost();
            if (host == null || !host.endsWith("instagram.com")) return;

            String path = uri.getPath();
            if (path == null) return;

            CaptureKind kind = classifyPath(path);
            if (kind == null) return;

            int dispId = System.identityHashCode(dispatcher);
            int reqId = System.identityHashCode(request);
            // InFlightRequest (LX/06zW) forwards the same _06uU request to secondary LX/06uV waiters;
            // only let the first dispatcher own this request so chunks are never double-appended.
            Integer existingOwner = sReqPrimaryDispatcher.putIfAbsent(reqId, dispId);
            if (existingOwner != null && existingOwner.intValue() != dispId) {
                return;
            }

            if (sCaptures.size() > 32) {
                sCaptures.clear();
                sReqPrimaryDispatcher.clear();
                sReqPrimaryDispatcher.put(reqId, dispId);
            }
            boolean gzip = isGzipEncoded(response.A03);
            sCaptures.put(dispId, new ResponseCapture(reqId, uri.toString(), kind, gzip));
        } catch (Throwable ignored) {}
    }

    private static CaptureKind classifyPath(String path) {
        if (path.contains("/friendships/") && path.contains("/followers")) {
            return CaptureKind.FOLLOWERS;
        }
        if (path.contains("/friendships/show") || (path.contains("/users/") && path.endsWith("/info/"))) {
            return CaptureKind.RELATIONSHIP;
        }
        if (path.contains("/graphql")) {
            return CaptureKind.GRAPHQL;
        }
        return null;
    }

    private static boolean isGzipEncoded(List<Object> headers) {
        if (headers == null) return false;
        for (Object obj : headers) {
            if (!(obj instanceof _03cf)) continue;
            _03cf h = (_03cf) obj;
            if (h.A00 != null && h.A01 != null && "content-encoding".equalsIgnoreCase(h.A00)) {
                if (h.A01.toLowerCase(Locale.US).contains("gzip")) return true;
            }
        }
        return false;
    }

    public static void onResponseBody(Object dispatcher, _06uU request, ByteBuffer chunk) {
        if (dispatcher == null || chunk == null || sCaptures.isEmpty()) return;
        ResponseCapture cap = sCaptures.get(System.identityHashCode(dispatcher));
        if (cap == null || cap.overflowed) return;
        try {
            ByteBuffer ro = chunk.asReadOnlyBuffer();
            int avail = ro.remaining();
            if (avail <= 0) return;
            if (cap.baos.size() + avail > MAX_CAPTURE_BYTES) {
                cap.overflowed = true;
                return;
            }
            byte[] buf = new byte[avail];
            ro.get(buf);
            synchronized (cap) {
                cap.baos.write(buf);
            }
        } catch (Throwable ignored) {}
    }

    public static void onResponseError(Object dispatcher, _06uU request) {
        if (dispatcher == null) return;
        int dispId = System.identityHashCode(dispatcher);
        ResponseCapture cap = sCaptures.remove(dispId);
        if (cap != null) {
            sReqPrimaryDispatcher.remove(cap.reqId, dispId);
        } else if (request != null) {
            sReqPrimaryDispatcher.remove(System.identityHashCode(request), dispId);
        }
    }

    public static void onResponseComplete(Object dispatcher, _06uU request) {
        if (dispatcher == null) return;
        int dispId = System.identityHashCode(dispatcher);
        final ResponseCapture cap = sCaptures.remove(dispId);
        if (cap != null) {
            sReqPrimaryDispatcher.remove(cap.reqId, dispId);
        } else if (request != null) {
            sReqPrimaryDispatcher.remove(System.identityHashCode(request), dispId);
        }
        if (cap == null || cap.overflowed || cap.baos.size() == 0) return;

        final byte[] rawBytes;
        synchronized (cap) {
            rawBytes = cap.baos.toByteArray();
        }
        EXEC.execute(() -> processCapturedResponse(cap.url, cap.kind, cap.gzip, rawBytes));
    }

    private static void processCapturedResponse(String urlStr, CaptureKind kind, boolean gzipHeader, byte[] raw) {
        try {
            String text = decodeResponseText(raw, gzipHeader);
            if (text == null || text.isEmpty()) return;
            if (text.startsWith("for (;;);")) {
                text = text.substring("for (;;);".length());
            }
            text = text.trim();
            if (!text.startsWith("{") && !text.startsWith("[")) return;

            if (kind == CaptureKind.GRAPHQL) {
                boolean relevant = text.contains("\"followed_by\"")
                        || text.contains("\"friendship_status\"")
                        || text.contains("FriendshipsFollowers")
                        || text.contains("friendships__followers")
                        || text.contains("\"followers\"");
                if (!relevant) return;
            }

            JSONObject json = text.startsWith("{") ? new JSONObject(text) : null;
            if (json == null) return;

            if (kind == CaptureKind.FOLLOWERS) {
                handlePassiveFollowersPayload(urlStr, json);
            } else if (kind == CaptureKind.RELATIONSHIP) {
                handlePassiveRelationshipPayload(urlStr, json);
            } else if (kind == CaptureKind.GRAPHQL) {
                handlePassiveGraphqlPayload(urlStr, json);
            }
        } catch (Throwable t) {
            Log.d(TAG, "Passive parse skipped for " + urlStr + ": " + t.getMessage());
        }
    }

    private static String decodeResponseText(byte[] raw, boolean gzipHeader) {
        if (raw == null || raw.length == 0) return "";
        boolean isGzipMagic = raw.length >= 2 && (raw[0] & 0xFF) == 0x1F && (raw[1] & 0xFF) == 0x8B;
        if (gzipHeader || isGzipMagic) {
            try (GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(raw));
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = gis.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_CAPTURE_BYTES * 3) break;
                }
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            } catch (Throwable ignored) {
                return null;
            }
        }
        return new String(raw, StandardCharsets.UTF_8);
    }

    private static void handlePassiveFollowersPayload(String urlStr, JSONObject json) {
        Uri uri = Uri.parse(urlStr);
        String path = uri.getPath();
        if (path == null) return;
        Matcher m = FOLLOWERS_PATH_UID_PATTERN.matcher(path);
        if (!m.find()) return;
        String pathUid = m.group(1);

        String activeUid = resolveEffectiveUserId();
        if (activeUid == null || activeUid.isEmpty()) {
            activeUid = pathUid;
        }
        if (!pathUid.equals(activeUid)) {
            // Someone else's followers list; do not pollute our own snapshot
            return;
        }

        JSONArray users = json.optJSONArray("users");
        if (users == null) return;

        Map<String, String> batch = new LinkedHashMap<>();
        for (int i = 0; i < users.length(); i++) {
            JSONObject u = users.optJSONObject(i);
            if (u == null) continue;
            String pk = extractPk(u);
            String uname = u.optString("username", "");
            String full = u.optString("full_name", "");
            if (!pk.isEmpty() && !uname.isEmpty()) {
                batch.put(pk, uname + "|" + full.replace("|", " "));
                sFollowsViewerCache.put(pk, Boolean.TRUE);
            }
        }
        if (batch.isEmpty()) return;

        mergeIntoLiveFollowers(activeUid, batch);
        String reqMaxId = uri.getQueryParameter("max_id");
        String nextMaxId = json.optString("next_max_id", "");
        boolean hasMore = json.optBoolean("big_list", false)
                || (!nextMaxId.isEmpty() && !"null".equals(nextMaxId));

        Log.i(TAG, "UnfollowerTracker: passively extracted " + batch.size() + " followers (uid=" + activeUid + ", hasMore=" + hasMore + ")");

        Map<String, String> completedPass = null;
        synchronized (PASSIVE_LOCK) {
            if (!activeUid.equals(sPassiveUid)) {
                sPassiveUid = activeUid;
                sPassiveStartedFromFirstPage = false;
                sPassiveFullPass.clear();
            }
            if (reqMaxId == null || reqMaxId.isEmpty()) {
                sPassiveStartedFromFirstPage = true;
                sPassiveFullPass.clear();
            }
            if (sPassiveStartedFromFirstPage) {
                sPassiveFullPass.putAll(batch);
                if (!hasMore && !sPassiveFullPass.isEmpty()) {
                    completedPass = new LinkedHashMap<>(sPassiveFullPass);
                    sPassiveStartedFromFirstPage = false;
                    sPassiveFullPass.clear();
                }
            }
        }

        if (completedPass != null && ModConfig.isTrackUnfollowersEnabled()) {
            reconcileAndDiff(activeUid, completedPass, true, null);
        }
    }

    private static void handlePassiveRelationshipPayload(String urlStr, JSONObject json) {
        Uri uri = Uri.parse(urlStr);
        String path = uri.getPath();
        if (path == null) return;

        if (json.has("followed_by")) {
            Matcher m = SHOW_PATH_UID_PATTERN.matcher(path);
            if (m.find()) {
                sFollowsViewerCache.put(m.group(1), json.optBoolean("followed_by"));
                return;
            }
        }

        JSONObject statuses = json.optJSONObject("friendship_statuses");
        if (statuses != null) {
            Iterator<String> it = statuses.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject st = statuses.optJSONObject(k);
                if (st != null && st.has("followed_by")) {
                    sFollowsViewerCache.put(k, st.optBoolean("followed_by"));
                }
            }
        }

        JSONObject userObj = json.optJSONObject("user");
        if (userObj != null) {
            String pk = extractPk(userObj);
            if (pk.isEmpty()) {
                Matcher m = USERS_INFO_UID_PATTERN.matcher(path);
                if (m.find()) pk = m.group(1);
            }
            JSONObject fs = userObj.optJSONObject("friendship_status");
            if (!pk.isEmpty() && fs != null && fs.has("followed_by")) {
                sFollowsViewerCache.put(pk, fs.optBoolean("followed_by"));
            } else if (!pk.isEmpty() && userObj.has("followed_by")) {
                sFollowsViewerCache.put(pk, userObj.optBoolean("followed_by"));
            }
        }
    }

    private static void handlePassiveGraphqlPayload(String urlStr, JSONObject root) {
        Map<String, Boolean> rels = new LinkedHashMap<>();
        scanGraphqlObject(root, rels, 0);
        if (!rels.isEmpty()) {
            sFollowsViewerCache.putAll(rels);
            Log.d(TAG, "UnfollowerTracker: cached " + rels.size() + " followed_by state(s) from GraphQL");
        }
        String activeUid = resolveEffectiveUserId();
        JSONObject data = root.optJSONObject("data");
        if (data != null && activeUid != null && !activeUid.isEmpty()) {
            JSONObject gFollowers = data.optJSONObject("xdt_api__v1__friendships__followers");
            if (gFollowers != null) {
                JSONArray users = gFollowers.optJSONArray("users");
                if (users != null && users.length() > 0) {
                    Map<String, String> batch = new LinkedHashMap<>();
                    for (int i = 0; i < users.length(); i++) {
                        JSONObject u = users.optJSONObject(i);
                        if (u == null) continue;
                        String pk = extractPk(u);
                        String uname = u.optString("username", "");
                        String full = u.optString("full_name", "");
                        if (!pk.isEmpty() && !uname.isEmpty()) {
                            batch.put(pk, uname + "|" + full.replace("|", " "));
                            sFollowsViewerCache.put(pk, Boolean.TRUE);
                        }
                    }
                    if (!batch.isEmpty()) {
                        mergeIntoLiveFollowers(activeUid, batch);
                        Log.i(TAG, "UnfollowerTracker: passively extracted " + batch.size() + " followers via GraphQL (uid=" + activeUid + ")");
                    }
                }
            }
        }
    }

    private static void scanGraphqlObject(Object node, Map<String, Boolean> rels, int depth) {
        if (node == null || depth > 10) return;
        if (node instanceof JSONObject) {
            JSONObject obj = (JSONObject) node;
            String pk = extractPk(obj);
            if (!pk.isEmpty()) {
                if (obj.has("followed_by") && obj.opt("followed_by") instanceof Boolean) {
                    rels.put(pk, obj.optBoolean("followed_by"));
                } else {
                    JSONObject fs = obj.optJSONObject("friendship_status");
                    if (fs != null && fs.has("followed_by") && fs.opt("followed_by") instanceof Boolean) {
                        rels.put(pk, fs.optBoolean("followed_by"));
                    }
                }
            }
            Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                Object child = obj.opt(it.next());
                if (child instanceof JSONObject || child instanceof JSONArray) {
                    scanGraphqlObject(child, rels, depth + 1);
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray arr = (JSONArray) node;
            for (int i = 0; i < arr.length(); i++) {
                Object child = arr.opt(i);
                if (child instanceof JSONObject || child instanceof JSONArray) {
                    scanGraphqlObject(child, rels, depth + 1);
                }
            }
        }
    }

    private static String extractPk(JSONObject u) {
        String pk = u.optString("pk_id", "");
        if (pk.isEmpty()) pk = u.optString("pk", "");
        if (pk.isEmpty()) pk = u.optString("id", "");
        return pk;
    }

    // ==================== Active API Lookup & Sync ====================

    public static Boolean getCachedFollowsViewer(String targetUid) {
        if (targetUid == null || targetUid.isEmpty()) return null;
        Boolean cached = sFollowsViewerCache.get(targetUid);
        if (cached != null) return cached;

        // Also check our own persisted live/baseline follower snapshots!
        String uid = resolveEffectiveUserId();
        if (uid != null && !uid.isEmpty()) {
            SharedPreferences sp = getStorePrefs();
            if (sp != null) {
                try {
                    String liveRaw = sp.getString("live_snap_" + uid, "");
                    if (liveRaw != null && !liveRaw.isEmpty()) {
                        JSONObject o = new JSONObject(liveRaw);
                        if (o.has(targetUid)) {
                            sFollowsViewerCache.put(targetUid, Boolean.TRUE);
                            return Boolean.TRUE;
                        }
                    }
                    String snapRaw = sp.getString("snap_" + uid, "");
                    if (snapRaw != null && !snapRaw.isEmpty()) {
                        JSONObject o = new JSONObject(snapRaw);
                        if (o.has(targetUid)) {
                            sFollowsViewerCache.put(targetUid, Boolean.TRUE);
                            return Boolean.TRUE;
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }
        return null;
    }

    public static void fetchFollowsViewer(final String targetUid, final FollowStatusCallback cb) {
        if (targetUid == null || targetUid.isEmpty()) return;
        Boolean cached = getCachedFollowsViewer(targetUid);
        if (cached != null) {
            if (cb != null) ModApp.runOnMain(() -> cb.onResult(cached));
            return;
        }
        if (!hasUsableAuthHeaders()) {
            Log.d(TAG, "UnfollowerTracker.fetchFollowsViewer: auth headers not captured yet");
            return;
        }
        if (!sFollowsFetchInFlight.add(targetUid)) return;

        EXEC.execute(() -> {
            try {
                String body = apiGet("https://i.instagram.com/api/v1/friendships/show/" + targetUid + "/");
                if (body != null) {
                    JSONObject obj = new JSONObject(body);
                    if (obj.has("followed_by")) {
                        Boolean val = obj.getBoolean("followed_by");
                        sFollowsViewerCache.put(targetUid, val);
                        Log.i(TAG, "FollowBadge API show/" + targetUid + " -> followed_by=" + val);
                        if (cb != null) {
                            ModApp.runOnMain(() -> cb.onResult(val));
                        }
                    } else {
                        Log.w(TAG, "FollowBadge API show/" + targetUid + " missing followed_by: " + snippet(body));
                    }
                }
            } catch (Throwable t) {
                Log.w(TAG, "FollowBadge API error for " + targetUid, t);
            } finally {
                sFollowsFetchInFlight.remove(targetUid);
            }
        });
    }

    public static void checkNowAsync(final ReportCallback cb) {
        EXEC.execute(() -> runFollowerDiffCheck(true, cb));
    }

    private static void runFollowerDiffCheck(boolean manualForce, ReportCallback cb) {
        String uid = resolveEffectiveUserId();
        if (uid == null || uid.isEmpty() || !hasUsableAuthHeaders()) {
            sLastApiStatus = "Waiting for Instagram session headers (browse feed briefly).";
            if (cb != null) {
                ModApp.runOnMain(() -> cb.onFinished(sLastApiStatus, true));
            }
            return;
        }
        if (!sCheckInProgress.compareAndSet(false, true)) {
            if (cb != null) {
                ModApp.runOnMain(() -> cb.onFinished("Sync already running...", false));
            }
            return;
        }
        sLastSyncAttemptMs = System.currentTimeMillis();

        try {
            Map<String, String> current = new LinkedHashMap<>();
            String maxId = "";
            boolean complete = true;
            boolean usedFallbackQuery = false;

            for (int page = 0; page < 150; page++) {
                String query = usedFallbackQuery
                        ? "?count=100&search_surface=follow_list_page" + (maxId.isEmpty() ? "" : "&max_id=" + Uri.encode(maxId))
                        : "?count=200" + (maxId.isEmpty() ? "" : "&max_id=" + Uri.encode(maxId));
                String url = "https://i.instagram.com/api/v1/friendships/" + uid + "/followers/" + query;
                String resp = apiGet(url);
                if (resp == null && page == 0 && !usedFallbackQuery) {
                    usedFallbackQuery = true;
                    resp = apiGet("https://i.instagram.com/api/v1/friendships/" + uid + "/followers/?count=100&search_surface=follow_list_page");
                }
                if (resp == null) {
                    complete = false;
                    break;
                }
                JSONObject json = new JSONObject(resp);
                if (!"ok".equals(json.optString("status"))) {
                    sLastApiStatus = "IG API returned status=" + json.optString("status") + " msg=" + json.optString("message");
                    Log.w(TAG, "UnfollowerTracker: " + sLastApiStatus);
                    complete = false;
                    break;
                }
                JSONArray users = json.optJSONArray("users");
                if (users != null) {
                    for (int i = 0; i < users.length(); i++) {
                        JSONObject u = users.optJSONObject(i);
                        if (u == null) continue;
                        String pk = extractPk(u);
                        String uname = u.optString("username", "");
                        String full = u.optString("full_name", "");
                        if (!pk.isEmpty() && !uname.isEmpty()) {
                            current.put(pk, uname + "|" + full.replace("|", " "));
                            sFollowsViewerCache.put(pk, Boolean.TRUE);
                        }
                    }
                }
                String nextMax = json.optString("next_max_id", "");
                if (nextMax.isEmpty() || "null".equals(nextMax)) {
                    break;
                }
                maxId = nextMax;
                Thread.sleep(260L);
            }

            if (!current.isEmpty()) {
                mergeIntoLiveFollowers(uid, current);
            }

            if (!complete || current.isEmpty()) {
                String msg = "Could not finish API follower sync (" + current.size() + " loaded"
                        + (sLastApiStatus.isEmpty() ? "" : ", " + sLastApiStatus)
                        + "). Open your Followers list in-app to extract passively.";
                if (cb != null) ModApp.runOnMain(() -> cb.onFinished(msg, true));
                return;
            }

            sLastApiStatus = "API sync OK (" + current.size() + " followers)";
            reconcileAndDiff(uid, current, manualForce, cb);
        } catch (Throwable t) {
            Log.w(TAG, "Unfollower check error", t);
            sLastApiStatus = "Check failed: " + t.getMessage();
            String msg = sLastApiStatus;
            if (cb != null) ModApp.runOnMain(() -> cb.onFinished(msg, true));
        } finally {
            sCheckInProgress.set(false);
        }
    }

    private static void reconcileAndDiff(String uid, Map<String, String> current, boolean manualOrComplete, ReportCallback cb) {
        Context ctx = ModApp.getContext();
        SharedPreferences sp = getStorePrefs();
        if (sp == null || ctx == null) return;

        try {
            String snapKey = "snap_" + uid;
            String histKey = "hist_" + uid;
            String timeKey = "time_" + uid;

            String prevJsonStr = sp.getString(snapKey, "");
            String nowStr = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());

            saveSnapshot(sp, "live_snap_" + uid, timeKey, current, nowStr);

            if (prevJsonStr == null || prevJsonStr.isEmpty()) {
                saveSnapshot(sp, snapKey, timeKey, current, nowStr);
                String msg = "Saved baseline (" + current.size() + " followers). Unfollowers will be auto-detected on reopen.";
                Log.i(TAG, "UnfollowerTracker: " + msg);
                if (cb != null) ModApp.runOnMain(() -> cb.onFinished(msg, false));
                return;
            }

            JSONObject prevObj = new JSONObject(prevJsonStr);
            int prevCount = prevObj.length();
            if (!manualOrComplete && prevCount >= 20 && current.size() < (prevCount * 0.6)) {
                String msg = "Follower count dropped abruptly (" + current.size() + " vs " + prevCount + "); skipped overwrite.";
                Log.w(TAG, "UnfollowerTracker: " + msg);
                if (cb != null) ModApp.runOnMain(() -> cb.onFinished(msg, true));
                return;
            }

            List<String[]> newUnfollowers = new ArrayList<>();
            Iterator<String> it = prevObj.keys();
            while (it.hasNext()) {
                String pk = it.next();
                if (!current.containsKey(pk)) {
                    String val = prevObj.optString(pk, "");
                    String[] parts = val.split("\\|", 2);
                    String uname = parts.length > 0 ? parts[0] : pk;
                    String full = parts.length > 1 ? parts[1] : "";
                    newUnfollowers.add(new String[]{pk, uname, full, nowStr});
                }
            }

            if (!newUnfollowers.isEmpty()) {
                appendHistory(sp, histKey, newUnfollowers);
                postUnfollowerNotification(ctx, newUnfollowers);
                ModApp.toast(newUnfollowers.size() + " unfollower(s) detected!");
            }

            saveSnapshot(sp, snapKey, timeKey, current, nowStr);
            String summary = newUnfollowers.isEmpty()
                    ? "Synced " + current.size() + " followers at " + nowStr + " — no new unfollowers."
                    : "Detected " + newUnfollowers.size() + " new unfollower(s)! Total followers: " + current.size();
            Log.i(TAG, "UnfollowerTracker: " + summary);
            if (cb != null) ModApp.runOnMain(() -> cb.onFinished(summary, false));
        } catch (Throwable t) {
            Log.w(TAG, "reconcileAndDiff error", t);
        }
    }

    private static synchronized void mergeIntoLiveFollowers(String uid, Map<String, String> batch) {
        if (uid == null || uid.isEmpty() || batch.isEmpty()) return;
        SharedPreferences sp = getStorePrefs();
        if (sp == null) return;
        try {
            String liveKey = "live_snap_" + uid;
            String raw = sp.getString(liveKey, "");
            if (raw == null || raw.isEmpty()) {
                raw = sp.getString("snap_" + uid, "");
            }
            JSONObject obj = (raw != null && !raw.isEmpty()) ? new JSONObject(raw) : new JSONObject();
            for (Map.Entry<String, String> e : batch.entrySet()) {
                obj.put(e.getKey(), e.getValue());
            }
            String nowStr = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());
            sp.edit().putString(liveKey, obj.toString()).putString("time_" + uid, nowStr).apply();
        } catch (Throwable ignored) {}
    }

    private static void persistLastActiveUid(String uid) {
        SharedPreferences sp = getStorePrefs();
        if (sp != null && uid != null && !uid.isEmpty()) {
            sp.edit().putString(KEY_LAST_ACTIVE_UID, uid).apply();
        }
    }

    private static String resolveEffectiveUserId() {
        String uid = sActiveUserId;
        if (uid != null && !uid.isEmpty()) return uid;
        SharedPreferences sp = getStorePrefs();
        return sp != null ? sp.getString(KEY_LAST_ACTIVE_UID, "") : "";
    }

    private static SharedPreferences getStorePrefs() {
        try {
            if (android.os.Process.isIsolated()) return null;
            Context ctx = ModApp.getContext();
            return ctx != null ? ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void saveSnapshot(SharedPreferences sp, String key, String timeKey, Map<String, String> snap, String nowStr) {
        JSONObject obj = new JSONObject(snap);
        sp.edit().putString(key, obj.toString()).putString(timeKey, nowStr).apply();
    }

    private static void appendHistory(SharedPreferences sp, String histKey, List<String[]> items) {
        try {
            String raw = sp.getString(histKey, "[]");
            JSONArray oldArr = new JSONArray(raw);
            JSONArray merged = new JSONArray();
            for (String[] row : items) {
                JSONObject o = new JSONObject();
                o.put("pk", row[0]);
                o.put("username", row[1]);
                o.put("full_name", row[2]);
                o.put("detected_at", row[3]);
                merged.put(o);
            }
            for (int i = 0; i < oldArr.length() && merged.length() < 500; i++) {
                merged.put(oldArr.get(i));
            }
            sp.edit().putString(histKey, merged.toString()).apply();
        } catch (Throwable ignored) {}
    }

    private static void postUnfollowerNotification(Context ctx, List<String[]> newUnfollowers) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(UNFOLLOWER_CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(
                        UNFOLLOWER_CHANNEL_ID,
                        "Unfollower Alerts",
                        NotificationManager.IMPORTANCE_DEFAULT
                );
                nm.createNotificationChannel(ch);
            }
            StringBuilder names = new StringBuilder();
            int limit = Math.min(3, newUnfollowers.size());
            for (int i = 0; i < limit; i++) {
                if (i > 0) names.append(", ");
                names.append("@").append(newUnfollowers.get(i)[1]);
            }
            if (newUnfollowers.size() > 3) {
                names.append(" +").append(newUnfollowers.size() - 3).append(" more");
            }
            Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(ctx, UNFOLLOWER_CHANNEL_ID)
                    : new Notification.Builder(ctx);
            b.setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(newUnfollowers.size() == 1 ? "1 Unfollower Detected" : newUnfollowers.size() + " Unfollowers Detected")
                    .setContentText("Stopped following you: " + names)
                    .setAutoCancel(true);
            nm.notify(UNFOLLOWER_NOTIF_ID, b.build());
        } catch (Throwable ignored) {}
    }

    private static String apiGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestMethod("GET");
        for (Map.Entry<String, String> e : snapshotHeaders().entrySet()) {
            conn.setRequestProperty(e.getKey(), e.getValue());
        }
        int code = conn.getResponseCode();
        InputStream in = code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) {
            BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
        }
        conn.disconnect();
        String body = sb.toString();
        if (code != 200) {
            sLastApiStatus = "HTTP " + code;
            Log.w(TAG, "UnfollowerTracker: GET " + urlStr + " -> HTTP " + code + " body=" + snippet(body));
            return null;
        }
        return body;
    }

    private static String snippet(String s) {
        if (s == null) return "";
        return s.length() <= 140 ? s : s.substring(0, 140);
    }

    // ==================== UI Report + Tracked Followers List ====================

    public static void showReportDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        ModApp.runOnMain(() -> {
            float d = activity.getResources().getDisplayMetrics().density;
            int pad = Math.round(16 * d);

            LinearLayout container = new LinearLayout(activity);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(pad, pad, pad, pad);
            container.setBackgroundColor(Color.parseColor("#111113"));

            TextView statusTv = new TextView(activity);
            statusTv.setTextColor(Color.parseColor("#D4D4D8"));
            statusTv.setTextSize(12.5f);
            statusTv.setPadding(0, 0, 0, Math.round(10 * d));
            container.addView(statusTv);

            // Tab switcher bar: Unfollowers vs Followers List
            LinearLayout tabRow = new LinearLayout(activity);
            tabRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            trLp.bottomMargin = Math.round(10 * d);
            tabRow.setLayoutParams(trLp);

            final TextView tabUnfollowers = createTabButton(activity, d);
            final TextView tabFollowers = createTabButton(activity, d);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            bLp.rightMargin = Math.round(4 * d);
            tabUnfollowers.setLayoutParams(bLp);
            LinearLayout.LayoutParams bLp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            bLp2.leftMargin = Math.round(4 * d);
            tabFollowers.setLayoutParams(bLp2);
            tabRow.addView(tabUnfollowers);
            tabRow.addView(tabFollowers);
            container.addView(tabRow);

            ScrollView scroll = new ScrollView(activity);
            LinearLayout listCol = new LinearLayout(activity);
            listCol.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(listCol);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Math.round(300 * d));
            scroll.setLayoutParams(slp);
            container.addView(scroll);

            final int[] activeTab = new int[]{0}; // 0 = Unfollowers, 1 = Extracted Followers

            Runnable refreshList = () -> {
                listCol.removeAllViews();
                SharedPreferences sp = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                String uid = sActiveUserId;
                if (uid == null || uid.isEmpty()) {
                    uid = sp.getString(KEY_LAST_ACTIVE_UID, "");
                }
                if (uid == null || uid.isEmpty()) {
                    tabUnfollowers.setText("Unfollowers (0)");
                    tabFollowers.setText("Followers List (0)");
                    styleTab(tabUnfollowers, activeTab[0] == 0, d);
                    styleTab(tabFollowers, activeTab[0] == 1, d);
                    statusTv.setText("Waiting for Instagram session — browse feed or your Followers list once, then tap Sync Now.");
                    return;
                }

                String lastTime = sp.getString("time_" + uid, "Never");
                String liveRaw = sp.getString("live_snap_" + uid, "");
                String snapRaw = sp.getString("snap_" + uid, "");
                String followersJsonRaw = (liveRaw != null && !liveRaw.isEmpty()) ? liveRaw : snapRaw;

                List<String[]> followers = new ArrayList<>();
                try {
                    if (followersJsonRaw != null && !followersJsonRaw.isEmpty()) {
                        JSONObject fObj = new JSONObject(followersJsonRaw);
                        Iterator<String> it = fObj.keys();
                        while (it.hasNext()) {
                            String pk = it.next();
                            String val = fObj.optString(pk, "");
                            String[] parts = val.split("\\|", 2);
                            String uname = parts.length > 0 ? parts[0] : pk;
                            String full = parts.length > 1 ? parts[1] : "";
                            followers.add(new String[]{pk, uname, full});
                        }
                        Collections.sort(followers, Comparator.comparing(a -> a[1].toLowerCase(Locale.US)));
                    }
                } catch (Throwable ignored) {}

                JSONArray histArr = new JSONArray();
                try {
                    histArr = new JSONArray(sp.getString("hist_" + uid, "[]"));
                } catch (Throwable ignored) {}

                tabUnfollowers.setText("Unfollowers (" + histArr.length() + ")");
                tabFollowers.setText("Followers List (" + followers.size() + ")");
                styleTab(tabUnfollowers, activeTab[0] == 0, d);
                styleTab(tabFollowers, activeTab[0] == 1, d);

                statusTv.setText("Account " + uid + " • Last sync: " + lastTime
                        + "\nExtracted followers: " + followers.size()
                        + (sLastApiStatus.isEmpty() ? "" : " • " + sLastApiStatus));

                if (activeTab[0] == 0) {
                    if (histArr.length() == 0) {
                        TextView empty = new TextView(activity);
                        empty.setText(followers.isEmpty()
                                ? "No followers extracted yet.\nTap Sync Now or open your Followers list inside Instagram to extract automatically."
                                : "No unfollowers detected yet across " + followers.size() + " tracked followers.\nReopen Instagram later to auto-detect changes.");
                        empty.setTextColor(Color.parseColor("#A1A1AA"));
                        empty.setTextSize(13f);
                        listCol.addView(empty);
                        return;
                    }
                    for (int i = 0; i < histArr.length(); i++) {
                        JSONObject item = histArr.optJSONObject(i);
                        if (item == null) continue;
                        String full = item.optString("full_name", "");
                        String title = "@" + item.optString("username", "?") + (full.isEmpty() ? "" : " (" + full + ")");
                        String sub = "Unfollowed detected: " + item.optString("detected_at", "");
                        listCol.addView(createPersonCard(activity, d, title, sub, "#FDA4AF"));
                    }
                } else {
                    if (followers.isEmpty()) {
                        TextView empty = new TextView(activity);
                        empty.setText("No followers saved yet.\nTap Sync Now or scroll your Followers list inside Instagram.");
                        empty.setTextColor(Color.parseColor("#A1A1AA"));
                        empty.setTextSize(13f);
                        listCol.addView(empty);
                        return;
                    }
                    int shown = Math.min(followers.size(), 500);
                    for (int i = 0; i < shown; i++) {
                        String[] row = followers.get(i);
                        String title = "@" + row[1];
                        String sub = row[2].isEmpty() ? ("ID: " + row[0]) : row[2];
                        listCol.addView(createPersonCard(activity, d, title, sub, "#6EE7B7"));
                    }
                    if (followers.size() > shown) {
                        TextView more = new TextView(activity);
                        more.setText("Showing first " + shown + " of " + followers.size() + " extracted followers.");
                        more.setTextColor(Color.parseColor("#71717A"));
                        more.setTextSize(12f);
                        more.setPadding(0, Math.round(6 * d), 0, 0);
                        listCol.addView(more);
                    }
                }
            };

            tabUnfollowers.setOnClickListener(v -> {
                activeTab[0] = 0;
                refreshList.run();
            });
            tabFollowers.setOnClickListener(v -> {
                activeTab[0] = 1;
                refreshList.run();
            });
            refreshList.run();

            AlertDialog dialog = new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Followers & Unfollowers")
                    .setView(container)
                    .setPositiveButton("Sync Now", null)
                    .setNeutralButton("Clear History", (d1, w1) -> {
                        SharedPreferences sp = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                        String uid = resolveEffectiveUserId();
                        if (uid != null && !uid.isEmpty()) {
                            sp.edit().remove("hist_" + uid).apply();
                        }
                        ModApp.toast("Unfollower history cleared");
                    })
                    .setNegativeButton("Close", null)
                    .create();
            dialog.show();

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                statusTv.setText("Syncing current followers list from Instagram...");
                checkNowAsync((summary, err) -> {
                    ModApp.toast(summary);
                    refreshList.run();
                    if (err) statusTv.setText(summary);
                });
            });
        });
    }

    private static TextView createTabButton(Activity activity, float d) {
        TextView tv = new TextView(activity);
        tv.setTextSize(12.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(android.view.Gravity.CENTER);
        int pv = Math.round(8 * d);
        tv.setPadding(Math.round(8 * d), pv, Math.round(8 * d), pv);
        return tv;
    }

    private static void styleTab(TextView tv, boolean selected, float d) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(Math.round(8 * d));
        if (selected) {
            bg.setColor(Color.parseColor("#27272A"));
            bg.setStroke(Math.round(1 * d), Color.parseColor("#8B5CF6"));
            tv.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.parseColor("#18181B"));
            tv.setTextColor(Color.parseColor("#A1A1AA"));
        }
        tv.setBackground(bg);
    }

    private static LinearLayout createPersonCard(Activity activity, float d, String title, String subtitle, String titleHex) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        int cp = Math.round(10 * d);
        card.setPadding(cp, cp, cp, cp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#1C1C21"));
        bg.setCornerRadius(Math.round(8 * d));
        card.setBackground(bg);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Math.round(6 * d);
        card.setLayoutParams(clp);

        TextView name = new TextView(activity);
        name.setText(title);
        name.setTextColor(Color.parseColor(titleHex));
        name.setTypeface(null, Typeface.BOLD);
        name.setTextSize(13.5f);
        card.addView(name);

        TextView sub = new TextView(activity);
        sub.setText(subtitle);
        sub.setTextColor(Color.parseColor("#A1A1AA"));
        sub.setTextSize(12f);
        card.addView(sub);
        return card;
    }
}
