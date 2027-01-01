package io.github.liuran001.mmliquidglass;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Clean obsolete updater-owned artifacts and notice after this module is replaced. */
public final class ReleasePackageReplacedReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            ReleaseNotifications.reconcile(context, false);
            ReleaseDownloads.INSTANCE.cleanupInstalled(context);
        }
    }
}
