package io.github.liuran001.mmliquidglass;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;

// Diagnostics are write-only. The appearance bridge accepts only its own authenticated host route.
public final class DiagnosticProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public Bundle call(String method, String arg, Bundle data) {
        try {
            return dispatch(getContext(), getCallingPackage(), method, arg, data);
        } catch (RuntimeException denied) {
            return null;
        }
    }

    // Serialize updates from the provider and the per-host Binder endpoint together.
    static synchronized Bundle dispatch(Context context, String pkg, String method, String arg, Bundle data) {
        if (!AppearanceStore.allowed(context, pkg, Binder.getCallingUid())) return null;
        HostApp app = HostApp.forPackage(pkg);
        if (app == null) return null;
        boolean legacy = CapabilityStore.LEGACY_OBSERVE.equals(method);
        boolean observe = legacy || CapabilityStore.OBSERVE.equals(method);
        boolean legacySync = AppearanceStore.LEGACY_SYNC.equals(method);
        boolean legacyAck = AppearanceStore.LEGACY_ACK.equals(method);
        boolean sync = AppearanceStore.SYNC.equals(method) || legacySync;
        boolean ackConfig = AppearanceStore.ACK.equals(method) || legacyAck;
        String reportedBuild = null;
        Bundle checked = null;
        try {
            if (observe || sync || ackConfig) {
                if (arg != null) return null;
                if (observe) {
                    if (!legacy && CapabilityStore.valid(data)) {
                        checked = new Bundle();
                        checked.putInt("mask", data.getInt("mask"));
                        checked.putString("host", data.getString("host"));
                        checked.putString("generation", data.getString("generation"));
                    }
                } else if (sync ? (!AppearanceStore.validSync(data)
                        || (legacySync && !AppearanceProtocol.validLegacySyncSize(data.size())))
                        : (!AppearanceStore.validAck(data) || (legacyAck &&
                        (data.containsKey("v"+AppearanceProtocol.OFFSET)||data.containsKey("r"+AppearanceProtocol.OFFSET))))) {
                    return null;
                }
            } else {
                if (!"record".equals(method) || !DiagnosticJournal.valid(arg) || data == null
                        || data.size() != 1) return null;
                reportedBuild = data.getString("build");
                if (reportedBuild == null) return null;
            }
        } catch (RuntimeException denied) {
            return null;
        }
        long token = Binder.clearCallingIdentity();
        try {
            if (observe) return CapabilityStore.observe(context, pkg, checked, legacy);
            if (sync) return AppearanceStore.sync(context, pkg, data);
            if (ackConfig) return AppearanceStore.ack(context, pkg, data);
            android.content.pm.PackageInfo info = context.getPackageManager().getPackageInfo(app.pkg, 0);
            String build = Diagnostics.build(info);
            if (!build.equals(reportedBuild)) return null;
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
            return observe ? CapabilityStore.response(CapabilityGate.Report.INVALID) : null;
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
