package me.instander.mod;

import android.app.Activity;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Bootstrapper called from InstagramAppShell.onCreate() to track foreground activity
 * and initialize mod preferences and notification channels.
 */
public final class ModApp {
    public static final String DOWNLOAD_CHANNEL_ID = "instander_downloads";
    private static volatile Application sApp;
    private static volatile WeakReference<Activity> sTopActivity = new WeakReference<>(null);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static volatile boolean sInitialized = false;
    private static final AtomicInteger sStartedActivities = new AtomicInteger(0);
    private static volatile boolean sWasBackgrounded = false;

    private ModApp() {}

    public static void init(Application app) {
        if (app == null) return;
        try {
            if (android.os.Process.isIsolated()) return;
        } catch (Throwable ignored) {}
        sApp = app;
        ModConfig.init(app);
        if (sInitialized) return;
        sInitialized = true;

        ensureNotificationChannels(app);
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { updateTop(a); }
            @Override public void onActivityStarted(Activity a) {
                updateTop(a);
                int prev = sStartedActivities.getAndIncrement();
                if (prev == 0 && sWasBackgrounded) {
                    sWasBackgrounded = false;
                    UnfollowerTracker.onAppForegrounded();
                }
            }
            @Override public void onActivityResumed(Activity a) { updateTop(a); }
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {
                int rem = sStartedActivities.decrementAndGet();
                if (rem <= 0) {
                    sStartedActivities.set(0);
                    if (a == null || !a.isChangingConfigurations()) {
                        sWasBackgrounded = true;
                    }
                }
            }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {
                Activity cur = sTopActivity.get();
                if (cur == a) sTopActivity = new WeakReference<>(null);
            }
        });
    }

    private static void updateTop(Activity a) {
        if (a != null && !a.isFinishing() && !a.isDestroyed()) {
            sTopActivity = new WeakReference<>(a);
        }
    }

    public static Context getContext() {
        return sApp;
    }

    public static Activity getTopActivity() {
        Activity a = sTopActivity.get();
        if (a != null && !a.isFinishing() && !a.isDestroyed()) {
            return a;
        }
        return null;
    }

    public static void runOnMain(Runnable r) {
        if (r == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
        } else {
            MAIN_HANDLER.post(r);
        }
    }

    public static void toast(final String msg) {
        if (msg == null) return;
        runOnMain(() -> {
            Context ctx = getTopActivity();
            if (ctx == null) ctx = sApp;
            if (ctx != null) {
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    public static void ensureNotificationChannels(Context ctx) {
        if (ctx == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (nm.getNotificationChannel(DOWNLOAD_CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(
                        DOWNLOAD_CHANNEL_ID,
                        "Instander Downloads",
                        NotificationManager.IMPORTANCE_LOW
                );
                ch.setDescription("Media download progress and completion notifications");
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        } catch (Throwable ignored) {}
    }
}
