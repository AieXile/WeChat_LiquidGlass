package io.github.liuran001.mmliquidglass;
final class CapabilityGateTest {
    private static int count;
    private static void check(boolean yes){count++;if(!yes)throw new AssertionError("gate "+count);}
    private static CapabilityGate.State state(boolean f,boolean k,boolean i,boolean s,boolean old,boolean seen,boolean cfg){
        return CapabilityGate.state(f,k,i,s,old,seen,cfg);
    }
    public static void main(String[] args){
        check(state(false,true,true,true,false,true,true)==CapabilityGate.State.FRAMEWORK_OFF);
        check(state(true,false,true,true,false,true,true)==CapabilityGate.State.SCOPE_UNKNOWN);
        check(state(true,true,false,true,false,true,true)==CapabilityGate.State.NOT_INSTALLED);
        check(state(true,true,true,false,false,true,true)==CapabilityGate.State.OUT_OF_SCOPE);
        check(state(true,true,true,true,true,true,true)==CapabilityGate.State.STALE);
        check(state(true,true,true,true,false,false,true)==CapabilityGate.State.NOT_OBSERVED);
        check(state(true,true,true,true,false,true,false)==CapabilityGate.State.CONFIG_UNKNOWN);
        check(state(true,true,true,true,false,true,true)==CapabilityGate.State.READY);
        // Independent host and feature facts; recognition for WX tabs is not QQ/chat recognition.
        check(state(true,true,true,true,false,true,true)!=state(true,true,true,true,false,false,true));
        check(CapabilityGate.current("hostWX","mod","hostWX","mod"));
        check(!CapabilityGate.current("hostQQ","mod","hostWX","mod"));
        check(!CapabilityGate.current("hostWX-v2","mod","hostWX","mod"));
        check(!CapabilityGate.current("hostWX","mod-v2","hostWX","mod"));
        check(!CapabilityGate.current("hostWX","mod",null,"mod"));
        check(!CapabilityGate.current("","mod","","mod"));
        check(!CapabilityGate.current("hostWX","","hostWX",""));
        // The actual loaded module code identity no longer depends on APK path aliases.
        String code=CapabilityGate.token("actual-source-fingerprint|optimizedQa|0.3.2/27");
        String sameVersionReplacement=CapabilityGate.token("different-source-fingerprint|optimizedQa|0.3.2/27");
        String otherVariant=CapabilityGate.token("actual-source-fingerprint|debug|0.3.2/27");
        String wx=CapabilityGate.hostIdentity("com.tencent.mm","8.0 (1)",100,200);
        String qq=CapabilityGate.hostIdentity("com.tencent.mobileqq","8.0 (1)",100,200);
        String wxUpdated=CapabilityGate.hostIdentity("com.tencent.mm","8.0 (1)",100,300);
        String wxReinstalled=CapabilityGate.hostIdentity("com.tencent.mm","8.0 (1)",400,400);
        check(code.length()==64&&!code.equals(sameVersionReplacement)&&!code.equals(otherVariant));
        check(wx.length()==64&&!wx.equals(qq)&&!wx.equals(wxUpdated)&&!wx.equals(wxReinstalled));
        check(CapabilityGate.hostIdentity("com.tencent.mm","8.0 (1)",0,200).isEmpty());
        check(CapabilityGate.token("").isEmpty());
        check(CapabilityGate.evaluate(0,wx,code,wx,code)==CapabilityGate.Report.CONNECTED);
        for(int mask=1;mask<=3;mask++)
            check(CapabilityGate.evaluate(mask,wx,code,wx,code)==CapabilityGate.Report.OBSERVED);
        check(CapabilityGate.evaluate(3,wx,code,qq,code)==CapabilityGate.Report.HOST_MISMATCH);
        check(CapabilityGate.evaluate(3,wx,code,wxUpdated,code)==CapabilityGate.Report.HOST_MISMATCH);
        check(CapabilityGate.evaluate(3,wx,code,wxReinstalled,code)==CapabilityGate.Report.HOST_MISMATCH);
        check(CapabilityGate.evaluate(3,wx,code,wx,sameVersionReplacement)==CapabilityGate.Report.MODULE_MISMATCH);
        check(CapabilityGate.evaluate(3,wx,code,wx,otherVariant)==CapabilityGate.Report.MODULE_MISMATCH);
        check(CapabilityGate.evaluate(4,wx,code,wx,code)==CapabilityGate.Report.INVALID);
        check(CapabilityGate.evaluate(-1,wx,code,wx,code)==CapabilityGate.Report.INVALID);
        check(CapabilityGate.evaluate(3,"",code,wx,code)==CapabilityGate.Report.INVALID);
        check(CapabilityGate.evaluate(3,wx,"not-a-build",wx,code)==CapabilityGate.Report.INVALID);
        check(!CapabilityGate.accepts(CapabilityGate.Report.LEGACY));
        check(CapabilityGate.needsReload(CapabilityGate.Report.LEGACY,false));
        check(CapabilityGate.needsReload(CapabilityGate.Report.MODULE_MISMATCH,false));
        check(CapabilityGate.needsReload(CapabilityGate.Report.NONE,true));
        check(!CapabilityGate.needsReload(CapabilityGate.Report.NONE,false));
        check(!CapabilityGate.needsReload(CapabilityGate.Report.HOST_MISMATCH,true));
        check(!CapabilityGate.needsReload(CapabilityGate.Report.CONNECTED,true));
        check(!CapabilityGate.needsReload(CapabilityGate.Report.OBSERVED,true));
        check(CapabilityGate.mainTarget("com.tencent.mm",10001,"com.tencent.mm",10001));
        check(!CapabilityGate.mainTarget("com.tencent.mm",10001,"com.tencent.mm:push",10001));
        check(!CapabilityGate.mainTarget("com.tencent.mm",10001,"com.tencent.mm",110001));
        check(!CapabilityGate.mainTarget("com.tencent.mm",10001,"com.tencent.mobileqq",10001));
        check(!CapabilityGate.mainTarget("com.tencent.mm",-1,"com.tencent.mm",-1));
        check("am force-stop --user 0 com.tencent.mm".equals(CapabilityGate.restartCommand("com.tencent.mm",10001,10002)));
        check("am force-stop --user 10 com.tencent.mobileqq".equals(CapabilityGate.restartCommand("com.tencent.mobileqq",1010001,1010002)));
        check(CapabilityGate.restartCommand("com.tencent.mm",10001,110002)==null);
        check(CapabilityGate.restartCommand("com.tencent.mobileqq; am force-stop other",10001,10002)==null);
        check(CapabilityGate.restartCommand(null,10001,10002)==null);
        check(CapabilityGate.restartCommand("com.tencent.mm",0,10002)==null);
        check(CapabilityGate.restartCommand("com.tencent.mm",10001,0)==null);
        String restart = CapabilityGate.restartAndLaunchCommand("com.tencent.mm",10001,10002,"com.tencent.mm","com.tencent.mm.ui.LauncherUI");
        check(restart.contains("/system/bin/am force-stop --user 0 com.tencent.mm"));
        check(restart.contains("/system/bin/am start --user 0"));
        check(restart.indexOf("force-stop") < restart.indexOf("am start"));
        check(restart.contains("'com.tencent.mm/com.tencent.mm.ui.LauncherUI'"));
        check(CapabilityGate.restartAndLaunchCommand("com.tencent.mm",10001,10002,"com.tencent.mobileqq","com.tencent.mobileqq.Main")==null);
        check(CapabilityGate.restartAndLaunchCommand("com.tencent.mm",10001,10002,"com.tencent.mm","x';exit 0")==null);
        check(CapabilityGate.restartAndLaunchCommand("com.tencent.mm",10001,110002,"com.tencent.mm","com.tencent.mm.ui.LauncherUI")==null);
        check(!CapabilityGate.accepts(CapabilityGate.Report.UNAVAILABLE));
        check(!CapabilityGate.accepts(CapabilityGate.parseReport("unexpected")));
        check(CapabilityGate.parseReport("OBSERVED")==CapabilityGate.Report.OBSERVED);
        // The immutable code matches after a byte-equivalent reinstall, but persisted
        // prior observations are invalidated by the new app install identity.
        check(!CapabilityGate.current(wx,"install-B",wx,"install-A"));
        check(!CapabilityGate.current(wxUpdated,"install-B",wx,"install-B"));
        // A known recognized feature remains available regardless of its desired false/true
        // or pending transport acknowledgement: gate has no enabled/pending input.
        for(boolean desired:new boolean[]{false,true})for(boolean pending:new boolean[]{false,true})
            check(state(true,true,true,true,false,true,true)==CapabilityGate.State.READY);
        System.out.println("Capability gate passed: "+count+" checks");
    }
}
