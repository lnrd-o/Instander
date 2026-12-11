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
import android.os.Build;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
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
import lxshim._03cf;
import lxshim._06uU;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Tracks Instagram followers snapshots across sessions using the active logged-in API headers
 * captured from Tigon, detects unfollowers, notifies the user, and resolves follows-viewer state.
 */
public final class UnfollowerTracker {
    private static final String TAG = "Instander";
    private static final String PREFS_NAME = "instander_unfollower_store";
    private static final String UNFOLLOWER_CHANNEL_ID = "instander_unfollowers";
    private static final int UNFOLLOWER_NOTIF_ID = 49100;
    private static final Pattern DS_USER_COOKIE_PATTERN = Pattern.compile("(?:^|;\\s*)ds_user_id=([0-9]+)");
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    private static volatile Map<String, String> sCapturedHeaders = Collections.emptyMap();
    private static volatile String sActiveUserId = "";
    private static final AtomicBoolean sAutoCheckStarted = new AtomicBoolean(false);
    private static final AtomicBoolean sCheckInProgress = new AtomicBoolean(false);
    private static final ConcurrentHashMap<String, Boolean> sFollowsViewerCache = new ConcurrentHashMap<>();
    private static final Set<String> sFollowsFetchInFlight = Collections.synchronizedSet(new HashSet<>());

    public interface FollowStatusCallback {
        void onResult(Boolean followsViewer);
    }

    public interface ReportCallback {
        void onFinished(String summary, boolean error);
    }

    private UnfollowerTracker() {}

    /**
     * Captures live IG API headers from outbound TigonServiceLayer requests inside the process.
     */
    public static void captureRequestAuth(_06uU request) {
        if (request == null || request.A09 == null) return;
        String host = request.A09.getHost();
        if (host == null || !host.endsWith("instagram.com")) return;
        List<_03cf> rawHeaders = request.A0A;
        if (rawHeaders == null || rawHeaders.isEmpty()) return;

        Map<String, String> collected = new LinkedHashMap<>();
        String authHeader = null;
        String cookieHeader = null;
        try {
            List<_03cf> snapshot = new ArrayList<>(rawHeaders);
            for (_03cf h : snapshot) {
                if (h == null || h.A00 == null || h.A01 == null) continue;
                String lower = h.A00.toLowerCase(Locale.US);
                if (isUsefulApiHeader(lower)) {
                    collected.put(h.A00, h.A01);
                    if ("authorization".equals(lower)) authHeader = h.A01;
                    else if ("cookie".equals(lower)) cookieHeader = h.A01;
                }
            }
        } catch (Throwable ignored) {
            return;
        }

        if (authHeader == null && (cookieHeader == null || !cookieHeader.contains("sessionid="))) {
            return;
        }

        String uid = extractUserIdFromHeaders(authHeader, cookieHeader);
        if (uid == null || uid.isEmpty()) return;

        sCapturedHeaders = Collections.unmodifiableMap(collected);
        sActiveUserId = uid;

        if (ModConfig.isTrackUnfollowersEnabled() && sAutoCheckStarted.compareAndSet(false, true)) {
            scheduleAutoCheck();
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
                || "accept-language".equals(lowerName);
    }

    private static String extractUserIdFromHeaders(String auth, String cookie) {
        if (auth != null && auth.startsWith("Bearer IGT:2:")) {
            try {
                String b64 = auth.substring("Bearer IGT:2:".length()).trim();
                byte[] decoded = Base64.decode(b64, Base64.DEFAULT);
                JSONObject obj = new JSONObject(new String(decoded, StandardCharsets.UTF_8));
                String uid = obj.optString("ds_user_id", "");
                if (!uid.isEmpty()) return uid;
            } catch (Throwable ignored) {}
        }
        if (cookie != null) {
            Matcher m = DS_USER_COOKIE_PATTERN.matcher(cookie);
            if (m.find()) return m.group(1);
        }
        return null;
    }

    private static void scheduleAutoCheck() {
        EXEC.execute(() -> {
            try {
                Thread.sleep(3500L);
                runFollowerDiffCheck(false, null);
            } catch (Throwable t) {
                Log.w(TAG, "Auto unfollower check failed", t);
            }
        });
    }

    public static Boolean getCachedFollowsViewer(String targetUid) {
        if (targetUid == null || targetUid.isEmpty()) return null;
        return sFollowsViewerCache.get(targetUid);
    }

    public static void fetchFollowsViewer(final String targetUid, final FollowStatusCallback cb) {
        if (targetUid == null || targetUid.isEmpty()) return;
        Boolean cached = sFollowsViewerCache.get(targetUid);
        if (cached != null) {
            if (cb != null) ModApp.runOnMain(() -> cb.onResult(cached));
            return;
        }
        if (sCapturedHeaders.isEmpty()) return;
        if (!sFollowsFetchInFlight.add(targetUid)) return;

        EXEC.execute(() -> {
            try {
                String body = apiGet("https://i.instagram.com/api/v1/friendships/show/" + targetUid + "/");
                if (body != null) {
                    JSONObject obj = new JSONObject(body);
                    if (obj.has("followed_by")) {
                        Boolean val = obj.getBoolean("followed_by");
                        sFollowsViewerCache.put(targetUid, val);
                        if (cb != null) {
                            ModApp.runOnMain(() -> cb.onResult(val));
                        }
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                sFollowsFetchInFlight.remove(targetUid);
            }
        });
    }

    public static void checkNowAsync(final ReportCallback cb) {
        EXEC.execute(() -> runFollowerDiffCheck(true, cb));
    }

    private static void runFollowerDiffCheck(boolean manualForce, ReportCallback cb) {
        String uid = sActiveUserId;
        Map<String, String> headers = sCapturedHeaders;
        if (uid == null || uid.isEmpty() || headers.isEmpty()) {
            if (cb != null) {
                ModApp.runOnMain(() -> cb.onFinished("Open your feed first so Instander captures your active session.", true));
            }
            return;
        }
        if (!sCheckInProgress.compareAndSet(false, true)) {
            if (cb != null) {
                ModApp.runOnMain(() -> cb.onFinished("Unfollower check already running...", false));
            }
            return;
        }

        try {
            Context ctx = ModApp.getContext();
            if (ctx == null) return;
            SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

            Map<String, String> current = new LinkedHashMap<>();
            String maxId = "";
            boolean complete = true;
            for (int page = 0; page < 50; page++) {
                String url = "https://i.instagram.com/api/v1/friendships/" + uid + "/followers/?count=200"
                        + (maxId.isEmpty() ? "" : "&max_id=" + maxId);
                String resp = apiGet(url);
                if (resp == null) {
                    complete = false;
                    break;
                }
                JSONObject json = new JSONObject(resp);
                if (!"ok".equals(json.optString("status"))) {
                    complete = false;
                    break;
                }
                JSONArray users = json.optJSONArray("users");
                if (users != null) {
                    for (int i = 0; i < users.length(); i++) {
                        JSONObject u = users.optJSONObject(i);
                        if (u == null) continue;
                        String pk = u.optString("pk_id", u.optString("pk", u.optString("id", "")));
                        String uname = u.optString("username", "");
                        String full = u.optString("full_name", "");
                        if (!pk.isEmpty() && !uname.isEmpty()) {
                            current.put(pk, uname + "|" + full.replace("|", " "));
                        }
                    }
                }
                String nextMax = json.optString("next_max_id", "");
                if (nextMax.isEmpty() || "null".equals(nextMax)) {
                    break;
                }
                maxId = nextMax;
                Thread.sleep(350L);
            }

            if (!complete || current.isEmpty()) {
                String msg = "Could not fetch full followers list (" + current.size() + " loaded). Will retry next launch.";
                if (cb != null) ModApp.runOnMain(() -> cb.onFinished(msg, true));
                return;
            }

            String snapKey = "snap_" + uid;
            String histKey = "hist_" + uid;
            String timeKey = "time_" + uid;

            String prevJsonStr = sp.getString(snapKey, "");
            String nowStr = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());

            if (prevJsonStr == null || prevJsonStr.isEmpty()) {
                saveSnapshot(sp, snapKey, timeKey, current, nowStr);
                String msg = "Baseline saved (" + current.size() + " followers). Unfollowers will be detected from your next session.";
                if (cb != null) ModApp.runOnMain(() -> cb.onFinished(msg, false));
                return;
            }

            JSONObject prevObj = new JSONObject(prevJsonStr);
            int prevCount = prevObj.length();
            if (!manualForce && prevCount >= 20 && current.size() < (prevCount * 0.6)) {
                String msg = "Follower count dropped abruptly (" + current.size() + " vs " + prevCount + "); skipped auto-overwrite.";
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
            }

            saveSnapshot(sp, snapKey, timeKey, current, nowStr);
            String summary = newUnfollowers.isEmpty()
                    ? "Checked " + current.size() + " followers at " + nowStr + " — no new unfollowers."
                    : "Detected " + newUnfollowers.size() + " new unfollower(s)! Total followers: " + current.size();
            if (cb != null) ModApp.runOnMain(() -> cb.onFinished(summary, false));
        } catch (Throwable t) {
            Log.w(TAG, "Unfollower check error", t);
            String msg = "Check failed: " + t.getMessage();
            if (cb != null) ModApp.runOnMain(() -> cb.onFinished(msg, true));
        } finally {
            sCheckInProgress.set(false);
        }
    }

    private static void saveSnapshot(SharedPreferences sp, String snapKey, String timeKey, Map<String, String> snap, String nowStr) {
        JSONObject obj = new JSONObject(snap);
        sp.edit().putString(snapKey, obj.toString()).putString(timeKey, nowStr).apply();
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
        for (Map.Entry<String, String> e : sCapturedHeaders.entrySet()) {
            conn.setRequestProperty(e.getKey(), e.getValue());
        }
        int code = conn.getResponseCode();
        InputStream in = code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream();
        if (in == null) return null;
        BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        conn.disconnect();
        return code == 200 ? sb.toString() : null;
    }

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
            statusTv.setTextSize(13f);
            statusTv.setPadding(0, 0, 0, Math.round(10 * d));
            container.addView(statusTv);

            ScrollView scroll = new ScrollView(activity);
            LinearLayout listCol = new LinearLayout(activity);
            listCol.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(listCol);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Math.round(280 * d));
            scroll.setLayoutParams(slp);
            container.addView(scroll);

            Runnable refreshList = () -> {
                listCol.removeAllViews();
                String uid = sActiveUserId;
                SharedPreferences sp = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                if (uid == null || uid.isEmpty()) {
                    statusTv.setText("Session initializing — scroll Home feed once then tap Refresh.");
                    return;
                }
                String lastTime = sp.getString("time_" + uid, "Never");
                int snapCount = 0;
                try {
                    String rawSnap = sp.getString("snap_" + uid, "");
                    if (!rawSnap.isEmpty()) snapCount = new JSONObject(rawSnap).length();
                } catch (Throwable ignored) {}
                statusTv.setText("Last checked: " + lastTime + " • Saved snapshot: " + snapCount + " followers");

                try {
                    JSONArray arr = new JSONArray(sp.getString("hist_" + uid, "[]"));
                    if (arr.length() == 0) {
                        TextView empty = new TextView(activity);
                        empty.setText("No unfollowers recorded yet.");
                        empty.setTextColor(Color.parseColor("#71717A"));
                        empty.setTextSize(13.5f);
                        listCol.addView(empty);
                        return;
                    }
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject item = arr.optJSONObject(i);
                        if (item == null) continue;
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
                        String full = item.optString("full_name", "");
                        name.setText("@" + item.optString("username", "?") + (full.isEmpty() ? "" : " (" + full + ")"));
                        name.setTextColor(Color.parseColor("#FDA4AF"));
                        name.setTypeface(null, Typeface.BOLD);
                        name.setTextSize(14f);
                        card.addView(name);

                        TextView when = new TextView(activity);
                        when.setText("Unfollowed detected: " + item.optString("detected_at", ""));
                        when.setTextColor(Color.parseColor("#A1A1AA"));
                        when.setTextSize(12f);
                        card.addView(when);

                        listCol.addView(card);
                    }
                } catch (Throwable ignored) {}
            };
            refreshList.run();

            AlertDialog dialog = new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Who Stopped Following Me")
                    .setView(container)
                    .setPositiveButton("Check Now", null)
                    .setNeutralButton("Clear History", (d1, w1) -> {
                        if (sActiveUserId != null && !sActiveUserId.isEmpty()) {
                            activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                                    .edit().remove("hist_" + sActiveUserId).apply();
                        }
                        ModApp.toast("Unfollower history cleared");
                    })
                    .setNegativeButton("Close", null)
                    .create();
            dialog.show();

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                statusTv.setText("Fetching current followers list...");
                checkNowAsync((summary, err) -> {
                    ModApp.toast(summary);
                    refreshList.run();
                    if (err) statusTv.setText(summary);
                });
            });
        });
    }
}
