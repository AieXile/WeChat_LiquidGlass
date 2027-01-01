package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import java.util.Set;

/** Android 11+ applies package visibility to content-provider acquisition. A grant
 * to this single inert path makes the module discoverable to a scoped host using
 * public Android APIs, without any data-access permission or changing host manifests. */
final class BridgeVisibility {
    static final Uri URI=Uri.withAppendedPath(AppearanceStore.URI,"bridge-visibility");
    private BridgeVisibility(){}
    static void reconcile(Context c,Set<String> scope){
        if (scope == null) return;
        for(HostApp app:new HostApp[]{HostApp.WECHAT,HostApp.QQ}){
            if (scope.contains(app.pkg)) HostBridge.offer(c, app.pkg);
            if (Build.VERSION.SDK_INT < 30) continue;
            String status;
            try{
                if(scope.contains(app.pkg)){
                    c.getPackageManager().getApplicationInfo(app.pkg,0);
                    c.grantUriPermission(app.pkg,URI,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    status="granted";
                }else{
                    c.revokeUriPermission(app.pkg,URI,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    status="not_scoped";
                }
            }catch(android.content.pm.PackageManager.NameNotFoundException absent){status="not_installed";}
            catch(RuntimeException denied){status="failed";}
            CapabilityStore.prefs(c).edit().putString(app.pkg+".visibility",status).apply();
        }
    }
}
