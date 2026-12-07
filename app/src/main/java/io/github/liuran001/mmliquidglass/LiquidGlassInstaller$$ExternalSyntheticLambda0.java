package io.github.liuran001.mmliquidglass;

import android.app.Activity;
import android.view.View;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class LiquidGlassInstaller$$ExternalSyntheticLambda0 implements Runnable {
    public final /* synthetic */ Activity f$0;
    public final /* synthetic */ View f$1;

    public /* synthetic */ LiquidGlassInstaller$$ExternalSyntheticLambda0(Activity activity, View view) {
        this.f$0 = activity;
        this.f$1 = view;
    }

    @Override // java.lang.Runnable
    public final void run() {
        LiquidGlassInstaller.tryInstall(this.f$0, this.f$1, 0);
    }
}
