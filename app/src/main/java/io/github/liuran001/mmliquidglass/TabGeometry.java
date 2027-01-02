package io.github.liuran001.mmliquidglass;

final class TabGeometry {
    private TabGeometry() {}

    // Margin is measured above the navigation safe area, not the pill's
    // own height. Subtract only the external shadow pad.
    static int homeBottomMargin(int offsetDp,float density,int shadowPad,int navigationInset){
        int dp=AppearanceProtocol.validOffset(offsetDp)?offsetDp:AppearanceProtocol.OFFSET_DEFAULT_DP;
        return Math.round(dp*density)-Math.max(0,shadowPad)+Math.max(0,navigationInset);
    }

    static int labelOffset(int barHeight, int top, int height) {
        if (height <= 0 || height >= barHeight || top + height <= barHeight) return 0;
        // Normal QQ text ends about 11% above the lower edge (130/146).
        return Math.max(0, Math.round(barHeight * .89f) - height) - top;
    }
}
