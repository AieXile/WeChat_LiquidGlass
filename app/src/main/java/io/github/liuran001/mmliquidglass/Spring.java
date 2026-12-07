package io.github.liuran001.mmliquidglass;

/* JADX INFO: loaded from: classes.dex */
final class Spring {
    private final float mDampingRatio;
    private boolean mRunning;
    private final float mStiffness;
    private float mTarget;
    private final float mThreshold;
    private float mValue;
    private float mVelocity;

    Spring(float f, float f2, float f3, float f4) {
        this.mDampingRatio = f;
        this.mStiffness = f2;
        this.mThreshold = f3;
        this.mValue = f4;
        this.mTarget = f4;
    }

    float value() {
        return this.mValue;
    }

    float target() {
        return this.mTarget;
    }

    float velocity() {
        return this.mVelocity;
    }

    boolean isRunning() {
        return this.mRunning;
    }

    void animateTo(float f) {
        if (this.mTarget != f) {
            this.mTarget = f;
            this.mRunning = true;
        }
    }

    void snapTo(float f) {
        this.mValue = f;
        this.mTarget = f;
        this.mVelocity = 0.0f;
        this.mRunning = false;
    }

    boolean update(float f) {
        if (!this.mRunning) {
            return false;
        }
        float fMin = Math.min(f, 0.064f);
        float fSqrt = this.mDampingRatio * 2.0f * ((float) Math.sqrt(this.mStiffness));
        while (fMin > 0.0f) {
            float fMin2 = Math.min(fMin, 0.004166667f);
            fMin -= fMin2;
            float f2 = -this.mStiffness;
            float f3 = this.mValue;
            float f4 = f2 * (f3 - this.mTarget);
            float f5 = this.mVelocity;
            float f6 = f5 + ((f4 - (fSqrt * f5)) * fMin2);
            this.mVelocity = f6;
            this.mValue = f3 + (f6 * fMin2);
        }
        if (Math.abs(this.mValue - this.mTarget) < this.mThreshold && Math.abs(this.mVelocity) < this.mThreshold * 10.0f) {
            this.mValue = this.mTarget;
            this.mVelocity = 0.0f;
            this.mRunning = false;
        }
        return this.mRunning;
    }
}
