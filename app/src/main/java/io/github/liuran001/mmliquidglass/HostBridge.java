package io.github.liuran001.mmliquidglass;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;
import androidx.core.content.ContextCompat;
import java.util.concurrent.atomic.AtomicReference;

/** Module-initiated rendezvous for systems where a scoped host cannot resolve our provider.
 * The broadcast has no settings or diagnostics. The receiver requires our signature permission,
 * and the module independently authenticates the calling UID on every transaction. */
final class HostBridge {
    private static final String CONNECT = BuildConfig.APPLICATION_ID + ".CONNECT_V1";
    private static final String PERMISSION = BuildConfig.APPLICATION_ID + ".permission.DIAGNOSTIC_READ";
    private static final AtomicReference<IHostBridge> remote = new AtomicReference<>();
    private static BroadcastReceiver listener;

    private HostBridge() {}

    // Module process. Never start a stopped host or send to a manifest receiver.
    static void offer(Context context, String pkg) {
        if (!AppearanceProtocol.host(pkg)) return;
        Context app = context.getApplicationContext();
        Bundle extras = new Bundle();
        extras.putBinder("endpoint", new IHostBridge.Stub() {
            @Override public Bundle call(String method, String arg, Bundle data) {
                return DiagnosticProvider.dispatch(app, pkg, method, arg, data);
            }
        });
        try {
            app.sendBroadcast(new Intent(CONNECT).setPackage(pkg)
                    .addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY | Intent.FLAG_RECEIVER_FOREGROUND)
                    .putExtras(extras));
        } catch (RuntimeException denied) {
            Log.w("LiquidGlass", "Host connection unavailable: " + denied.getClass().getSimpleName());
        }
    }

    // Host process. Install once per application, independent of enabled features.
    static synchronized void listen(Context app) {
        if (listener != null || app == null || !AppearanceProtocol.host(app.getPackageName())) return;
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (!CONNECT.equals(intent.getAction()) || !app.getPackageName().equals(intent.getPackage())) return;
                Bundle extras = intent.getExtras();
                IBinder binder = extras == null ? null : extras.getBinder("endpoint");
                if (binder == null || !binder.isBinderAlive()) return;
                remote.set(IHostBridge.Stub.asInterface(binder));
                HostDiagnostics.onBridgeConnected(app);
                GlassConfig.requestSync();
            }
        };
        try {
            IntentFilter filter = new IntentFilter(CONNECT);
            ContextCompat.registerReceiver(app, receiver, filter, PERMISSION, null, ContextCompat.RECEIVER_EXPORTED);
            listener = receiver;
        } catch (RuntimeException denied) {
            Log.w("LiquidGlass", "Host listener unavailable: " + denied.getClass().getSimpleName());
        }
    }

    static synchronized void stopListening(Context app) {
        if (listener != null) {
            app.unregisterReceiver(listener);
            listener = null;
        }
        remote.set(null);
    }

    // Called exclusively on the existing host workers. Never retry a rejected request
    // through another endpoint. A dead module process falls back to the original provider.
    static Bundle call(Context app, String method, String arg, Bundle data) {
        IHostBridge endpoint = remote.get();
        if (endpoint != null) {
            try {
                return endpoint.call(method, arg, data);
            } catch (RemoteException dead) {
                remote.compareAndSet(endpoint, null);
            }
        }
        return app.getContentResolver().call(AppearanceStore.URI, method, arg, data);
    }
}
