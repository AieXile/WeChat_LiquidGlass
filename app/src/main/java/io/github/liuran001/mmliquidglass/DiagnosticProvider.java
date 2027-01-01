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

    @Override public synchronized Bundle call(String method, String arg, Bundle data) {
        HostApp app = HostApp.forPackage(getCallingPackage());
        if (app == null || data == null) return null;
        long token = Binder.clearCallingIdentity();
        try {
            if (!"record".equals(method) || !DiagnosticJournal.valid(arg)) return null;
            Context context = getContext();
            android.content.pm.PackageInfo info = context.getPackageManager().getPackageInfo(app.pkg, 0);
            String build = Diagnostics.build(info);
            if (!build.equals(data.getString("build"))) return null;
            String[] fields = arg.split("\t");
            DiagnosticEvent event = DiagnosticEvent.valueOf(fields[0]);
            String state = fields[1], result = fields[2];
            SharedPreferences prefs = Diagnostics.prefs(context);
            boolean same = build.equals(prefs.getString(app.pkg + "build", null));
            String history = same ? prefs.getString(app.pkg + "history", "") : "";
            Bundle ack = new Bundle();
            ack.putBoolean("stored", true);
            // A previous response may have been lost after the write succeeded.
            for (String line : history.split("\n")) if (result.equals(line)) return ack;
            SharedPreferences.Editor editor = prefs.edit();
            if (!same) {
                for (DiagnosticEvent old : DiagnosticEvent.values()) editor.remove(app.pkg + old.area);
                editor.remove(app.pkg + "failure");
                editor.putString(app.pkg + "build", build);
            }
            if (event.tree()) {
                if (!same) editor.remove(app.pkg + "history");
            } else editor.putString(app.pkg + "history", DiagnosticEvent.append(history, result));
            editor.putString(app.pkg + "state", state);
            editor.putString(app.pkg + event.area, result);
            if (event.failure) editor.putString(app.pkg + "failure", Diagnostics.version(info) + " · "
                    + event.area + " · " + result + "\n" + state + "\n" + Diagnostics.environment(context));
            return editor.commit() ? ack : null;
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException invalid) {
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
