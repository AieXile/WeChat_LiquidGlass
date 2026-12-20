package io.github.liuran001.mmliquidglass;

final class ChatHeaderGeometry {
    private ChatHeaderGeometry() {}

    // Coordinates are relative to WeChat's horizontal up indicator.
    static float extension(float radius, int arrowRight, int paddingRight, int badgeRight, float dp) {
        float center = (arrowRight + paddingRight) * .5f;
        return Math.max(0f, badgeRight + 15f * dp - (center + radius));
    }
}
