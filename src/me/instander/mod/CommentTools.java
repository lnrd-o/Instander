package me.instander.mod;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import lxshim._0Drx;
import lxshim._14AL;

/**
 * Comment long-press enhancements: quick Copy Text, Copy Username, Translate, or Original Menu.
 */
public final class CommentTools {
    private CommentTools() {}

    /**
     * Hook entrypoint from LX/0S6Y.onLongPress & LX/0S6b.onLongPress right before LX/14AL.GLN(...).
     * Returns true if CommentTools shows its dialog (caller should return early),
     * or false to let Instagram invoke LX/14AL.GLN(...) normally.
     */
    public static boolean handleCommentLongPress(
            _0Drx comment,
            final _14AL handler,
            final String commentId,
            final String parentId,
            final float yOffset) {
        final boolean hasTracking = comment != null && comment.A0h;
        Runnable fallback = handler != null
                ? () -> handler.GLN(commentId, parentId, yOffset, hasTracking)
                : null;
        return handleCommentLongPress(comment, fallback);
    }

    /**
     * Legacy overload when caller passes a pre-built Runnable fallback.
     */
    public static boolean handleCommentLongPress(_0Drx comment, Runnable originalMenuAction) {
        if (!ModConfig.isCommentToolsEnabled() || comment == null) {
            return false;
        }
        String text = comment.A0P;
        if (text == null || text.trim().isEmpty()) {
            return false;
        }
        Activity activity = ModApp.getTopActivity();
        if (activity == null) {
            return false;
        }
        String username = null;
        if (comment.A0D != null) {
            if (comment.A0D.A08 != null && comment.A0D.A08.A7R != null) {
                username = comment.A0D.A08.A7R;
            } else {
                try {
                    username = comment.A0D.A09();
                } catch (Throwable ignored) {}
            }
        }
        final String finalUser = username;
        ModApp.runOnMain(() -> showDialog(activity, finalUser, text, originalMenuAction));
        return true;
    }

    private static void showDialog(Activity activity, String username, String commentText, Runnable originalMenuAction) {
        try {
            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(activity, 20);
            root.setPadding(pad, pad, pad, pad);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor("#18181B"));
            bg.setCornerRadius(dp(activity, 16));
            root.setBackground(bg);

            TextView title = new TextView(activity);
            title.setText(username != null && !username.isEmpty() ? "@" + username : "Comment Tools");
            title.setTextColor(Color.WHITE);
            title.setTextSize(17f);
            title.setPadding(0, 0, 0, dp(activity, 8));
            root.addView(title);

            TextView preview = new TextView(activity);
            preview.setText(commentText);
            preview.setTextColor(Color.parseColor("#D4D4D8"));
            preview.setTextSize(14f);
            preview.setMaxLines(6);
            preview.setPadding(0, 0, 0, dp(activity, 16));
            root.addView(preview);

            AlertDialog dialog = new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setView(root)
                    .create();

            addActionButton(root, activity, "Copy Comment", true, v -> {
                copyToClipboard(activity, "Comment", commentText);
                ModApp.toast("Comment copied");
                dialog.dismiss();
            });

            if (username != null && !username.isEmpty()) {
                addActionButton(root, activity, "Copy Username (@" + username + ")", false, v -> {
                    copyToClipboard(activity, "Username", username);
                    ModApp.toast("Username copied");
                    dialog.dismiss();
                });
            }

            addActionButton(root, activity, "Translate Comment", false, v -> {
                dialog.dismiss();
                openTranslate(activity, commentText);
            });

            if (originalMenuAction != null) {
                addActionButton(root, activity, "Original Instagram Actions", false, v -> {
                    dialog.dismiss();
                    originalMenuAction.run();
                });
            }

            dialog.show();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            }
        } catch (Throwable t) {
            if (originalMenuAction != null) originalMenuAction.run();
        }
    }

    private static void addActionButton(LinearLayout parent, Context ctx, String label, boolean accent, View.OnClickListener listener) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextColor(accent ? Color.WHITE : Color.parseColor("#E4E4E7"));
        btn.setTextSize(15f);
        btn.setGravity(Gravity.CENTER);
        int pv = dp(ctx, 12);
        int ph = dp(ctx, 14);
        btn.setPadding(ph, pv, ph, pv);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.parseColor(accent ? "#E1306C" : "#27272A"));
        btnBg.setCornerRadius(dp(ctx, 10));
        btn.setBackground(btnBg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 8);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(listener);
        parent.addView(btn);
    }

    private static void copyToClipboard(Context ctx, String label, String text) {
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
        }
    }

    private static void openTranslate(Activity activity, String text) {
        try {
            String encoded = URLEncoder.encode(text, StandardCharsets.UTF_8.name());
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://translate.google.com/?sl=auto&tl=en&text=" + encoded + "&op=translate"));
            activity.startActivity(i);
        } catch (Throwable t) {
            copyToClipboard(activity, "Comment", text);
            ModApp.toast("Unable to open translator; comment copied");
        }
    }

    private static int dp(Context ctx, int dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }
}
