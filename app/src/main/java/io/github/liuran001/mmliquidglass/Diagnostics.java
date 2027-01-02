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

    static String state(android.os.Bundle data) {
        return "底栏切换 Hook " + data.getInt("hooks")
                + "，" + (data.getInt("theme") == 32 ? "深色" : "浅色")
                + "，底栏 " + (data.getBoolean("tabs") ? TabTint.label(data.getInt("tint")) : "关闭")
                + "，聊天栏 " + (data.getBoolean("chat") ? "开" : "关")
                + "，名称胶囊 " + (data.getBoolean("titleCapsule") ? "开" : "关");
    }

    static String line(DiagnosticEvent event, android.os.Bundle data) {
        String time = data.getString("time", "");
        if (!time.matches("[0-9 :\\-]{19}")) time = now();
        String raw = data.getString("detail", "");
        String detail = event.tree() ? DiagnosticJournal.clean(raw) : DiagnosticJournal.detail(raw);
        String result = time + " " + data.getString("sequence") + " " + event.name() + " " + event.label;
        if (event == DiagnosticEvent.ATTACHED || event == DiagnosticEvent.MISSING) {
            result += data.getBoolean("exact") ? "，类名匹配" : "，结构候选 " + data.getInt("matches");
        }
        if (data.getInt("width") > 0) result += " " + data.getInt("width") + "×" + data.getInt("height");
        return detail.isEmpty() ? result : result + " · " + detail;
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("diagnostics", Context.MODE_PRIVATE);
    }

    static String now() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());
    }

    // Android replaces the install directory on package replacement. Keep
    // paths private and avoid reading hundreds of MB on each callback.
    static String build(PackageInfo info) {
        String identity = version(info) + "|" + info.lastUpdateTime + "|" + info.applicationInfo.sourceDir
                + "|" + Arrays.toString(info.splitNames) + "|" + Arrays.toString(info.applicationInfo.splitSourceDirs)
                + "|" + BuildConfig.VERSION_NAME + "/" + BuildConfig.VERSION_CODE;
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(
                    identity.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static String build(Context context, String pkg) {
        try {
            return build(context.getPackageManager().getPackageInfo(pkg, 0));
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return "";
        }
    }

    static String version(PackageInfo info) {
        long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
        return info.versionName + " (" + code + ")";
    }

    static String failures(Context context) {
        SharedPreferences prefs = prefs(context);
        StringBuilder text = new StringBuilder(prefs.getString("frameworkFailure", ""));
        if (text.length() > 0) text.append('\n');
        for (HostApp app : new HostApp[]{HostApp.WECHAT, HostApp.QQ}) {
            String last = prefs.getString(app.pkg + "failure", null);
            if (last != null && build(context, app.pkg).equals(prefs.getString(app.pkg + "build", null))) {
                text.append(app == HostApp.WECHAT ? "微信" : "QQ").append(" · ").append(last).append('\n');
            }
        }
        return text.toString().trim();
    }

    static String environment(Context context) {
        return "LiquidGlass " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")" + "\n" + Build.MANUFACTURER
                + " " + Build.MODEL + " · Android " + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT
                + "\n" + Build.DISPLAY;
    }

    static String describe(PackageInfo info) {
        StringBuilder text = new StringBuilder(info.packageName).append(" ").append(version(info))
                .append("\nsplit ").append(info.splitNames == null || info.splitNames.length == 0
                        ? "无" : Arrays.toString(info.splitNames))
                .append(" · 热更新未知\nbase SHA-256 ").append(sha256(info.applicationInfo.sourceDir));
        String[] paths = info.applicationInfo.splitSourceDirs;
        if (paths != null) for (int i = 0; i < paths.length; i++) {
            text.append("\nsplit[").append(i).append("] SHA-256 ").append(sha256(paths[i]));
        }
        return text.toString();
    }

    static String collect(Context context, String framework) {
        StringBuilder text = new StringBuilder(environment(context))
                .append("\n").append(now()).append("\n").append(framework);
        SharedPreferences prefs = prefs(context);
        Set<String> areas = new LinkedHashSet<>();
        for (DiagnosticEvent event : DiagnosticEvent.values()) if (!event.tree()) areas.add(event.area);
        for (HostApp app : new HostApp[]{HostApp.WECHAT, HostApp.QQ}) {
            text.append("\n\n");
            String current;
            try {
                PackageInfo info = context.getPackageManager().getPackageInfo(app.pkg, 0);
                current = build(info);
                text.append(describe(info));
                CapabilityStore.Snapshot cap=CapabilityStore.snapshot(context,app.pkg);
                text.append("\nCapability bridge: ").append(cap.status)
                        .append(" | visibility=").append(cap.visibility)
                        .append(" | tabs=").append(cap.tabs).append(" chat=").append(cap.chat)
                        .append(" | config=").append(AppearanceStore.snapshot(context,app.pkg).initialized);

            } catch (PackageManager.NameNotFoundException | RuntimeException e) {
                text.append(app.pkg).append(" 未安装或不可见");
                continue;
            }
            java.util.Map<String, ?> snapshot = prefs.getAll();
            if (!current.equals(snapshot.get(app.pkg + "build"))) {
                text.append("\n当前构建未收到记录。请复现后在宿主设置中复制「LiquidGlass 适配诊断」。");
                continue;
            }
            if (!snapshot.containsKey(app.pkg + "入口")) text.append("\n模块端未收到入口记录，无法判断是否命中。请复现后在")
                    .append(app == HostApp.QQ ? " QQ「主页底部导航栏设置」" : "微信「设置 → 聊天」")
                    .append("打开「LiquidGlass 适配诊断」复制本机记录。");
            String state = (String) snapshot.get(app.pkg + "state");
            if (state != null) text.append("\n最近状态 · ").append(state);
            for (String area : areas) {
                String value = (String) snapshot.get(app.pkg + area);
                if (value != null) text.append("\n").append(area).append(" · ").append(value);
            }
            String history = (String) snapshot.get(app.pkg + "history");
            if (history != null && !history.isEmpty()) text.append("\n最近事件（按发生时间查看）\n").append(history);
            text.append(trees(snapshot, app.pkg));
        }
        return text.toString();
    }

    static String trees(java.util.Map<String, ?> snapshot, String prefix) {
        StringBuilder result = new StringBuilder();
        for (DiagnosticEvent event : DiagnosticEvent.values()) {
            if (!event.tree()) continue;
            Object value = snapshot.get(prefix + event.area);
            if (value instanceof String) result.append("\n\n").append(event.area).append(" · ")
                    .append(((String) value).replace('|', '\n'));
        }
        return result.toString();
    }

    private static String hex(byte[] digest) {
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) hex.append(String.format(Locale.ROOT, "%02x", b & 255));
        return hex.toString();
    }

    private static String sha256(String path) {
        try (FileInputStream file = new FileInputStream(path)) {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[131072];
            int count;
            while ((count = file.read(buffer)) != -1) hash.update(buffer, 0, count);
            return hex(hash.digest());
        } catch (IOException | NoSuchAlgorithmException | SecurityException e) {
            return "读取失败";
        }
    }
}
