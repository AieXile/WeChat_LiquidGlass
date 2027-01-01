package io.github.liuran001.mmliquidglass;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Alerts for already-discovered official releases, never downloads or performs extra checks. */
final class ReleaseNotifications {
    static final String ACTION_OPEN = "io.github.aiexile.liquidglass.action.OPEN_RELEASE";
    static final String TAG = "release_tag";
    private static final String CHANNEL = "release_available";
    private static final int ID = 497; // 496 belongs to the download foreground service.
    private static final long FRESH_MS = 6 * 60 * 60 * 1000L;
    private ReleaseNotifications() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("releases", Context.MODE_PRIVATE);
    }

    private static NotificationManager manager(Context c) {
        return c.getSystemService(NotificationManager.class);
    }

    static void ensureChannel(Context c) {
        NotificationManager nm = manager(c);
        if (nm == null || nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL, "版本更新", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("发现新的正式版本时提醒");
        nm.createNotificationChannel(channel);
    }

    static boolean hasRuntimePermission(Context c) {
        return Build.VERSION.SDK_INT < 33 ||
                c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean allowed(Context c) {
        try {
            ensureChannel(c);
            NotificationManager nm = manager(c);
            NotificationChannel channel = nm == null ? null : nm.getNotificationChannel(CHANNEL);
            return hasRuntimePermission(c) && nm != null && nm.areNotificationsEnabled() &&
                    channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        } catch (RuntimeException e) { return false; }
    }

    static String eligibleTag(Context c) {
        String tag = ReleaseCheck.available(c);
        return ReleaseNoticePolicy.eligible(tag, BuildConfig.VERSION_NAME,
                prefs(c).getStringSet("skipped_tags", Collections.emptySet())) ? tag : null;
    }

    static boolean freshSuccess(Context c) {
        long success = ReleaseCheck.lastSuccess(c);
        long age = System.currentTimeMillis() - success;
        return success > 0 && age >= 0 && age < FRESH_MS && ReleaseCheck.lastError(c) == null;
    }

    static boolean shouldExplainPermission(Context c) {
        return Build.VERSION.SDK_INT >= 33 && !hasRuntimePermission(c) && eligibleTag(c) != null
                && freshSuccess(c) && !prefs(c).getBoolean("notice_explained", false);
    }

    static void markExplained(Context c) { prefs(c).edit().putBoolean("notice_explained", true).apply(); }
    static boolean requested(Context c) { return prefs(c).getBoolean("notice_requested", false); }
    static void markRequested(Context c) {
        prefs(c).edit().putBoolean("notice_requested", true).putBoolean("notice_explained", true).apply();
    }

    static Intent settingsIntent(Context c) {
        ensureChannel(c);
        if (!hasRuntimePermission(c) || !manager(c).areNotificationsEnabled()) {
            return new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName());
        }
        return new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL);
    }

    static boolean accepts(Context c, Intent intent) {
        if (intent == null || !ACTION_OPEN.equals(intent.getAction())) return false;
        String tag = ReleaseNoticePolicy.key(eligibleTag(c));
        return tag != null && tag.equals(ReleaseNoticePolicy.key(intent.getStringExtra(TAG)));
    }

    /** Main-thread serialized. Permission/skip/installed-version changes reconcile stale notices.
     * Deduplication is recorded only after a successful NotificationManager.notify call. */
    static void reconcile(Context c, boolean allowPost) {
        try {
            SharedPreferences p = prefs(c);
            NotificationManager nm = manager(c);
            if (nm == null) return;
            String tag = eligibleTag(c);
            String version = ReleaseNoticePolicy.key(tag);
            boolean permitted = allowed(c);
            if (version == null || !version.equals(p.getString("notice_active", null)) || !permitted) {
                nm.cancel(ID);
                p.edit().remove("notice_active").apply();
            }
            Set<String> prior = p.getStringSet("notice_versions", Collections.emptySet());
            if (!ReleaseNoticePolicy.shouldPost(tag, prior, allowPost && freshSuccess(c), permitted)) return;
            Intent open = new Intent(c, SettingsActivity.class).setAction(ACTION_OPEN).putExtra(TAG, tag)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent launch = PendingIntent.getActivity(c, ID, open,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification notification = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(R.drawable.lg_update_notice)
                    .setContentTitle("LiquidGlass 有新版本")
                    .setContentText(tag + " · 点击查看更新")
                    .setContentIntent(launch).setAutoCancel(true).setOnlyAlertOnce(true)
                    .setCategory(Notification.CATEGORY_STATUS).build();
            nm.notify(ID, notification);
            if (!allowed(c)) return;
            Set<String> posted = new HashSet<>(prior == null ? Collections.emptySet() : prior);
            posted.add(version);
            p.edit().putStringSet("notice_versions", posted).putString("notice_active", version).apply();
        } catch (RuntimeException ignored) {
            // No dedup marker on denied/failed delivery. The app still shows the update card.
        }
    }
}
