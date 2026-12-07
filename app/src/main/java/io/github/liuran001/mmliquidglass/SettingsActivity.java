package io.github.liuran001.mmliquidglass;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* JADX INFO: loaded from: classes.dex */
public final class SettingsActivity extends Activity {
    private static boolean listening;
    private static SettingsActivity screen;
    private static XposedService service;
    private Switch blackTabs;
    private int generation;
    private SharedPreferences preferences;
    private TextView status;
    private boolean updatingSwitch;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        linearLayout.setPadding(dp(24), dp(32), dp(24), dp(24));
        linearLayout.addView(text(R.string.app_name, 26.0f));
        Switch r1 = new Switch(this);
        this.blackTabs = r1;
        r1.setText(R.string.black_tabs);
        this.blackTabs.setTextSize(17.0f);
        this.blackTabs.setMinHeight(dp(56));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dp(20);
        linearLayout.addView(this.blackTabs, layoutParams);
        linearLayout.addView(text(R.string.black_tabs_summary, 14.0f));
        TextView textViewText = text(R.string.service_waiting, 14.0f);
        this.status = textViewText;
        textViewText.setPadding(0, dp(16), 0, 0);
        this.status.setAccessibilityLiveRegion(1);
        linearLayout.addView(this.status);
        setContentView(linearLayout);
        this.blackTabs.setEnabled(false);
        this.blackTabs.setOnCheckedChangeListener(new SettingsActivity$$ExternalSyntheticLambda1(this));
        screen = this;
        if (!listening) {
            listening = true;
            XposedServiceHelper.registerListener(new AnonymousClass1());
        }
        load();
    }

    /* JADX INFO: renamed from: lambda$onCreate$0$io-github-liuran001-mmliquidglass-SettingsActivity, reason: not valid java name */
    /* synthetic */ void m29x5159fa85(CompoundButton compoundButton, boolean z) {
        if (this.updatingSwitch || this.preferences == null) {
            return;
        }
        save(z);
    }

    /* JADX INFO: renamed from: io.github.liuran001.mmliquidglass.SettingsActivity$1, reason: invalid class name */
    static class AnonymousClass1 implements XposedServiceHelper.OnServiceListener {
        AnonymousClass1() {
        }

        @Override // io.github.libxposed.service.XposedServiceHelper.OnServiceListener
        public void onServiceBind(XposedService xposedService) {
            SettingsActivity.MAIN.post(new SettingsActivity$1$$ExternalSyntheticLambda0(xposedService));
        }

        static /* synthetic */ void lambda$onServiceBind$0(XposedService xposedService) {
            SettingsActivity.service = xposedService;
            if (SettingsActivity.screen != null) {
                SettingsActivity.screen.load();
            }
        }

        @Override // io.github.libxposed.service.XposedServiceHelper.OnServiceListener
        public void onServiceDied(XposedService xposedService) {
            SettingsActivity.MAIN.post(new SettingsActivity$1$$ExternalSyntheticLambda1(xposedService));
        }

        static /* synthetic */ void lambda$onServiceDied$1(XposedService xposedService) {
            if (SettingsActivity.service == xposedService) {
                SettingsActivity.service = null;
                if (SettingsActivity.screen != null) {
                    SettingsActivity.screen.load();
                }
            }
        }
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        this.generation++;
        if (screen == this) {
            screen = null;
        }
        super.onDestroy();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void load() {
        int i = this.generation + 1;
        this.generation = i;
        this.preferences = null;
        this.blackTabs.setEnabled(false);
        this.status.setText(R.string.service_waiting);
        XposedService xposedService = service;
        if (xposedService == null) {
            return;
        }
        IO.execute(new SettingsActivity$$ExternalSyntheticLambda5(this, xposedService, i));
    }

    /* JADX INFO: renamed from: lambda$load$3$io-github-liuran001-mmliquidglass-SettingsActivity, reason: not valid java name */
    /* synthetic */ void m28lambda$load$3$iogithubliuran001mmliquidglassSettingsActivity(XposedService xposedService, int i) {
        try {
            SharedPreferences remotePreferences = xposedService.getRemotePreferences("appearance");
            MAIN.post(new SettingsActivity$$ExternalSyntheticLambda2(this, i, remotePreferences, remotePreferences.getBoolean("black_tabs", false)));
        } catch (RuntimeException unused) {
            MAIN.post(new SettingsActivity$$ExternalSyntheticLambda3(this, i));
        }
    }

    /* JADX INFO: renamed from: lambda$load$1$io-github-liuran001-mmliquidglass-SettingsActivity, reason: not valid java name */
    /* synthetic */ void m26lambda$load$1$iogithubliuran001mmliquidglassSettingsActivity(int i, SharedPreferences sharedPreferences, boolean z) {
        if (this.generation == i) {
            this.preferences = sharedPreferences;
            showChecked(z);
            this.blackTabs.setEnabled(true);
            this.status.setText(R.string.settings_restart);
        }
    }

    /* JADX INFO: renamed from: lambda$load$2$io-github-liuran001-mmliquidglass-SettingsActivity, reason: not valid java name */
    /* synthetic */ void m27lambda$load$2$iogithubliuran001mmliquidglassSettingsActivity(int i) {
        if (this.generation == i) {
            this.status.setText(R.string.service_error);
        }
    }

    private void save(boolean z) {
        SharedPreferences sharedPreferences = this.preferences;
        int i = this.generation;
        this.blackTabs.setEnabled(false);
        IO.execute(new SettingsActivity$$ExternalSyntheticLambda4(this, sharedPreferences, z, i));
    }

    /* JADX INFO: renamed from: lambda$save$5$io-github-liuran001-mmliquidglass-SettingsActivity, reason: not valid java name */
    /* synthetic */ void m31lambda$save$5$iogithubliuran001mmliquidglassSettingsActivity(SharedPreferences sharedPreferences, boolean z, int i) {
        boolean zCommit;
        try {
            zCommit = sharedPreferences.edit().putBoolean("black_tabs", z).commit();
        } catch (RuntimeException unused) {
            zCommit = false;
        }
        MAIN.post(new SettingsActivity$$ExternalSyntheticLambda0(this, i, zCommit, z));
    }

    /* JADX INFO: renamed from: lambda$save$4$io-github-liuran001-mmliquidglass-SettingsActivity, reason: not valid java name */
    /* synthetic */ void m30lambda$save$4$iogithubliuran001mmliquidglassSettingsActivity(int i, boolean z, boolean z2) {
        if (this.generation == i) {
            if (z) {
                this.blackTabs.setEnabled(true);
                this.status.setText(R.string.settings_restart);
            } else {
                showChecked(true ^ z2);
                this.preferences = null;
                this.status.setText(R.string.save_error);
            }
        }
    }

    private void showChecked(boolean z) {
        this.updatingSwitch = true;
        this.blackTabs.setChecked(z);
        this.updatingSwitch = false;
    }

    private TextView text(int i, float f) {
        TextView textView = new TextView(this);
        textView.setText(i);
        textView.setTextSize(f);
        return textView;
    }

    private int dp(int i) {
        return Math.round(i * getResources().getDisplayMetrics().density);
    }
}
