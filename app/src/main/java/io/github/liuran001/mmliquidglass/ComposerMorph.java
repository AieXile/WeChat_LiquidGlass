package io.github.liuran001.mmliquidglass;

/** Reversible transition from the text capsule (0) to a separate voice/emoji pair (1). */
final class ComposerMorph {
    private float phase;
    private float returning;
    private boolean toVoice;

    void reset(boolean voice) {
        toVoice = voice;
        phase = voice ? 1f : 0f;
        returning = voice ? 0f : 1f;
    }

    void target(boolean voice) {
        toVoice = voice;
    }

    boolean targetsVoice() {
        return toVoice;
    }

    boolean advance(float seconds) {
        // Keep the current phase on a reversal, including a cancelled drag.
        phase = clamp(phase + seconds / (toVoice ? .420f : -.460f));
        returning = clamp(returning + (toVoice ? -seconds : seconds) / .075f);
        return phase > 0f && phase < 1f;
    }

    // The upper rim lifts before the neck breaks. The lower rim stays anchored.
    float liftDp() {
        float split = 9.2f * pulse(0f, .38f, .73f) - 1.35f * pulse(.69f, .79f, 1f);
        float merge = 8.5f * pulse(.12f, .52f, 1f) - 1f * pulse(0f, .11f, .21f);
        return blend(split, merge);
    }

    float leftPullDp() {
        float split = 5.2f * pulse(0f, .36f, .69f) - 1.2f * pulse(.66f, .78f, 1f);
        return blend(split, 2.6f * pulse(.56f, .85f, 1f));
    }

    float contraction() {
        float split = smooth(.02f, .71f, phase) + .043f * pulse(.58f, .76f, 1f);
        return blend(split, smooth(.16f, .98f, phase) - .025f * pulse(0f, .15f, .26f));
    }

    float emojiScale() {
        // A small bubble is swallowed by the growing capsule on the way back.
        float emerge = smooth(.045f, .41f, phase);
        return emerge * (1f + .08f * pulse(.33f, .50f, .66f)
                - .047f * pulse(.63f, .75f, 1f)
                - returning * .14f * pulse(.13f, .38f, .77f));
    }

    float neckDp() {
        return blend(19f * pulse(.08f, .42f, .72f), 17f * pulse(.33f, .64f, .96f));
    }

    float toggleNeckDp() {
        return blend(10f * pulse(0f, .24f, .66f), 10f * pulse(.50f, .84f, 1f));
    }

    float toggleScale() {
        float swell = blend(pulse(0f, .14f, .38f), pulse(.58f, .87f, 1f));
        return 1f + .15f * swell;
    }

    float iconOpacity() {
        float separate = 1f - smooth(0f, .14f, phase) + smooth(.23f, .55f, phase);
        float rejoin = 1f - smooth(.31f, .48f, phase) + smooth(.80f, 1f, phase);
        return blend(separate, rejoin);
    }

    float iconOffsetDp() {
        return returning * (13f * pulse(.16f, .40f, .59f) - 3f * pulse(0f, .14f, .25f));
    }

    float iconScale() {
        return .69f + .31f * iconOpacity() + .07f * pulse(.40f, .53f, .69f);
    }

    private float blend(float split, float merge) {
        return split + (merge - split) * returning;
    }

    private float pulse(float start, float peak, float end) {
        return smooth(start, peak, phase) * (1f - smooth(peak, end, phase));
    }

    private static float smooth(float start, float end, float t) {
        float x = clamp((t - start) / (end - start));
        return x * x * (3f - 2f * x);
    }

    private static float clamp(float x) {
        return Math.max(0f, Math.min(1f, x));
    }
}
