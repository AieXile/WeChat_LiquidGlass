package io.github.liuran001.mmliquidglass;

import android.content.SharedPreferences;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class SettingsActivity$$ExternalSyntheticLambda2 implements Runnable {
    public final /* synthetic */ SettingsActivity f$0;
    public final /* synthetic */ int f$1;
    public final /* synthetic */ SharedPreferences f$2;
    public final /* synthetic */ boolean f$3;

    public /* synthetic */ SettingsActivity$$ExternalSyntheticLambda2(SettingsActivity settingsActivity, int i, SharedPreferences sharedPreferences, boolean z) {
        this.f$0 = settingsActivity;
        this.f$1 = i;
        this.f$2 = sharedPreferences;
        this.f$3 = z;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.m26lambda$load$1$iogithubliuran001mmliquidglassSettingsActivity(this.f$1, this.f$2, this.f$3);
    }
}
