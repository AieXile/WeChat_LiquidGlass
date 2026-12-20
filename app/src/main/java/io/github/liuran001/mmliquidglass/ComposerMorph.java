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
        // Only blend the two curves when reversing in flight. Starting with the
        // previous recoil at rest would briefly shrink the field on touch.
        if (phase == 0f || phase == 1f) returning = voice ? 0f : 1f;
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

    // Grow about the centerline first, then let the emoji peel away.
    float liftDp() {
        float split = 8.4f * pulse(0f, .25f, .68f) - .95f * pulse(.68f, .81f, 1f);
        float merge = 8.5f * pulse(.12f, .52f, 1f) - 1f * pulse(0f, .11f, .21f);
        return blend(split, merge);
    }

    float leftPullDp() {
        float split = 4.2f * pulse(0f, .26f, .68f) - .6f * pulse(.68f, .81f, 1f);
        return blend(split, 2.6f * pulse(.56f, .85f, 1f));
    }

    float rightPullDp() {
        return 2.4f * pulse(0f, .23f, .48f);
    }

    float contraction() {
        float split = smooth(.23f, .79f, phase) + .024f * pulse(.70f, .83f, 1f);
        return blend(split, smooth(.16f, .98f, phase) - .025f * pulse(0f, .15f, .26f));
    }

    float emojiScale() {
        // A small bubble is swallowed by the growing capsule on the way back.
        float emerge = smooth(.16f, .49f, phase);
        return emerge * (1f + .035f * pulse(.44f, .56f, .68f)
                - .047f * pulse(.63f, .75f, 1f)
                - returning * .14f * pulse(.13f, .38f, .77f));
    }

    float neckDp() {
        return blend(19f * pulse(.30f, .57f, .81f), 17f * pulse(.33f, .64f, .96f));
    }

    float toggleNeckDp() {
        return blend(13f * pulse(.06f, .30f, .61f), 10f * pulse(.50f, .84f, 1f));
    }

    static float dragReach(float dx, float dy, float dp) {
        // The same displacement springs drive the join on release.
        float t = smooth(2f, 34f, (float) Math.hypot(dx, dy) / dp);
        return 16f * dp * t;
    }

    static boolean connected(float gap, float neck) {
        return gap < .48f * neck;
    }

    float toggleScale() {
        float swell = blend(pulse(0f, .14f, .38f), pulse(.58f, .87f, 1f));
        return 1f + .065f * swell;
    }

    float iconOpacity() {
        float separate = 1f - smooth(0f, .14f, phase) + smooth(.23f, .55f, phase);
        float rejoin = 1f - smooth(.31f, .48f, phase) + smooth(.80f, 1f, phase);
        return blend(separate, rejoin);
    }

    float iconOffsetDp() {
        return -returning * 2f * pulse(.02f, .28f, .52f);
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
