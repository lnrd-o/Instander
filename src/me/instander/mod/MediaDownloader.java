package me.instander.mod;

import android.app.Activity;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.graphics.drawable.ColorDrawable;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.instagram.api.schemas.VideoVersionIntf;
import com.instagram.common.typedurl.ImageUrl;
import com.instagram.model.mediasize.ExtendedImageUrl;
import com.instagram.model.mediasize.ImageInfo;
import com.instagram.model.mediasize.VideoUrlImpl;
import com.instagram.model.reels.ReelItem;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import lxshim._05uN;
import lxshim._05xE;
import lxshim._0U9b;
import lxshim._0gIt;
import lxshim._0jpJ;
import lxshim._0osi;

/**
 * Downloads Feed Posts, Carousels, Reels, Stories, and HD Profile Avatars via MediaStore,
 * showing live Android progress and tap-to-open completion notifications.
 */
public final class MediaDownloader {
    private static final String TAG = "Instander";
    public static final String STORY_DOWNLOAD_LABEL = "Download Story";
    private static final ExecutorService DL_EXECUTOR = Executors.newFixedThreadPool(2);
    private static final AtomicInteger NEXT_NOTIF_ID = new AtomicInteger(42000);
    private static final Map<_0gIt, Boolean> INJECTED_GIT_SHEETS =
            Collections.synchronizedMap(new WeakHashMap<_0gIt, Boolean>());
    private static final Map<_0U9b, Boolean> INJECTED_U9B_SHEETS =
            Collections.synchronizedMap(new WeakHashMap<_0U9b, Boolean>());
    private static volatile WeakReference<_0jpJ> sActiveStoryHelper = new WeakReference<>(null);

    private MediaDownloader() {}

    public static void recordActiveStory(_0jpJ helper) {
        if (helper != null) {
            sActiveStoryHelper = new WeakReference<>(helper);
        }
    }

    /**
     * Adds "Download Media" to Feed 3-dot sheet (LX/03z9.A07 -> LX/0gIt.A04).
     */
    public static void maybeAddFeedMenuOption(_0gIt sheetBuilder, Context ctx, _05uN media) {
        if (!ModConfig.isDownloadEnabled() || sheetBuilder == null || media == null) return;
        final Context resolvedCtx = resolveUiContext(ctx);
        if (resolvedCtx == null) return;
        if (INJECTED_GIT_SHEETS.put(sheetBuilder, Boolean.TRUE) != null) return;
        try {
            int iconRes = resolveDownloadIcon(resolvedCtx);
            sheetBuilder.A04(
                    resolvedCtx,
                    v -> {
                        dismissFeedSheet();
                        downloadMedia(resolvedCtx, media);
                    },
                    "Download Media",
                    iconRes
            );
            Log.i(TAG, "Injected Download Media into Feed bottom sheet");
        } catch (Throwable t) {
            Log.e(TAG, "Failed adding Feed menu download option", t);
        }
    }

    /**
     * Called when clicking Reels Viewer DOWNLOAD option (LX/0AF9 :pswitch_b47).
     */
    public static void onReelDownloadClick(Context ctx, _05uN media) {
        downloadMedia(ctx, media);
    }

    /**
     * Appends "Download Story" into ReelViewer options list (LX/0jpJ.A0r).
     */
    public static void maybeAppendStoryOption(List<CharSequence> options) {
        if (!ModConfig.isDownloadEnabled() || options == null) return;
        if (!options.contains(STORY_DOWNLOAD_LABEL)) {
            options.add(STORY_DOWNLOAD_LABEL);
        }
    }

    /**
     * Appends "Download Story" into CharSequence[] passed to LX/0jpJ.A01 dialog builder.
     */
    public static CharSequence[] appendStoryOptionToArray(CharSequence[] items) {
        if (!ModConfig.isDownloadEnabled() || items == null) return items;
        for (CharSequence c : items) {
            if (STORY_DOWNLOAD_LABEL.contentEquals(c)) {
                return items;
            }
        }
        CharSequence[] expanded = new CharSequence[items.length + 1];
        System.arraycopy(items, 0, expanded, 0, items.length);
        expanded[items.length] = STORY_DOWNLOAD_LABEL;
        return expanded;
    }

    /**
     * Wraps Story AlertDialog OnClickListener so tapping "Download Story" saves the current ReelItem.
     */
    public static DialogInterface.OnClickListener wrapStoryClickListener(
            final DialogInterface.OnClickListener orig,
            final _0jpJ helper,
            final CharSequence[] items) {
        if (!ModConfig.isDownloadEnabled() || items == null) return orig;
        return (dialog, which) -> {
            if (which >= 0 && which < items.length && STORY_DOWNLOAD_LABEL.contentEquals(items[which])) {
                try {
                    if (dialog != null) dialog.dismiss();
                } catch (Throwable ignored) {}
                ReelItem item = helper != null ? helper.A0C : null;
                Context ctx = helper != null ? helper.A00 : ModApp.getContext();
                if (item != null && item.A1A != null) {
                    downloadMedia(ctx, item.A1A);
                } else {
                    ModApp.toast("No downloadable story media found");
                }
                return;
            }
            if (orig != null) {
                orig.onClick(dialog, which);
            }
        };
    }

    /**
     * Injects "Download Story" into modern LX/0gIt story overflow sheets (LX/0jpJ.A0F / LX/050Q.A06).
     */
    public static void addStoryGItOption(
            Context ctx, _0gIt sheetBuilder, final ReelItem item, final _0jpJ helper) {
        recordActiveStory(helper);
        if (!ModConfig.isDownloadEnabled() || sheetBuilder == null) return;
        final Context resolvedCtx = resolveUiContext(ctx != null ? ctx : (helper != null ? helper.A00 : null));
        if (resolvedCtx == null) return;
        if (INJECTED_GIT_SHEETS.put(sheetBuilder, Boolean.TRUE) != null) return;
        try {
            int iconRes = resolveDownloadIcon(resolvedCtx);
            sheetBuilder.A04(
                    resolvedCtx,
                    v -> {
                        dismissFeedSheet();
                        ReelItem target = item != null ? item : (helper != null ? helper.A0C : null);
                        if (target != null && target.A1A != null) {
                            downloadMedia(resolvedCtx, target.A1A);
                        } else {
                            ModApp.toast("No downloadable story media found");
                        }
                    },
                    STORY_DOWNLOAD_LABEL,
                    iconRes
            );
            Log.i(TAG, "Injected Download Story into LX/0gIt story sheet");
        } catch (Throwable t) {
            Log.e(TAG, "Failed adding LX/0gIt story download option", t);
        }
    }

    /**
     * Injects "Download Story" into LX/0hMA / LX/0U9b story overflow sheets when built in LX/0hMA.<init>.
     */
    public static void maybeAddStoryU9bOption(_0U9b sheetBuilder) {
        if (sheetBuilder == null || !"ReelOptionsOverflowHelper".equals(sheetBuilder.A0B)) return;
        _0jpJ active = sActiveStoryHelper.get();
        addStorySheetOption(sheetBuilder, active);
    }

    /**
     * Injects "Download Story" into modern LX/0U9b story overflow sheets (LX/0jpJ.A0u / A0w / LX/0hMA).
     */
    public static void addStorySheetOption(_0U9b sheetBuilder, final _0jpJ helper) {
        if (helper != null) recordActiveStory(helper);
        if (!ModConfig.isDownloadEnabled() || sheetBuilder == null) return;
        if (INJECTED_U9B_SHEETS.put(sheetBuilder, Boolean.TRUE) != null) return;
        try {
            sheetBuilder.A0B(STORY_DOWNLOAD_LABEL, v -> {
                _0jpJ targetHelper = helper != null ? helper : sActiveStoryHelper.get();
                ReelItem item = targetHelper != null ? targetHelper.A0C : null;
                Context ctx = resolveUiContext(targetHelper != null && targetHelper.A00 != null
                        ? targetHelper.A00
                        : (v != null ? v.getContext() : null));
                dismissStoryDialog(targetHelper);
                if (item != null && item.A1A != null) {
                    downloadMedia(ctx, item.A1A);
                } else {
                    ModApp.toast("No downloadable story media found");
                }
            });
            Log.i(TAG, "Injected Download Story into LX/0U9b story sheet");
        } catch (Throwable t) {
            Log.e(TAG, "Failed adding LX/0U9b story download option", t);
        }
    }

    private static Context resolveUiContext(Context preferred) {
        if (preferred instanceof Activity) return preferred;
        Activity top = ModApp.getTopActivity();
        if (top != null) return top;
        return preferred != null ? preferred : ModApp.getContext();
    }

    private static int resolveDownloadIcon(Context ctx) {
        try {
            int id = ctx.getResources().getIdentifier("instagram_download_pano_outline_24", "drawable", ctx.getPackageName());
            if (id != 0) return id;
            id = ctx.getResources().getIdentifier("instagram_download_outline_24", "drawable", ctx.getPackageName());
            if (id != 0) return id;
        } catch (Throwable ignored) {}
        return android.R.drawable.stat_sys_download;
    }

    private static void dismissFeedSheet() {
        try {
            Activity act = ModApp.getTopActivity();
            if (act != null) {
                Class<?> sheetCls = Class.forName("X.03rH");
                Object sheet = sheetCls.getMethod("A00", Activity.class).invoke(null, act);
                if (sheet != null) {
                    sheetCls.getMethod("A0V").invoke(sheet);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void dismissStoryDialog(_0jpJ helper) {
        try {
            if (helper != null && helper.A02 != null) {
                helper.A02.onDismiss(null);
            }
        } catch (Throwable ignored) {}
        dismissFeedSheet();
    }

    /**
     * Dispatches Story option click when user taps "Download Story" (LX/0jpJ).
     */
    public static boolean onStoryOptionClick(Context ctx, String optionLabel, ReelItem reelItem) {
        if (!STORY_DOWNLOAD_LABEL.equals(optionLabel)) return false;
        if (reelItem == null || reelItem.A1A == null) {
            ModApp.toast("No downloadable story media found");
            return true;
        }
        downloadMedia(ctx, reelItem.A1A);
        return true;
    }

    /**
     * Attaches a long-press listener to Profile Avatar views for HD zoom + download.
     */
    public static void attachAvatarLongClick(View view, ImageUrl imageUrl, String username) {
        if (!ModConfig.isAvatarZoomEnabled() || view == null || imageUrl == null) return;
        String url = imageUrl.getUrl();
        if (url == null || url.isEmpty()) return;
        view.setLongClickable(true);
        view.setOnLongClickListener(v -> {
            Activity act = ModApp.getTopActivity();
            Context c = act != null ? act : v.getContext();
            openAvatarViewer(c, username, url);
            return true;
        });
    }

    public static void downloadMedia(Context ctx, _05uN media) {
        if (!ModConfig.isDownloadEnabled()) {
            ModApp.toast("Media downloader is disabled in settings");
            return;
        }
        Context appCtx = ctx != null ? ctx.getApplicationContext() : ModApp.getContext();
        if (appCtx == null || media == null || media.A09 == null) {
            ModApp.toast("Unable to resolve media");
            return;
        }
        _05xE data = media.A09;
        String username = extractUsername(data);
        String mediaId = data.A6r != null ? data.A6r : (data.AAH != null ? data.AAH : String.valueOf(System.currentTimeMillis()));
        List<MediaTarget> targets = collectTargets(data);
        if (targets.isEmpty()) {
            ModApp.toast("No downloadable URL found");
            return;
        }

        ModApp.toast(targets.size() > 1
                ? "Downloading " + targets.size() + " items..."
                : "Downloading media...");

        for (int i = 0; i < targets.size(); i++) {
            MediaTarget target = targets.get(i);
            String suffix = targets.size() > 1 ? "_" + (i + 1) : "";
            String ext = target.isVideo ? ".mp4" : ".jpg";
            String filename = sanitize(username) + "_" + sanitize(mediaId) + suffix + ext;
            enqueueDownload(appCtx, target.url, filename, username, target.isVideo);
        }
    }

    private static void enqueueDownload(Context ctx, String url, String filename, String username, boolean isVideo) {
        final int notifId = NEXT_NOTIF_ID.incrementAndGet();
        DL_EXECUTOR.execute(() -> {
            ModApp.ensureNotificationChannels(ctx);
            postProgressNotification(ctx, notifId, filename, 0, true);
            HttpURLConnection conn = null;
            try {
                URL u = new URL(url);
                conn = (HttpURLConnection) u.openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14)");
                conn.connect();

                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    postErrorNotification(ctx, notifId, filename, "HTTP " + code);
                    return;
                }

                int totalBytes = conn.getContentLength();
                String mimeType = isVideo ? "video/mp4" : "image/jpeg";
                SaveResult saved = writeToStorage(ctx, conn.getInputStream(), filename, username, isVideo, mimeType, totalBytes, notifId);
                if (saved != null && saved.uri != null) {
                    postCompleteNotification(ctx, notifId, filename, saved.uri, mimeType);
                } else {
                    postErrorNotification(ctx, notifId, filename, "Failed to write file");
                }
            } catch (Throwable t) {
                postErrorNotification(ctx, notifId, filename, t.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static SaveResult writeToStorage(
            Context ctx,
            InputStream rawIn,
            String filename,
            String username,
            boolean isVideo,
            String mimeType,
            int totalBytes,
            int notifId) throws Exception {
        String subFolder = "Instander";
        if (ModConfig.isDownloadFolderPerUser() && username != null && !username.isEmpty() && !"instagram".equals(username)) {
            subFolder = "Instander/" + sanitize(username);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentResolver resolver = ctx.getContentResolver();
            Uri collection = isVideo
                    ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            String baseDir = isVideo ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES;

            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
            values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, baseDir + "/" + subFolder);
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);

            Uri itemUri = resolver.insert(collection, values);
            if (itemUri == null) return null;

            try (InputStream in = new BufferedInputStream(rawIn);
                 OutputStream out = resolver.openOutputStream(itemUri)) {
                if (out == null) {
                    resolver.delete(itemUri, null, null);
                    return null;
                }
                copyStreamWithProgress(ctx, in, out, totalBytes, notifId, filename);
            } catch (Exception e) {
                resolver.delete(itemUri, null, null);
                throw e;
            }

            ContentValues ready = new ContentValues();
            ready.put(MediaStore.MediaColumns.IS_PENDING, 0);
            resolver.update(itemUri, ready, null, null);
            return new SaveResult(itemUri);
        } else {
            File baseDir = Environment.getExternalStoragePublicDirectory(
                    isVideo ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES);
            File dir = new File(baseDir, subFolder);
            if (!dir.exists()) dir.mkdirs();
            File target = new File(dir, filename);
            try (InputStream in = new BufferedInputStream(rawIn);
                 OutputStream out = new FileOutputStream(target)) {
                copyStreamWithProgress(ctx, in, out, totalBytes, notifId, filename);
            }
            MediaScannerConnection.scanFile(ctx, new String[]{target.getAbsolutePath()}, new String[]{mimeType}, null);
            return new SaveResult(Uri.fromFile(target));
        }
    }

    private static void copyStreamWithProgress(
            Context ctx, InputStream in, OutputStream out, int totalBytes, int notifId, String filename) throws Exception {
        byte[] buf = new byte[16384];
        long downloaded = 0;
        int lastPct = -1;
        int read;
        while ((read = in.read(buf)) != -1) {
            out.write(buf, 0, read);
            downloaded += read;
            if (totalBytes > 0) {
                int pct = (int) ((downloaded * 100L) / totalBytes);
                if (pct - lastPct >= 8 || pct == 100) {
                    lastPct = pct;
                    postProgressNotification(ctx, notifId, filename, pct, false);
                }
            }
        }
        out.flush();
    }

    private static void postProgressNotification(Context ctx, int notifId, String filename, int pct, boolean indeterminate) {
        if (!ModConfig.isDownloadNotificationsEnabled()) return;
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Notification.Builder b = buildNotification(ctx);
            b.setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle("Downloading " + filename)
                    .setContentText(indeterminate ? "Starting download..." : pct + "%")
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setProgress(100, pct, indeterminate);
            nm.notify("instander_dl", notifId, b.build());
        } catch (Throwable ignored) {}
    }

    private static void postCompleteNotification(Context ctx, int notifId, String filename, Uri fileUri, String mimeType) {
        if (!ModConfig.isDownloadNotificationsEnabled()) {
            ModApp.toast("Saved " + filename);
            return;
        }
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Intent viewIntent = new Intent(Intent.ACTION_VIEW);
            viewIntent.setDataAndType(fileUri, mimeType);
            viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(
                    ctx, notifId, viewIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder b = buildNotification(ctx);
            b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("Download complete")
                    .setContentText(filename + " (Tap to view)")
                    .setAutoCancel(true)
                    .setOngoing(false)
                    .setProgress(0, 0, false)
                    .setContentIntent(pi);
            nm.notify("instander_dl", notifId, b.build());
        } catch (Throwable ignored) {}
    }

    private static void postErrorNotification(Context ctx, int notifId, String filename, String reason) {
        if (!ModConfig.isDownloadNotificationsEnabled()) {
            ModApp.toast("Download failed: " + filename);
            return;
        }
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Notification.Builder b = buildNotification(ctx);
            b.setSmallIcon(android.R.drawable.stat_notify_error)
                    .setContentTitle("Download failed")
                    .setContentText(filename + (reason != null ? ": " + reason : ""))
                    .setAutoCancel(true)
                    .setOngoing(false)
                    .setProgress(0, 0, false);
            nm.notify("instander_dl", notifId, b.build());
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings("deprecation")
    private static Notification.Builder buildNotification(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Notification.Builder(ctx, ModApp.DOWNLOAD_CHANNEL_ID);
        }
        return new Notification.Builder(ctx);
    }

    public static void openAvatarViewer(Context ctx, String username, String url) {
        if (ctx == null || url == null || url.isEmpty()) return;
        Activity activity = ModApp.getTopActivity();
        if (activity == null) return;

        ModApp.runOnMain(() -> {
            try {
                Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
                dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
                if (dialog.getWindow() != null) {
                    dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
                }

                FrameLayout container = new FrameLayout(activity);
                ZoomableImageView imageView = new ZoomableImageView(activity);
                imageView.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                container.addView(imageView);

                LinearLayout bar = new LinearLayout(activity);
                bar.setOrientation(LinearLayout.HORIZONTAL);
                bar.setGravity(Gravity.CENTER);
                int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
                bar.setPadding(pad, pad, pad, pad * 2);
                FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
                bar.setLayoutParams(barLp);

                TextView saveBtn = createPillButton(activity, "Download HD Avatar", Color.parseColor("#E1306C"), v -> {
                    String name = (username != null && !username.isEmpty() ? username : "avatar")
                            + "_" + (System.currentTimeMillis() / 1000L) + ".jpg";
                    enqueueDownload(activity.getApplicationContext(), url, name, username, false);
                    ModApp.toast("Downloading HD avatar...");
                });
                TextView closeBtn = createPillButton(activity, "Close", Color.parseColor("#3F3F46"), v -> dialog.dismiss());
                bar.addView(saveBtn);
                bar.addView(closeBtn);
                container.addView(bar);

                dialog.setContentView(container);
                dialog.show();

                DL_EXECUTOR.execute(() -> {
                    Bitmap bmp = loadBitmap(url);
                    if (bmp != null) {
                        ModApp.runOnMain(() -> imageView.setImageBitmapFit(bmp));
                    } else {
                        ModApp.toast("Failed to load avatar preview");
                    }
                });
            } catch (Throwable ignored) {}
        });
    }

    private static Bitmap loadBitmap(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            return BitmapFactory.decodeStream(conn.getInputStream());
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static TextView createPillButton(Context ctx, String text, int color, View.OnClickListener onClick) {
        float d = ctx.getResources().getDisplayMetrics().density;
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(14f);
        tv.setBackgroundColor(color);
        int ph = Math.round(18 * d);
        int pv = Math.round(10 * d);
        tv.setPadding(ph, pv, ph, pv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Math.round(8 * d);
        lp.rightMargin = Math.round(8 * d);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(onClick);
        return tv;
    }

    private static List<MediaTarget> collectTargets(_05xE data) {
        List<MediaTarget> list = new ArrayList<>();
        if (data.A8I != null && !data.A8I.isEmpty()) {
            for (Object child : data.A8I) {
                if (child instanceof _05uN && ((_05uN) child).A09 != null) {
                    MediaTarget t = singleTarget(((_05uN) child).A09);
                    if (t != null) list.add(t);
                } else if (child instanceof _05xE) {
                    MediaTarget t = singleTarget((_05xE) child);
                    if (t != null) list.add(t);
                }
            }
        }
        if (list.isEmpty()) {
            MediaTarget t = singleTarget(data);
            if (t != null) list.add(t);
        }
        return list;
    }

    private static MediaTarget singleTarget(_05xE data) {
        String videoUrl = pickBestVideoUrl(data.AAB);
        if (videoUrl != null && !videoUrl.isEmpty()) {
            return new MediaTarget(videoUrl, true);
        }
        String photoUrl = pickBestPhotoUrl(data.A2w);
        if (photoUrl != null && !photoUrl.isEmpty()) {
            return new MediaTarget(photoUrl, false);
        }
        return null;
    }

    private static String pickBestVideoUrl(List<Object> versions) {
        if (versions == null || versions.isEmpty()) return null;
        String bestUrl = null;
        long bestArea = -1L;
        for (Object item : versions) {
            String url = null;
            int w = 0, h = 0;
            if (item instanceof VideoVersionIntf) {
                VideoVersionIntf vv = (VideoVersionIntf) item;
                url = vv.getUrl();
                Integer wi = vv.DqY();
                Integer hi = vv.C8e();
                w = wi != null ? wi : 0;
                h = hi != null ? hi : 0;
            } else if (item instanceof VideoUrlImpl) {
                VideoUrlImpl vu = (VideoUrlImpl) item;
                url = vu.getUrl();
                w = vu.A02;
                h = vu.A00;
            }
            if (url != null && !url.isEmpty()) {
                long area = (long) w * (long) h;
                if (bestUrl == null || area > bestArea) {
                    bestArea = area;
                    bestUrl = url;
                }
            }
        }
        return bestUrl;
    }

    private static String pickBestPhotoUrl(ImageInfo info) {
        if (info == null) return null;
        List<ExtendedImageUrl> candidates = info.BJf();
        if (candidates == null || candidates.isEmpty()) return null;
        String bestUrl = null;
        long bestArea = -1L;
        for (ExtendedImageUrl c : candidates) {
            if (c == null) continue;
            String url = c.getUrl();
            if (url == null || url.isEmpty()) continue;
            int w = c.A03 != null ? c.A03 : 0;
            int h = c.A04 != null ? c.A04 : 0;
            long area = (long) w * (long) h;
            if (bestUrl == null || area > bestArea) {
                bestArea = area;
                bestUrl = url;
            }
        }
        return bestUrl;
    }

    private static String extractUsername(_05xE data) {
        if (data.A36 != null) {
            if (data.A36.A08 != null && data.A36.A08.A7R != null && !data.A36.A08.A7R.isEmpty()) {
                return data.A36.A08.A7R;
            }
            try {
                String u = data.A36.A09();
                if (u != null && !u.isEmpty()) return u;
            } catch (Throwable ignored) {}
        }
        return "instagram";
    }

    private static String sanitize(String s) {
        if (s == null || s.isEmpty()) return "media";
        return s.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static final class MediaTarget {
        final String url;
        final boolean isVideo;
        MediaTarget(String url, boolean isVideo) { this.url = url; this.isVideo = isVideo; }
    }

    private static final class SaveResult {
        final Uri uri;
        SaveResult(Uri uri) { this.uri = uri; }
    }

    public static final class FeedDownloadOptionListener extends _0osi {
        private final Context ctx;
        private final _05uN media;

        public FeedDownloadOptionListener(Context ctx, _05uN media) {
            this.ctx = ctx;
            this.media = media;
        }

        @Override
        public boolean GUS(View view) {
            try {
                Activity act = ModApp.getTopActivity();
                if (act != null) {
                    Class<?> sheetCls = Class.forName("X.03rH");
                    Object sheet = sheetCls.getMethod("A00", Activity.class).invoke(null, act);
                    if (sheet != null) {
                        sheetCls.getMethod("A0V").invoke(sheet);
                    }
                }
            } catch (Throwable ignored) {}
            downloadMedia(ctx, media);
            return true;
        }
    }

    /**
     * Minimal pinch-to-zoom and pan ImageView for full-screen HD avatars.
     */
    private static final class ZoomableImageView extends ImageView {
        private final Matrix matrix = new Matrix();
        private final float[] values = new float[9];
        private final PointF last = new PointF();
        private final ScaleGestureDetector scaleDetector;
        private float currentScale = 1f;
        private boolean dragging = false;

        ZoomableImageView(Context ctx) {
            super(ctx);
            setScaleType(ScaleType.MATRIX);
            scaleDetector = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override
                public boolean onScale(ScaleGestureDetector d) {
                    float factor = d.getScaleFactor();
                    float next = currentScale * factor;
                    if (next < 0.7f) factor = 0.7f / currentScale;
                    if (next > 5.0f) factor = 5.0f / currentScale;
                    currentScale *= factor;
                    matrix.postScale(factor, factor, d.getFocusX(), d.getFocusY());
                    setImageMatrix(matrix);
                    return true;
                }
            });
        }

        void setImageBitmapFit(Bitmap bmp) {
            setImageBitmap(bmp);
            post(() -> {
                int vw = getWidth(), vh = getHeight();
                int bw = bmp.getWidth(), bh = bmp.getHeight();
                if (vw > 0 && vh > 0 && bw > 0 && bh > 0) {
                    float scale = Math.min((float) vw / bw, (float) vh / bh);
                    float dx = (vw - bw * scale) / 2f;
                    float dy = (vh - bh * scale) / 2f;
                    matrix.reset();
                    matrix.postScale(scale, scale);
                    matrix.postTranslate(dx, dy);
                    currentScale = 1f;
                    setImageMatrix(matrix);
                }
            });
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            scaleDetector.onTouchEvent(ev);
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    last.set(ev.getX(), ev.getY());
                    dragging = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (dragging && ev.getPointerCount() == 1 && !scaleDetector.isInProgress()) {
                        matrix.postTranslate(ev.getX() - last.x, ev.getY() - last.y);
                        last.set(ev.getX(), ev.getY());
                        setImageMatrix(matrix);
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    break;
            }
            return true;
        }
    }
}
