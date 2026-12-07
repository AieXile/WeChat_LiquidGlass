package io.github.liuran001.mmliquidglass;

import io.github.libxposed.service.XposedService;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class SettingsActivity$1$$ExternalSyntheticLambda0 implements Runnable {
    public final /* synthetic */ XposedService f$0;

    public /* synthetic */ SettingsActivity$1$$ExternalSyntheticLambda0(XposedService xposedService) {
        this.f$0 = xposedService;
    }

    @Override // java.lang.Runnable
    public final void run() {
        SettingsActivity.AnonymousClass1.lambda$onServiceBind$0(this.f$0);
    }
}
