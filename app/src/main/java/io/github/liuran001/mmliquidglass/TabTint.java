package io.github.liuran001.mmliquidglass;

import java.util.Locale;

final class TabTint {
    // Zero is reserved for host colors. Custom colors are always opaque.
    static final int ORIGINAL = 0;
    static final int BLACK = 0xff000000;

    private TabTint() {}

    static int parse(String text) {
        String hex = text.trim();
        if (hex.startsWith("#")) hex = hex.substring(1);
        if (!hex.matches("[0-9a-fA-F]{6}")) return ORIGINAL;
        return BLACK | Integer.parseInt(hex, 16);
    }

    static String label(int color) {
        return color == ORIGINAL ? "跟随应用" : String.format(Locale.ROOT, "#%06X", color & 0xffffff);
    }

    static int sendTint(int color, boolean night) {
        return night && color != ORIGINAL ? nightInk(color) : color;
    }

    static int focusTint(int color, boolean night) {
        if (color == ORIGINAL) return night ? 0xff72caff : 0xff2888ea;
        return sendTint(color, night);
    }

    static int blend(int from, int to, float amount) {
        int rgb = BLACK;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (from >>> shift) & 255, b = (to >>> shift) & 255;
            rgb |= Math.round(a + (b - a) * amount) << shift;
        }
        return rgb;
    }

    // Preserve the selected RGB in preferences. Lift dark ink only for the night surface.
    static int nightInk(int color) {
        if (color == BLACK || color == ORIGINAL) return 0xffffffff;
        int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
        float light = .213f * r + .715f * g + .072f * b;
        if (light >= 178f) return color;
        float amount = (178f - light) / (255f - light);
        return BLACK | Math.round(r + (255 - r) * amount) << 16
                | Math.round(g + (255 - g) * amount) << 8 | Math.round(b + (255 - b) * amount);
    }

    // QQ's selected glyph is blue with white cutouts. Use its red channel as a mask
    // between the chosen ink and contrasting details, retaining antialiased edges.
    static float[] qqSelectedMatrix(int color) {
        int r = (color >>> 16) & 255, g = (color >>> 8) & 255, b = color & 255;
        int detail = .213f * r + .715f * g + .072f * b >= 150 ? 18 : 255;
        return new float[]{
                (detail - r) / 255f, 0, 0, 0, r,
                (detail - g) / 255f, 0, 0, 0, g,
                (detail - b) / 255f, 0, 0, 0, b,
                0, 0, 0, 1, 0
        };
    }

    static int resolve(int color, boolean legacyBlack) {
        return color == ORIGINAL || (color >>> 24) == 255 ? color : legacyBlack ? BLACK : ORIGINAL;
    }
}
