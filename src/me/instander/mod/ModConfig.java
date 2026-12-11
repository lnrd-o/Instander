package me.instander.mod;

import android.content.Context;
import android.content.SharedPreferences;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Central persistent configuration store for all Instander v458 module settings.
 */
public final class ModConfig {
    private static final String PREFS_NAME = "instander_mod_prefs";

    // Ghost Mode
    public static final String KEY_GHOST_STORY_SEEN = "ghost_story_seen";
    public static final String KEY_GHOST_DM_SEEN = "ghost_dm_seen";
    public static final String KEY_GHOST_TYPING = "ghost_typing";
    public static final String KEY_GHOST_LIVE = "ghost_live";

    // Media Downloader & Download Notifications
    public static final String KEY_DL_ENABLED = "dl_enabled";
    public static final String KEY_DL_NOTIFICATIONS = "dl_notifications";
    public static final String KEY_DL_FOLDER_PER_USER = "dl_folder_per_user";

    // Notification Privacy & Actions
    public static final String KEY_NOTIF_HIDE_DM_CONTENT = "notif_hide_dm_content";
    public static final String KEY_NOTIF_MARK_AS_READ = "notif_mark_as_read";
    public static final String KEY_PRIVACY_PIN_HASH = "privacy_pin_hash";
    public static final String KEY_PIN_LOCK_SETTINGS = "pin_lock_settings";

    // Quality & UI Tweaks
    public static final String KEY_MAX_QUALITY = "qual_max_photo_video";
    public static final String KEY_DISABLE_VIDEO_AUTOPLAY = "tweak_disable_video_autoplay";
    public static final String KEY_DISABLE_STORY_AUTOPLAY = "tweak_disable_story_autoplay";
    public static final String KEY_AVATAR_ZOOM = "tweak_avatar_zoom";
    public static final String KEY_COMMENT_TOOLS = "tweak_comment_tools";
    public static final String KEY_SHOW_FOLLOW_BADGE = "tweak_show_follow_badge";
    public static final String KEY_TRACK_UNFOLLOWERS = "tweak_track_unfollowers";

    // Ads & Analytics
    public static final String KEY_BLOCK_ANALYTICS = "block_analytics";
    public static final String KEY_BLOCK_ADS = "block_ads";

    private static volatile SharedPreferences sPrefs;

    private ModConfig() {}

    public static void init(Context ctx) {
        if (sPrefs == null && ctx != null) {
            synchronized (ModConfig.class) {
                if (sPrefs == null) {
                    try {
                        if (android.os.Process.isIsolated()) return;
                        sPrefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                    } catch (Throwable ignored) {
                        // Isolated/restricted helper processes cannot access SharedPreferences.
                    }
                }
            }
        }
    }

    private static SharedPreferences prefs() {
        SharedPreferences p = sPrefs;
        if (p == null) {
            Context ctx = ModApp.getContext();
            if (ctx != null) {
                init(ctx);
                p = sPrefs;
            }
        }
        return p;
    }

    public static boolean getBoolean(String key, boolean defValue) {
        SharedPreferences p = prefs();
        return p != null ? p.getBoolean(key, defValue) : defValue;
    }

    public static void setBoolean(String key, boolean value) {
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putBoolean(key, value).apply();
        }
    }

    public static String getString(String key, String defValue) {
        SharedPreferences p = prefs();
        return p != null ? p.getString(key, defValue) : defValue;
    }

    public static void setString(String key, String value) {
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putString(key, value).apply();
        }
    }

    // Convenience typed getters
    public static boolean isGhostStorySeen() { return getBoolean(KEY_GHOST_STORY_SEEN, true); }
    public static boolean isGhostDmSeen() { return getBoolean(KEY_GHOST_DM_SEEN, true); }
    public static boolean isGhostTyping() { return getBoolean(KEY_GHOST_TYPING, true); }
    public static boolean isGhostLive() { return getBoolean(KEY_GHOST_LIVE, true); }

    public static boolean isDownloadEnabled() { return getBoolean(KEY_DL_ENABLED, true); }
    public static boolean isDownloadNotificationsEnabled() { return getBoolean(KEY_DL_NOTIFICATIONS, true); }
    public static boolean isDownloadFolderPerUser() { return getBoolean(KEY_DL_FOLDER_PER_USER, true); }

    public static boolean isHideDmNotificationContent() { return getBoolean(KEY_NOTIF_HIDE_DM_CONTENT, true); }
    public static boolean isMarkAsReadButton() { return getBoolean(KEY_NOTIF_MARK_AS_READ, true); }
    public static boolean isPinLockSettings() { return getBoolean(KEY_PIN_LOCK_SETTINGS, false); }

    public static boolean isMaxQuality() { return getBoolean(KEY_MAX_QUALITY, true); }
    public static boolean isDisableVideoAutoplay() { return getBoolean(KEY_DISABLE_VIDEO_AUTOPLAY, false); }
    public static boolean isDisableStoryAutoplay() { return getBoolean(KEY_DISABLE_STORY_AUTOPLAY, false); }
    public static boolean isAvatarZoomEnabled() { return getBoolean(KEY_AVATAR_ZOOM, true); }
    public static boolean isCommentToolsEnabled() { return getBoolean(KEY_COMMENT_TOOLS, true); }
    public static boolean isShowFollowBadgeEnabled() { return getBoolean(KEY_SHOW_FOLLOW_BADGE, true); }
    public static boolean isTrackUnfollowersEnabled() { return getBoolean(KEY_TRACK_UNFOLLOWERS, true); }

    public static boolean isBlockAnalytics() { return getBoolean(KEY_BLOCK_ANALYTICS, true); }
    public static boolean isBlockAds() { return getBoolean(KEY_BLOCK_ADS, true); }

    public static boolean hasPin() {
        String h = getString(KEY_PRIVACY_PIN_HASH, "");
        return h != null && !h.isEmpty();
    }

    public static void setPin(String rawPin) {
        if (rawPin == null || rawPin.trim().isEmpty()) {
            setString(KEY_PRIVACY_PIN_HASH, "");
        } else {
            setString(KEY_PRIVACY_PIN_HASH, sha256(rawPin.trim()));
        }
    }

    public static boolean verifyPin(String rawPin) {
        String stored = getString(KEY_PRIVACY_PIN_HASH, "");
        if (stored == null || stored.isEmpty()) return true;
        if (rawPin == null) return false;
        return stored.equals(sha256(rawPin.trim()));
    }

    public static void resetAll() {
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().clear().apply();
        }
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(("instander_pin_" + input).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Throwable t) {
            return input;
        }
    }
}
