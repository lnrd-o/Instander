package me.instander.mod;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.instagram.common.session.UserSession;
import instagram.features.direct.notifications.impl.internal.DirectNotificationActionReceiver;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lxshim._00Hv;
import lxshim._01nJ;
import lxshim._030g;
import lxshim._0869;

/**
 * Handles DM Notification content hiding (privacy guard), custom PIN protection,
 * and the "Mark as Read" notification action button.
 */
public final class NotificationGuard {
    public static final String ACTION_MARK_AS_READ = "instander_mark_as_read";
    private static final String EXTRA_ADDED_MARKER = "instander_mar_added";
    private static final String EXTRA_THREAD_ID = "instander_thread_id";
    private static final String EXTRA_RECIPIENT_ID = "instander_recipient_id";
    private static final String EXTRA_MESSAGE_ID = "instander_message_id";
    private static final Map<_00Hv, String[]> BUILDER_META =
            Collections.synchronizedMap(new WeakHashMap<_00Hv, String[]>());
    private static final ExecutorService ACTION_EXECUTOR = Executors.newSingleThreadExecutor();

    private NotificationGuard() {}

    /**
     * Captures threadId/recipientId/messageId right after LX/0HgH.A05 builds v2 in LX/04wk.AOK so
     * all downstream A04() notification build sites only need the builder reference itself.
     */
    public static void attachThreadMeta(_00Hv builder, _030g record, String recipientId, String threadId) {
        if (builder == null) return;
        try {
            String rec = nonEmpty(recipientId, record != null ? record.A0s : "");
            String msgId = record != null ? nonEmpty(record.A10, "") : "";
            String tid = nonEmpty(threadId, "");
            BUILDER_META.put(builder, new String[]{tid, rec, msgId});
            if (builder.A0F == null) {
                builder.A0F = new Bundle();
            }
            if (!tid.isEmpty()) {
                builder.A0F.putString(EXTRA_THREAD_ID, tid);
            }
            if (!rec.isEmpty()) {
                builder.A0F.putString(EXTRA_RECIPIENT_ID, rec);
            }
            if (!msgId.isEmpty()) {
                builder.A0F.putString(EXTRA_MESSAGE_ID, msgId);
            }
        } catch (Throwable ignored) {}
    }

    /**
     * Single-arg overload used right before builder.A04() in LX/04wk.AOK (safe across all branch merges).
     */
    public static void processDirectBuilder(_00Hv builder) {
        if (builder == null) return;
        String[] meta = BUILDER_META.get(builder);
        String threadId = meta != null ? meta[0] : (builder.A0F != null ? builder.A0F.getString(EXTRA_THREAD_ID, "") : "");
        String recipientId = meta != null ? meta[1] : (builder.A0F != null ? builder.A0F.getString(EXTRA_RECIPIENT_ID, "") : "");
        String messageId = meta != null ? meta[2] : (builder.A0F != null ? builder.A0F.getString(EXTRA_MESSAGE_ID, "") : "");
        processDirectBuilder(builder, null, recipientId, threadId, "", "", messageId);
    }

    /**
     * Convenience overload used right before builder.A04() when record is also passed.
     */
    public static void processDirectBuilder(_00Hv builder, _030g record) {
        if (builder == null) return;
        String[] meta = BUILDER_META.get(builder);
        String threadId = meta != null ? meta[0] : (builder.A0F != null ? builder.A0F.getString(EXTRA_THREAD_ID, "") : "");
        String recipientId = meta != null ? meta[1] : (builder.A0F != null ? builder.A0F.getString(EXTRA_RECIPIENT_ID, "") : "");
        String msgFromMeta = meta != null ? meta[2] : (builder.A0F != null ? builder.A0F.getString(EXTRA_MESSAGE_ID, "") : "");
        String messageId = record != null ? nonEmpty(record.A10, msgFromMeta) : msgFromMeta;
        processDirectBuilder(builder, record, recipientId, threadId, "", "", messageId);
    }

    /**
     * Hooked right before LX/00Hv.A04() on DM notification builders in LX/04wk.AOK.
     */
    public static void processDirectBuilder(
            _00Hv builder,
            _030g record,
            String recipientId,
            String threadId,
            String uuid,
            String pushId,
            String messageId) {
        if (builder == null) return;
        try {
            if (ModConfig.isMarkAsReadButton() && threadId != null && !threadId.isEmpty()) {
                maybeAddMarkAsReadAction(builder, record, recipientId, threadId, uuid, pushId, messageId);
            }
            if (ModConfig.isHideDmNotificationContent()) {
                maskBuilderContent(builder, false);
            }
        } catch (Throwable ignored) {}
    }

    /**
     * Hooked before A04() on DM summary or group-update notification builders in LX/04wk.AOK.
     */
    public static void maskSummaryBuilder(_00Hv builder) {
        if (builder == null || !ModConfig.isHideDmNotificationContent()) return;
        try {
            maskBuilderContent(builder, true);
        } catch (Throwable ignored) {}
    }

    private static void maskBuilderContent(_00Hv builder, boolean isSummary) {
        builder.A0G("Instagram");
        String hiddenText = isSummary
                ? "New messages hidden"
                : (ModConfig.hasPin() ? "Locked DM (tap to open)" : "Message content hidden");
        builder.A0F(hiddenText);
        builder.A0H("New message");
        builder.A0Q = null;
        builder.A0N = null;
        // Strip MessagingStyle / InboxStyle / BigTextStyle so full text does not leak in expanded shade
        builder.A0K = null;
        if (builder.A0A != null) {
            builder.A0A.tickerText = "New message";
            builder.A0A.visibility = Notification.VISIBILITY_PRIVATE;
        }
    }

    private static void maybeAddMarkAsReadAction(
            _00Hv builder,
            _030g record,
            String recipientId,
            String threadId,
            String uuid,
            String pushId,
            String messageId) {
        Context ctx = builder.A0E;
        if (ctx == null) ctx = ModApp.getContext();
        if (ctx == null) return;

        if (builder.A0F == null) {
            builder.A0F = new Bundle();
        }
        if (builder.A0F.getBoolean(EXTRA_ADDED_MARKER, false)) {
            return;
        }
        builder.A0F.putBoolean(EXTRA_ADDED_MARKER, true);

        String resolvedRecipient = nonEmpty(recipientId, record != null ? record.A0s : "");
        String resolvedMsgId = nonEmpty(messageId, record != null ? record.A10 : "");
        Intent actionIntent = DirectNotificationActionReceiver.A02(
                ctx,
                ACTION_MARK_AS_READ,
                resolvedRecipient,
                threadId,
                nonEmpty(uuid, ""),
                nonEmpty(pushId, ""),
                resolvedMsgId,
                null,
                null
        );
        if (actionIntent == null) {
            // Fallback explicit intent if A02 ever returns null
            actionIntent = new Intent();
            actionIntent.setClassName(ctx, "instagram.features.direct.notifications.impl.internal.DirectNotificationActionReceiver");
            actionIntent.setAction(ACTION_MARK_AS_READ);
            actionIntent.setData(new Uri.Builder()
                    .scheme("instagram")
                    .authority("direct_notification_action")
                    .appendQueryParameter("thread_id", threadId)
                    .appendQueryParameter("message_id", resolvedMsgId)
                    .appendQueryParameter("intended_recipient_user_id", resolvedRecipient)
                    .build());
        }

        int reqCode = (threadId.hashCode() & 0x0FFFFFFF) ^ 0x4D4152;
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx,
                reqCode,
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        builder.A08(pi, "Mark as Read", android.R.drawable.ic_menu_view);
    }

    /**
     * Invoked at the start of DirectNotificationActionService.onHandleIntent after UserSession + thread_id resolution.
     * Returns true if handled as Instander's Mark as Read action.
     */
    public static boolean handleServiceAction(Context ctx, Intent intent, UserSession session, String threadId) {
        if (intent == null || !ACTION_MARK_AS_READ.equals(intent.getAction())) {
            return false;
        }
        try {
            Uri data = intent.getData();
            String resolvedThread = nonEmpty(threadId, data != null ? data.getQueryParameter("thread_id") : null);
            String msgId = data != null ? data.getQueryParameter("message_id") : null;
            if (msgId == null || msgId.isEmpty()) {
                msgId = data != null ? data.getQueryParameter("uuid") : null;
            }
            dismissThreadNotifications(ctx, resolvedThread);

            if (session != null && resolvedThread != null && !resolvedThread.isEmpty()) {
                final String finalMsgId = nonEmpty(msgId, "");
                final String finalThread = resolvedThread;
                ACTION_EXECUTOR.execute(() -> {
                    GhostMode.beginExplicitMarkRead();
                    try {
                        _01nJ marker = new _01nJ(Boolean.TRUE, 0L, finalMsgId, "notification_action");
                        _0869.A0A(session, marker, finalThread, finalMsgId, "notification_action");
                    } catch (Throwable ignored) {
                    } finally {
                        GhostMode.endExplicitMarkRead();
                    }
                });
            }
            ModApp.toast("Marked thread as read");
        } catch (Throwable ignored) {}
        return true;
    }

    private static void dismissThreadNotifications(Context ctx, String threadId) {
        if (ctx == null) return;
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            StatusBarNotification[] active = nm.getActiveNotifications();
            if (active == null) return;
            for (StatusBarNotification sbn : active) {
                if (sbn == null) continue;
                String tag = sbn.getTag();
                if (threadId != null && !threadId.isEmpty() && tag != null && tag.contains(threadId)) {
                    nm.cancel(tag, sbn.getId());
                } else if ((threadId == null || threadId.isEmpty()) && tag != null && tag.contains("direct")) {
                    nm.cancel(tag, sbn.getId());
                }
            }
        } catch (Throwable ignored) {}
    }

    /**
     * Shows a PIN verification dialog before executing an action if PIN lock is enabled and set.
     */
    public static void verifyPinOrRun(Activity activity, String title, Runnable onSuccess) {
        if (!ModConfig.hasPin()) {
            onSuccess.run();
            return;
        }
        try {
            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
            root.setPadding(pad, pad, pad, pad / 2);

            TextView subtitle = new TextView(activity);
            subtitle.setText("Enter your privacy PIN");
            subtitle.setTextColor(Color.LTGRAY);
            subtitle.setPadding(0, 0, 0, pad / 2);
            root.addView(subtitle);

            EditText input = new EditText(activity);
            input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            input.setHint("4-8 digit PIN");
            input.setTextColor(Color.WHITE);
            input.setHintTextColor(Color.GRAY);
            root.addView(input);

            new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(title != null ? title : "Privacy PIN Required")
                    .setView(root)
                    .setPositiveButton("Unlock", (d, w) -> {
                        if (ModConfig.verifyPin(input.getText().toString())) {
                            onSuccess.run();
                        } else {
                            ModApp.toast("Incorrect PIN");
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } catch (Throwable t) {
            onSuccess.run();
        }
    }

    private static String nonEmpty(String a, String b) {
        if (a != null && !a.isEmpty()) return a;
        return b != null ? b : "";
    }
}
