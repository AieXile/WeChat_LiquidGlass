package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;

/** Facts from real host selectors only; a transport handshake never establishes a capability. */
final class CapabilityStore {
    static final String OBSERVE="capability_observed_v2", LEGACY_OBSERVE="capability_observed_v1";
    static final int TABS=0,CHAT=1;
    private static final String FILE="capability_observation_v2";
    private CapabilityStore(){}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(FILE,Context.MODE_PRIVATE);}

    // This identifier is embedded in the APK's dex. Both standalone and injected code
    // have the same value even if libxposed presents an aliased APK path/ApplicationInfo.
    // A different same-version build (or a different build variant) has a different ID.
    static String generation(){
        return CapabilityGate.token(BuildConfig.CAPABILITY_SOURCE_ID+"|"+BuildConfig.BUILD_TYPE+"|"
                +BuildConfig.VERSION_NAME+"/"+BuildConfig.VERSION_CODE);
    }
    static String hostIdentity(PackageInfo info){
        return CapabilityGate.hostIdentity(info.packageName,Diagnostics.version(info),
                info.firstInstallTime,info.lastUpdateTime);
    }
    static String hostIdentity(Context c,String pkg){
        try{return hostIdentity(c.getPackageManager().getPackageInfo(pkg,0));}
        catch(PackageManager.NameNotFoundException|RuntimeException denied){return "";}
    }
    // Store observations against the standalone app's current installation, not against
    // whatever pathname the framework used to load code into the host process.
    private static String moduleIdentity(Context c){
        String installed=Diagnostics.build(c,BuildConfig.APPLICATION_ID);
        return installed.isEmpty()?"":CapabilityGate.token(installed+"|"+generation());
    }
    static boolean valid(Bundle b){
        if(b==null||b.size()!=3||!(b.get("mask") instanceof Integer)
                ||!(b.get("host") instanceof String)||!(b.get("generation") instanceof String))return false;
        return CapabilityGate.validPayload(b.getInt("mask"),b.getString("host"),b.getString("generation"));
    }
    static Bundle response(CapabilityGate.Report code){
        Bundle ack=new Bundle();ack.putBoolean("stored",CapabilityGate.accepts(code));
        ack.putString("status",code.name());return ack;
    }
    /** Only called after exact host/Binder authentication. Store bounded enum status, not payload. */
    static Bundle observe(Context c,String pkg,Bundle b,boolean legacy){
        if(!AppearanceProtocol.host(pkg))return null;
        String host=hostIdentity(c,pkg),module=moduleIdentity(c);
        CapabilityGate.Report status=legacy?CapabilityGate.Report.LEGACY:
                !valid(b)?CapabilityGate.Report.INVALID:
                host.isEmpty()||module.isEmpty()?CapabilityGate.Report.HOST_MISMATCH:
                CapabilityGate.evaluate(b.getInt("mask"),b.getString("host"),b.getString("generation"),host,generation());
        SharedPreferences p=prefs(c);
        boolean current=CapabilityGate.current(host,module,p.getString(pkg+".host",null),p.getString(pkg+".module",null));
        SharedPreferences.Editor e=p.edit().putString(pkg+".status",status.name())
                .putString(pkg+".statusHost",host).putString(pkg+".statusModule",module);
        if(CapabilityGate.accepts(status)){
            if(!current)e.putString(pkg+".host",host).putString(pkg+".module",module)
                    .remove(pkg+".0").remove(pkg+".1");
            long now=System.currentTimeMillis();
            int mask=b.getInt("mask");
            for(int f=0;f<=CHAT;f++)if((mask&(1<<f))!=0)e.putLong(pkg+"."+f,now);
        }
        if(!e.commit())return response(CapabilityGate.Report.STORAGE_FAILED);
        return response(status);
    }

    static final class Snapshot {
        final boolean installed,stale,tabs,chat;
        final String version,visibility;
        final long tabsAt,chatAt;
        final CapabilityGate.Report status;
        Snapshot(boolean i,boolean s,String v,long t,long c,CapabilityGate.Report r,String vis){
            installed=i;stale=s;version=v;tabsAt=t;chatAt=c;tabs=t>0;chat=c>0;status=r;visibility=vis;
        }
    }
    static Snapshot snapshot(Context c,String pkg){
        try{
            if(!AppearanceProtocol.host(pkg))return absent();
            PackageInfo info=c.getPackageManager().getPackageInfo(pkg,0);
            String host=hostIdentity(info),module=moduleIdentity(c);
            SharedPreferences p=prefs(c);
            String prevHost=p.getString(pkg+".host",null),prevModule=p.getString(pkg+".module",null);
            boolean current=CapabilityGate.current(host,module,prevHost,prevModule);
            boolean statusCurrent=CapabilityGate.current(host,module,p.getString(pkg+".statusHost",null),
                    p.getString(pkg+".statusModule",null));
            return new Snapshot(true,!current&&(prevHost!=null||prevModule!=null),Diagnostics.version(info),
                    current?p.getLong(pkg+".0",0):0,current?p.getLong(pkg+".1",0):0,
                    statusCurrent?CapabilityGate.parseReport(p.getString(pkg+".status",null)):CapabilityGate.Report.NONE,
                    p.getString(pkg+".visibility","none"));
        }catch(PackageManager.NameNotFoundException|RuntimeException denied){return absent();}
    }
    private static Snapshot absent(){return new Snapshot(false,false,"",0,0,CapabilityGate.Report.NONE,"none");}
}
