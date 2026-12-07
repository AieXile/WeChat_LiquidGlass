package io.github.liuran001.mmliquidglass;

import io.github.libxposed.service.XposedService;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class SettingsActivity$$ExternalSyntheticLambda5 implements Runnable {
    public final /* synthetic */ SettingsActivity f$0;
    public final /* synthetic */ XposedService f$1;
    public final /* synthetic */ int f$2;

    public /* synthetic */ SettingsActivity$$ExternalSyntheticLambda5(SettingsActivity settingsActivity, XposedService xposedService, int i) {
        this.f$0 = settingsActivity;
        this.f$1 = xposedService;
        this.f$2 = i;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.m28lambda$load$3$iogithubliuran001mmliquidglassSettingsActivity(this.f$1, this.f$2);
    }
}
