package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

final class Diagnostics {
    private Diagnostics() {}

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("diagnostics", Context.MODE_PRIVATE);
    }

    static String now() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());
    }

    static String version(Context context, String pkg) {
        try {
            return version(context.getPackageManager().getPackageInfo(pkg, 0));
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return "未安装或不可见";
        }
    }

    private static String version(PackageInfo info) {
        long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
        return info.versionName + " (" + code + ")";
    }

    static String failures(Context context) {
        SharedPreferences prefs = prefs(context);
        StringBuilder text = new StringBuilder(prefs.getString("frameworkFailure", ""));
        if (text.length() > 0) text.append('\n');
        for (HostApp app : new HostApp[]{HostApp.WECHAT, HostApp.QQ}) {
            String last = prefs.getString(app.pkg + "failure", null);
            if (last != null) text.append(app == HostApp.WECHAT ? "微信" : "QQ")
                    .append(" · ").append(last).append('\n');
        }
        return text.toString().trim();
    }

    static String environment(Context context) {
        return "LiquidGlass " + version(context, context.getPackageName()) + "\n" + Build.MANUFACTURER
                + " " + Build.MODEL + " · Android " + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT
                + "\n" + Build.DISPLAY;
    }

    static String collect(Context context, String framework) {
        StringBuilder text = new StringBuilder(environment(context))
                .append("\n").append(now()).append("\n").append(framework);
        SharedPreferences prefs = prefs(context);
        Set<String> areas = new LinkedHashSet<>();
        for (DiagnosticEvent event : DiagnosticEvent.values()) areas.add(event.area);
        for (HostApp app : new HostApp[]{HostApp.WECHAT, HostApp.QQ}) {
            text.append("\n\n").append(app.pkg);
            try {
                PackageInfo info = context.getPackageManager().getPackageInfo(app.pkg, 0);
                text.append(" ").append(version(info))
                        .append("\nsplit ").append(info.splitNames == null || info.splitNames.length == 0 ? "无" : Arrays.toString(info.splitNames))
                        .append(" · 热更新未知\nbase SHA-256 ").append(sha256(info.applicationInfo.sourceDir));
            } catch (PackageManager.NameNotFoundException | RuntimeException e) {
                text.append(" 未安装或不可见");
            }
            if (!prefs.contains(app.pkg + "入口")) text.append("\n尚未收到页面回调");
            String state = prefs.getString(app.pkg + "state", null);
            if (state != null) text.append("\n最近状态 · ").append(state);
            for (String area : areas) {
                String value = prefs.getString(app.pkg + area, null);
                if (value != null) text.append("\n").append(area).append(" · ").append(value);
            }
        }
        return text.toString();
    }

    private static String sha256(String path) {
        try (FileInputStream file = new FileInputStream(path)) {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[131072];
            int count;
            while ((count = file.read(buffer)) != -1) hash.update(buffer, 0, count);
            StringBuilder hex = new StringBuilder();
            for (byte b : hash.digest()) hex.append(String.format(Locale.ROOT, "%02x", b & 255));
            return hex.toString();
        } catch (IOException | NoSuchAlgorithmException | SecurityException e) {
            return "读取失败";
        }
    }
}
