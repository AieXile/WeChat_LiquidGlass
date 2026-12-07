package io.github.liuran001.mmliquidglass;

import android.content.SharedPreferences;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class SettingsActivity$$ExternalSyntheticLambda4 implements Runnable {
    public final /* synthetic */ SettingsActivity f$0;
    public final /* synthetic */ SharedPreferences f$1;
    public final /* synthetic */ boolean f$2;
    public final /* synthetic */ int f$3;

    public /* synthetic */ SettingsActivity$$ExternalSyntheticLambda4(SettingsActivity settingsActivity, SharedPreferences sharedPreferences, boolean z, int i) {
        this.f$0 = settingsActivity;
        this.f$1 = sharedPreferences;
        this.f$2 = z;
        this.f$3 = i;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.m31lambda$save$5$iogithubliuran001mmliquidglassSettingsActivity(this.f$1, this.f$2, this.f$3);
    }
}
