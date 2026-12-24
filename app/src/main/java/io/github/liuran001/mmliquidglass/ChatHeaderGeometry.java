package io.github.liuran001.mmliquidglass;

final class ChatHeaderGeometry {
    private ChatHeaderGeometry() {}

    // Coordinates are relative to WeChat's horizontal up indicator.
    static float extension(float radius, int arrowRight, int paddingRight, int badgeRight, float dp) {
        float center = (arrowRight + paddingRight) * .5f;
        return Math.max(0f, badgeRight + 15f * dp - (center + radius));
    }

    // QQ splits one title across the nickname, optional count and badges.
    static float titleShift(float width, float groupLeft, float groupRight, float safeLeft, float safeRight) {
        float min = safeLeft - groupLeft, max = safeRight - groupRight;
        float centered = (width - groupLeft - groupRight) * .5f;
        return min > max ? centered : Math.max(min, Math.min(centered, max));
    }

    static int nameWidth(float width, float safeLeft, float safeRight, float extras) {
        return Math.max(0, (int) Math.floor(width - 2 * Math.max(safeLeft, width - safeRight) - extras));
    }

    static final float ROW_DP = 62, BUTTON_DP = 46, SIDE_DP = 8;

    static float capStart(float firstCenter, float left, float radius, float dp) {
        return Math.min(firstCenter - radius, left - 6 * dp);
    }

    static float capEnd(float lastCenter, float right, float radius, float dp) {
        return Math.max(lastCenter + radius, right + 6 * dp);
    }
}
