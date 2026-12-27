package io.github.liuran001.mmliquidglass;

final class SwipeGeometry {
    private SwipeGeometry() {}

    static boolean horizontal(float dx, float dy, int slop) {
        return Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.35f;
    }

    static float reveal(float distance, float width) {
        if (distance <= width) return Math.max(0, distance);
        float extra = distance - width;
        return width + width * .18f * extra / (width * .55f + extra);
    }

    static boolean open(float distance, float width, float velocityDp, boolean wasOpen) {
        if (velocityDp > 550) return false;
        if (velocityDp < -550 && distance > width * .06f) return true;
        return distance >= width * (wasOpen ? .62f : .38f);
    }

    // Give four characters more room than three or two.
    static int action(float fromRight, float width) {
        if (fromRight < 0 || fromRight >= width) return -1;
        return fromRight < width * .28f ? 2 : fromRight < width * .60f ? 1 : 0;
    }
}
