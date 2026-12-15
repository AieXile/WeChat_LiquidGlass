package io.github.liuran001.mmliquidglass;

final class TabGeometry {
    private TabGeometry() {}

    static int labelOffset(int barHeight, int top, int height) {
        if (height <= 0 || height >= barHeight || top + height <= barHeight) return 0;
        // Normal QQ text ends about 11% above the lower edge (130/146).
        return Math.max(0, Math.round(barHeight * .89f) - height) - top;
    }
}
