package io.github.liuran001.mmliquidglass;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;

// Write-only. ContentProvider verifies the calling package against the Binder UID.
public final class DiagnosticProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public Bundle call(String method, String arg, Bundle data) {
        HostApp app = HostApp.forPackage(getCallingPackage());
        if (app == null || data == null) return null;
        long token = Binder.clearCallingIdentity();
        try {
            DiagnosticEvent event = DiagnosticEvent.valueOf(method);
            Context context = getContext();
            String version = Diagnostics.version(context, app.pkg);
            String state = "切换 Hook " + data.getInt("hooks")
                    + "，" + (data.getInt("theme") == 32 ? "深色" : "浅色")
                    + "，底栏 " + (data.getBoolean("tabs") ? TabTint.label(data.getInt("tint")) : "关闭")
                    + (app == HostApp.WECHAT ? "，聊天栏 " + (data.getBoolean("chat") ? "开" : "关") : "");
            String result = Diagnostics.now() + " · " + version + " · " + event.label;
            if (event == DiagnosticEvent.ATTACHED || event == DiagnosticEvent.MISSING) {
                result += data.getBoolean("exact") ? "，类名匹配" : "，结构候选 " + data.getInt("matches");
            }
            if (data.getInt("width") > 0) result += "，" + data.getInt("width") + "×" + data.getInt("height");
            SharedPreferences.Editor editor = Diagnostics.prefs(context).edit();
            editor.putString(app.pkg + "state", state);
            editor.putString(app.pkg + event.area, result);
            if (event.failure) editor.putString(app.pkg + "failure", event.area + " · " + result
                    + "\n" + state + "\n" + Diagnostics.environment(context));
            editor.apply();
            return Bundle.EMPTY;
        } catch (RuntimeException invalid) {
            return null;
        } finally {
            Binder.restoreCallingIdentity(token);
        }
    }

    @Override public Cursor query(Uri uri, String[] fields, String where, String[] args, String order) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String where, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String where, String[] args) { return 0; }
}
