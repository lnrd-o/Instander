package me.instander.mod;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Programmatic dark-themed Instander Settings menu opened by long-pressing the Home/Feed tab.
 * Builds native Android views dynamically so zero resources.arsc edits are needed.
 */
public final class SettingsUI {
    private SettingsUI() {}

    /**
     * Hook target for Feed tab OnLongClickListener in InstagramMainActivity.A06.
     */
    public static View.OnLongClickListener createFeedTabLongClickListener(final Activity activity) {
        return v -> {
            open(activity);
            return true;
        };
    }

    public static void open(Activity activity) {
        Activity act = activity != null ? activity : ModApp.getTopActivity();
        if (act == null || act.isFinishing()) return;

        if (ModConfig.isPinLockSettings() && ModConfig.hasPin()) {
            NotificationGuard.verifyPinOrRun(act, "Instander Settings Locked", () -> showDialog(act));
        } else {
            showDialog(act);
        }
    }

    private static void showDialog(Activity activity) {
        ModApp.runOnMain(() -> {
            try {
                float d = activity.getResources().getDisplayMetrics().density;
                int pad = Math.round(16 * d);

                ScrollView scroll = new ScrollView(activity);
                scroll.setBackgroundColor(Color.parseColor("#111113"));

                LinearLayout root = new LinearLayout(activity);
                root.setOrientation(LinearLayout.VERTICAL);
                root.setPadding(pad, pad, pad, pad);
                scroll.addView(root);

                // Header
                TextView header = new TextView(activity);
                header.setText("Instander Mod Settings");
                header.setTextColor(Color.WHITE);
                header.setTextSize(20f);
                header.setTypeface(null, Typeface.BOLD);
                root.addView(header);

                TextView sub = new TextView(activity);
                sub.setText("Target: Instagram 458.0.0.58.163");
                sub.setTextColor(Color.parseColor("#A1A1AA"));
                sub.setTextSize(12f);
                sub.setPadding(0, Math.round(2 * d), 0, Math.round(14 * d));
                root.addView(sub);

                // Section 1: Ghost Mode
                addSectionHeader(root, activity, "Ghost Mode");
                addSwitch(root, activity, ModConfig.KEY_GHOST_STORY_SEEN, true,
                        "Hide Story View", "Don't mark stories as seen when watching");
                addSwitch(root, activity, ModConfig.KEY_GHOST_DM_SEEN, true,
                        "Hide DM Read Receipts", "Don't send seen state automatically in DMs");
                addSwitch(root, activity, ModConfig.KEY_GHOST_TYPING, true,
                        "Hide Typing Status", "Hide typing indicator in Direct threads");
                addSwitch(root, activity, ModConfig.KEY_GHOST_LIVE, true,
                        "Anonymous Live Viewer", "Join livestreams without counting/appearing");

                // Section 2: Media Downloader
                addSectionHeader(root, activity, "Media Downloader & Notifications");
                addSwitch(root, activity, ModConfig.KEY_DL_ENABLED, true,
                        "Enable Media Downloads", "Posts, Carousels, Reels, Stories & HD Avatars");
                addSwitch(root, activity, ModConfig.KEY_DL_NOTIFICATIONS, true,
                        "Download Progress Notifications", "Show progress and tap-to-view completion");
                addSwitch(root, activity, ModConfig.KEY_DL_FOLDER_PER_USER, true,
                        "Organize by Username", "Save into Instander/<username> subfolders");

                // Section 3: Notification Privacy & Actions
                addSectionHeader(root, activity, "DM Notification Privacy & Actions");
                addSwitch(root, activity, ModConfig.KEY_NOTIF_HIDE_DM_CONTENT, true,
                        "Hide DM Notification Content", "Replace sender/text previews on lockscreen & shade");
                addSwitch(root, activity, ModConfig.KEY_NOTIF_MARK_AS_READ, true,
                        "Add \"Mark as Read\" Action", "Quick button in DM notifications (works in Ghost Mode)");
                addSwitch(root, activity, ModConfig.KEY_PIN_LOCK_SETTINGS, false,
                        "Lock Settings with PIN", "Require privacy PIN before opening this menu");

                AlertDialog dialog = new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setView(scroll)
                        .setPositiveButton("Close", null)
                        .create();

                addActionRow(root, activity,
                        ModConfig.hasPin() ? "Change / Clear Privacy PIN" : "Set Privacy PIN",
                        Color.parseColor("#27272A"),
                        v -> promptSetPin(activity, dialog));

                // Section 4: Quality & UI Tweaks
                addSectionHeader(root, activity, "Quality & Feed / UI Tweaks");
                addSwitch(root, activity, ModConfig.KEY_MAX_QUALITY, true,
                        "Max Photo Resolution", "Lift 1080px image cap for crisp high-res photos");
                addSwitch(root, activity, ModConfig.KEY_DISABLE_VIDEO_AUTOPLAY, false,
                        "Disable Video Autoplay", "Stop automatic video playback in feeds");
                addSwitch(root, activity, ModConfig.KEY_DISABLE_STORY_AUTOPLAY, false,
                        "Disable Story Auto-Advance", "Hold on a story instead of auto-advancing");
                addSwitch(root, activity, ModConfig.KEY_AVATAR_ZOOM, true,
                        "HD Avatar Zoom & Save", "Long-press profile avatars to pinch-zoom or save");
                addSwitch(root, activity, ModConfig.KEY_COMMENT_TOOLS, true,
                        "Comment Copy & Translate", "Long-press comments to copy text, username, or translate");
                addSwitch(root, activity, ModConfig.KEY_SHOW_FOLLOW_BADGE, true,
                        "Show \"Follows You\" Badge", "Display follower relationship badge on user profiles");
                addSwitch(root, activity, ModConfig.KEY_TRACK_UNFOLLOWERS, true,
                        "Auto-Track Unfollowers", "Compare followers across sessions and notify on unfollows");

                // Section 5: Ads & Analytics
                addSectionHeader(root, activity, "Ads & Analytics Blocking");
                addSwitch(root, activity, ModConfig.KEY_BLOCK_ANALYTICS, true,
                        "Block Analytics & Tracking", "Drop logging_client_events and telemetry beacons");
                addSwitch(root, activity, ModConfig.KEY_BLOCK_ADS, true,
                        "Block Sponsored Ads", "Drop ads endpoints and filter sponsored feed units");

                addActionRow(root, activity, "Who Stopped Following Me (Check Now)", Color.parseColor("#1D3557"),
                        v -> UnfollowerTracker.showReportDialog(activity));

                addActionRow(root, activity, "Reset All Defaults", Color.parseColor("#3F1D2B"), v -> {
                    ModConfig.resetAll();
                    dialog.dismiss();
                    ModApp.toast("Instander settings reset to defaults");
                });

                dialog.show();
            } catch (Throwable t) {
                ModApp.toast("Failed to open Instander settings");
            }
        });
    }

    private static void promptSetPin(Activity activity, AlertDialog parentDialog) {
        EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint("Enter 4-8 digits (empty clears PIN)");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);

        new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Configure Privacy PIN")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    String val = input.getText().toString().trim();
                    ModConfig.setPin(val);
                    ModApp.toast(val.isEmpty() ? "Privacy PIN cleared" : "Privacy PIN saved");
                    if (parentDialog != null && parentDialog.isShowing()) {
                        parentDialog.dismiss();
                        showDialog(activity);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void addSectionHeader(LinearLayout parent, Context ctx, String title) {
        float d = ctx.getResources().getDisplayMetrics().density;
        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextColor(Color.parseColor("#F472B6"));
        tv.setTextSize(13f);
        tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(14 * d);
        lp.bottomMargin = Math.round(6 * d);
        tv.setLayoutParams(lp);
        parent.addView(tv);
    }

    private static void addSwitch(LinearLayout parent, Context ctx, String key, boolean defVal, String title, String subtitle) {
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = Math.round(12 * d);
        row.setPadding(p, p, p, p);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#1C1C21"));
        cardBg.setCornerRadius(Math.round(10 * d));
        row.setBackground(cardBg);

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = Math.round(6 * d);
        row.setLayoutParams(rowLp);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        textLp.rightMargin = Math.round(10 * d);
        textCol.setLayoutParams(textLp);

        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14.5f);
        textCol.addView(t);

        TextView s = new TextView(ctx);
        s.setText(subtitle);
        s.setTextColor(Color.parseColor("#A1A1AA"));
        s.setTextSize(12f);
        textCol.addView(s);

        Switch sw = new Switch(ctx);
        sw.setChecked(ModConfig.getBoolean(key, defVal));
        sw.setOnCheckedChangeListener((btn, checked) -> ModConfig.setBoolean(key, checked));

        row.setOnClickListener(v -> sw.toggle());
        row.addView(textCol);
        row.addView(sw);
        parent.addView(row);
    }

    private static void addActionRow(LinearLayout parent, Context ctx, String label, int bgColor, View.OnClickListener onClick) {
        float d = ctx.getResources().getDisplayMetrics().density;
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(14f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        int pv = Math.round(12 * d);
        btn.setPadding(pv, pv, pv, pv);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(Math.round(10 * d));
        btn.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(8 * d);
        lp.bottomMargin = Math.round(6 * d);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(onClick);
        parent.addView(btn);
    }
}
