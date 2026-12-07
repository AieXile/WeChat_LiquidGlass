package io.github.liuran001.mmliquidglass;

import io.github.libxposed.api.XposedInterface;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class LiquidGlassModule$$ExternalSyntheticLambda2 implements XposedInterface.Hooker {
    public final /* synthetic */ HostApp f$0;

    public /* synthetic */ LiquidGlassModule$$ExternalSyntheticLambda2(HostApp hostApp) {
        this.f$0 = hostApp;
    }

    public final Object intercept(XposedInterface.Chain chain) throws Throwable {
        return LiquidGlassModule.lambda$onModuleLoaded$2(this.f$0, chain);
    }
}
