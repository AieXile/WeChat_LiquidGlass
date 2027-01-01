package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

final class ReleaseCheck {
    private static final String REPOSITORY = "AieXile/" + SettingsActivity.PROJECT;
    static final String PAGE = "https://github.com/" + REPOSITORY + "/releases/latest";
    private static final String API = "https://api.github.com/repos/" + REPOSITORY + "/releases/latest";
    private static final Executor WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    // Only accessed on the main thread, shared by the two activities.
    static boolean checking;
    static boolean manualPending;

    private ReleaseCheck() {}

    private static SharedPreferences cache(Context app) {
        return app.getSharedPreferences("releases", Context.MODE_PRIVATE);
    }

    static String available(Context context) {
        String tag = cache(context).getString("tag", "");
        try {
            String installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
            return ReleaseVersion.newer(tag, installed) ? tag : null;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    static String latestTag(Context context) {
        String tag = cache(context).getString("tag", "");
        return ReleaseVersion.valid(tag) ? tag : null;
    }

    static String notes(Context context) { return cache(context).getString("notes", ""); }
    static long lastSuccess(Context context) { return cache(context).getLong("success", 0); }
    static String lastError(Context context) { return cache(context).getString("error", null); }

    static void check(Context context, boolean manual) {
        Context app = context.getApplicationContext();
        if (checking) {
            manualPending |= manual;
            SettingsActivity.updateRelease(null, false);
            return;
        }
        long now = System.currentTimeMillis();
        long age = now - cache(app).getLong("attempt", 0);
        if (!manual && age >= 0 && age < 6 * 60 * 60 * 1000L) return;
        checking = true;
        manualPending = manual;
        cache(app).edit().putLong("attempt", now).apply();
        SettingsActivity.updateRelease(null, false);
        WORKER.execute(() -> {
            String error;
            try {
                error = fetch(app);
            } catch (Exception e) {
                error = "未能连接 GitHub，请检查网络后重试。";
            }
            String result = error;
            SharedPreferences.Editor outcome=cache(app).edit();
            if(result==null) outcome.remove("error"); else outcome.putString("error",result);
            outcome.apply();
            MAIN.post(() -> {
                checking = false;
                ReleaseNotifications.reconcile(app, result == null);
                SettingsActivity.updateRelease(result, manualPending);
                ReleaseDownloads.INSTANCE.refresh(app);
            });
        });
    }

    // A fixed, anonymous GET. No diagnostics, device data or credentials are attached.
    private static String fetch(Context app) throws Exception {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(API).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(6000);
        connection.setReadTimeout(8000);
        connection.setUseCaches(false);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("User-Agent", "LiquidGlass-Android");
        try {
            int status = connection.getResponseCode();
            if (status == 404) return "未找到公开正式版。若仓库为私有，请登录 GitHub 后查看。";
            if (status == 403 || status == 429) return "GitHub 暂时限制了请求，请稍后重试。";
            if (status != 200) return "GitHub 暂时不可用（HTTP " + status + "）。";
            try (InputStream stream = connection.getInputStream()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int count;
                while ((count = stream.read(buf)) != -1) {
                    if (bytes.size() + count > 512 * 1024) throw new IOException("Release metadata too large");
                    bytes.write(buf, 0, count);
                }
                JSONObject json = new JSONObject(bytes.toString("UTF-8"));
                String tag = json.optString("tag_name");
                if (json.optBoolean("draft") || json.optBoolean("prerelease") || !ReleaseVersion.valid(tag))
                    return "无法识别 GitHub 正式版标签。";
                String notes = json.optString("body", "");
                if (notes.length() > 24000) notes = notes.substring(0, 24000);
                org.json.JSONArray assets = json.optJSONArray("assets");
                JSONObject selected = null;
                int eligible = 0;
                if (assets != null) for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null || !AssetRules.valid(tag, asset.optString("name"),
                            asset.optString("browser_download_url"), asset.optLong("size"),
                            asset.optLong("id"), asset.isNull("digest") ? "" : asset.optString("digest"))
                            || !"uploaded".equals(asset.optString("state"))) continue;
                    eligible++;
                    selected = asset;
                }
                SharedPreferences.Editor editor = cache(app).edit();
                if (eligible == 1) editor.putString("apk_asset", selected.toString());
                else editor.remove("apk_asset");
                editor.putString("tag", tag).putString("notes", notes)
                        .putLong("success", System.currentTimeMillis()).apply();
                return null;
            }
        } finally {
            connection.disconnect();
        }
    }
}
