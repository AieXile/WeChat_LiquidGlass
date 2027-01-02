package io.github.liuran001.mmliquidglass;

/** Pure home visibility policy: an unobserved or unknown control is never a default-on switch. */
final class CapabilityGate {
    enum State { FRAMEWORK_OFF, SCOPE_UNKNOWN, NOT_INSTALLED, OUT_OF_SCOPE, STALE, NOT_OBSERVED, CONFIG_UNKNOWN, READY }
    static State state(boolean connected,boolean scopeKnown,boolean installed,boolean scoped,
                       boolean stale,boolean observed,boolean configKnown){
        if(!connected)return State.FRAMEWORK_OFF;
        if(!scopeKnown)return State.SCOPE_UNKNOWN;
        if(!installed)return State.NOT_INSTALLED;
        if(!scoped)return State.OUT_OF_SCOPE;
        if(stale)return State.STALE;
        if(!observed)return State.NOT_OBSERVED;
        if(!configKnown)return State.CONFIG_UNKNOWN;
        return State.READY;
    }
    static boolean current(String host,String module,String savedHost,String savedModule){
        return host!=null&&!host.isEmpty()&&module!=null&&!module.isEmpty()
                &&host.equals(savedHost)&&module.equals(savedModule);
    }
    enum Report { NONE, CONNECTED, OBSERVED, LEGACY, MODULE_MISMATCH, HOST_MISMATCH, INVALID, STORAGE_FAILED, UNAVAILABLE }
    static boolean digest(String value){return value!=null&&value.matches("[0-9a-f]{64}");}
    static boolean validPayload(int mask,String host,String generation){
        return mask>=0&&mask<=3&&digest(host)&&digest(generation);
    }
    static Report evaluate(int mask,String reportedHost,String reportedCode,String actualHost,String actualCode){
        if(!validPayload(mask,reportedHost,reportedCode))return Report.INVALID;
        if(!reportedCode.equals(actualCode))return Report.MODULE_MISMATCH;
        if(!reportedHost.equals(actualHost))return Report.HOST_MISMATCH;
        return mask==0?Report.CONNECTED:Report.OBSERVED;
    }
    static boolean accepts(Report status){return status==Report.CONNECTED||status==Report.OBSERVED;}
    static boolean needsReload(Report report, boolean frameworkStale) {
        return report == Report.LEGACY || report == Report.MODULE_MISMATCH
                || (frameworkStale && report == Report.NONE);
    }
    static boolean mainTarget(String pkg, int uid, String process, int targetUid) {
        return uid > 0 && uid == targetUid && pkg != null && pkg.equals(process);
    }
    // Fixed supported package, same Android user; never clear data.
    static String restartCommand(String pkg, int moduleUid, int targetUid) {
        if (!("com.tencent.mm".equals(pkg) || "com.tencent.mobileqq".equals(pkg))
                || moduleUid < 10000 || targetUid < 10000 || moduleUid / 100000 != targetUid / 100000)
            return null;
        return "am force-stop --user " + (moduleUid / 100000) + " " + pkg;
    }
    static String restartAndLaunchCommand(String pkg, int moduleUid, int targetUid, String componentPackage, String cls) {
        String stop = restartCommand(pkg, moduleUid, targetUid);
        if (stop == null || !pkg.equals(componentPackage) || cls == null
                || !cls.matches("[A-Za-z0-9_.$]+")) return null;
        int user = moduleUid / 100000;
        return "if [ \"$(/system/bin/id -u)\" != 0 ]; then exit 71; fi; "
                + "/system/bin/" + stop + " >/dev/null 2>&1 || exit 72; "
                + "/system/bin/am start --user " + user + " -a android.intent.action.MAIN "
                + "-c android.intent.category.LAUNCHER -n '" + pkg + "/" + cls + "' >/dev/null 2>&1 || exit 73; exit 0";
    }
    static String hostIdentity(String pkg,String version,long firstInstall,long lastUpdate){
        if(pkg==null||pkg.isEmpty()||version==null||version.isEmpty()||firstInstall<=0||lastUpdate<=0)return "";
        return token(pkg+"|"+version+"|"+firstInstall+"|"+lastUpdate);
    }
    static Report parseReport(String value){
        try{return Report.valueOf(value);}catch(IllegalArgumentException|NullPointerException invalid){return Report.NONE;}
    }
    static String token(String identity){
        if(identity==null||identity.isEmpty())return "";
        try{
            byte[] bytes=java.security.MessageDigest.getInstance("SHA-256")
                    .digest(identity.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb=new StringBuilder(64);
            for(byte b:bytes)sb.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            return sb.toString();
        }catch(java.security.NoSuchAlgorithmException impossible){return "";}
    }
    private CapabilityGate(){}
}
