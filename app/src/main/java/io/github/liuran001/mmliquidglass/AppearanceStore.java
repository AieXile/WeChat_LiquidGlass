package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.net.Uri;

/**
 * Canonical desired settings in the module's private sandbox. Host callers are restricted by the
 * provider to their own authenticated package. No other application receives this preference file.
 */
final class AppearanceStore {
    static final String SYNC = "appearance_sync_v2", ACK = "appearance_ack_v2";
    static final String LEGACY_SYNC = "appearance_sync_v1", LEGACY_ACK = "appearance_ack_v1";
    static final Uri URI = Uri.parse("content://" + BuildConfig.APPLICATION_ID + ".diagnostics");
    private static final String FILE = "appearance_bridge_v1";
    private AppearanceStore() {}

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
    static boolean allowed(Context context, String pkg, int uid) {
        if (!AppearanceProtocol.host(pkg)) return false;
        try {
            PackageManager pm = context.getPackageManager();
            if (pm.getApplicationInfo(pkg, 0).uid != uid) return false;
            String[] packages = pm.getPackagesForUid(uid);
            return packages != null && packages.length == 1 && pkg.equals(packages[0]);
        } catch (PackageManager.NameNotFoundException | RuntimeException denied) {
            return false;
        }
    }
    private static String base(String pkg, int key) { return AppearanceProtocol.namespace(pkg,key); }
    private static Object get(SharedPreferences p, String key) { return p.getAll().get(key); }
    private static void put(SharedPreferences.Editor e, String key, Object value) {
        if (value instanceof Boolean) e.putBoolean(key, (Boolean)value);
        else e.putInt(key, (Integer)value);
    }
    static void putValue(Bundle b, int key, Object value) {
        if (!AppearanceProtocol.valid(key, value)) throw new IllegalArgumentException("Invalid appearance value");
        if (value instanceof Boolean) b.putBoolean("v"+key, (Boolean)value);
        else b.putInt("v"+key, (Integer)value);
    }

    static final class Snapshot {
        final boolean tabs, chat, titleCapsule, initialized, pending, knownTabs, knownChat, knownColor, knownTitle, knownOffset;
        final int color, offsetDp;
        Snapshot(boolean tabs, boolean chat, int color, boolean initialized, boolean pending,
                 boolean knownTabs, boolean knownChat, boolean knownColor, boolean titleCapsule, boolean knownTitle,
                 int offsetDp, boolean knownOffset) {
            this.tabs=tabs;this.chat=chat;this.color=color;this.initialized=initialized;this.pending=pending;
            this.knownTabs=knownTabs;this.knownChat=knownChat;this.knownColor=knownColor;
            this.titleCapsule=titleCapsule;this.knownTitle=knownTitle;
            this.offsetDp=AppearanceProtocol.validOffset(offsetDp)?offsetDp:AppearanceProtocol.OFFSET_DEFAULT_DP;
            this.knownOffset=knownOffset;
        }
    }
    static synchronized Snapshot snapshot(Context c, String pkg) {
        if (!AppearanceProtocol.host(pkg)) throw new IllegalArgumentException("Unknown host");
        SharedPreferences p=prefs(c);
        String k0=base(pkg,0), k1=base(pkg,1), k2=base(pkg,2), title=base(pkg,AppearanceProtocol.TITLE);
        boolean pending=false;
        for (int i=0;i<AppearanceProtocol.COUNT;i++) {
            String k=base(pkg,i);
            if (p.contains(k) && p.getLong(k+".rev",0)!=p.getLong(k+".ack",0)) pending=true;
        }
        return new Snapshot(p.getBoolean(k0,true), p.getBoolean(k1,true), p.getInt(k2,0),
                p.getBoolean(pkg+".initialized",false),pending,p.contains(k0),p.contains(k1),p.contains(k2),
                p.getBoolean(title,false),p.contains(title),
                p.getInt(base(pkg,AppearanceProtocol.OFFSET),AppearanceProtocol.OFFSET_DEFAULT_DP),
                p.contains(base(pkg,AppearanceProtocol.OFFSET)));
    }
    static synchronized boolean setDesired(Context c, String pkg, String key, Object value) {
        int i=AppearanceProtocol.index(key);
        if(!AppearanceProtocol.host(pkg)||!AppearanceProtocol.valid(i,value)) return false;
        SharedPreferences p=prefs(c);String k=base(pkg,i);
        Object previous=get(p,k);
        if (value.equals(previous)) return true;
        SharedPreferences.Editor e=p.edit();put(e,k,value);
        e.putLong(k+".rev",AppearanceProtocol.next(p.getLong(k+".rev",0)));
        return e.commit();
    }
    static boolean validSync(Bundle input) {
        // A host still running 0.3.3 sends exactly three triples until it restarts.
        if(input==null || !AppearanceProtocol.validSyncSize(input.size())) return false;
        for(int i=0;i<input.size()/3;i++){
            if(!AppearanceProtocol.valid(i,input.get("v"+i)) || !(input.get("r"+i) instanceof Long)
                    || input.getLong("r"+i)<0 || !(input.get("d"+i) instanceof Boolean))return false;
        }
        return true;
    }
    /** Exact typed snapshot, known revisions and dirty bits. Incoming package selection is forbidden. */
    static synchronized Bundle sync(Context c,String pkg,Bundle input) {
        if (!AppearanceProtocol.host(pkg)||!validSync(input)) return null;
        SharedPreferences p=prefs(c);SharedPreferences.Editor e=p.edit();Bundle out=new Bundle();
        for(int i=0;i<input.size()/3;i++){
            String k=base(pkg,i);
            Object previous=get(p,k);long previousRev=p.getLong(k+".rev",0);
            AppearanceProtocol.Merge result=AppearanceProtocol.merge(i,previous,previousRev,input.get("v"+i),
                    input.getLong("r"+i),input.getBoolean("d"+i));
            if(previous==null || !previous.equals(result.value) || previousRev!=result.revision){
                put(e,k,result.value);e.putLong(k+".rev",result.revision);
            }
            putValue(out,i,result.value);out.putLong("r"+i,result.revision);
            out.putBoolean("a"+i,result.acceptedNativeEdit);
        }
        e.putBoolean(pkg+".initialized",true);
        return e.commit()?out:null;
    }
    static boolean validAck(Bundle input) {
        if(input==null||input.size()==0||input.size()>AppearanceProtocol.COUNT*2)return false;
        int fields=0;
        for(int i=0;i<AppearanceProtocol.COUNT;i++){
            if(!input.containsKey("v"+i)&&!input.containsKey("r"+i))continue;
            if(!AppearanceProtocol.valid(i,input.get("v"+i))||!(input.get("r"+i) instanceof Long)
                    ||input.getLong("r"+i)<=0)return false;
            fields+=2;
        }
        return fields==input.size();
    }
    static synchronized Bundle ack(Context c,String pkg,Bundle input) {
        if(!AppearanceProtocol.host(pkg)||!validAck(input))return null;
        SharedPreferences p=prefs(c);SharedPreferences.Editor e=p.edit();
        for(int i=0;i<AppearanceProtocol.COUNT;i++){
            if(!input.containsKey("v"+i))continue;
            String k=base(pkg,i);long observed=input.getLong("r"+i);
            if(AppearanceProtocol.acknowledge(i,get(p,k),p.getLong(k+".rev",0),input.get("v"+i),observed))
                e.putLong(k+".ack",observed);
        }
        Bundle out=new Bundle();out.putBoolean("stored",e.commit());return out;
    }
}
