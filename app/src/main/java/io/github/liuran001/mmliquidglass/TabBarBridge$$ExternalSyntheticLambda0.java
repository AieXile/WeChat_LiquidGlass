package io.github.liuran001.mmliquidglass;

import io.github.libxposed.api.XposedInterface;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class TabBarBridge$$ExternalSyntheticLambda0 implements LiquidGlassModule.AfterCallback {
    public final /* synthetic */ boolean f$0;

    public /* synthetic */ TabBarBridge$$ExternalSyntheticLambda0(boolean z) {
        this.f$0 = z;
    }

    @Override // io.github.liuran001.mmliquidglass.LiquidGlassModule.AfterCallback
    public final void after(XposedInterface.Chain chain) throws Throwable {
        TabBarBridge.lambda$install$0(this.f$0, chain);
    }
}
