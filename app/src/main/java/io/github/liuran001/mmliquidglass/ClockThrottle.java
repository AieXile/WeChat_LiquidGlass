package io.github.liuran001.mmliquidglass;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/* JADX INFO: loaded from: classes.dex */
final class ClockThrottle {
    private final Runnable mAction;
    private final long mIntervalMs;
    private long mLastRunMs;
    private boolean mPending;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mRun = new ClockThrottle$$ExternalSyntheticLambda0(this);

    ClockThrottle(long j, Runnable runnable) {
        this.mIntervalMs = j;
        this.mAction = runnable;
    }

    void request() {
        if (this.mPending) {
            return;
        }
        this.mPending = true;
        this.mHandler.postDelayed(this.mRun, Math.max(0L, (this.mLastRunMs + this.mIntervalMs) - SystemClock.uptimeMillis()));
    }

    void cancel() {
        this.mHandler.removeCallbacks(this.mRun);
        this.mPending = false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void run() {
        this.mPending = false;
        this.mLastRunMs = SystemClock.uptimeMillis();
        this.mAction.run();
    }
}
