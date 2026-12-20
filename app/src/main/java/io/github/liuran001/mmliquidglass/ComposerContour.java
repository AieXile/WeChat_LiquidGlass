package io.github.liuran001.mmliquidglass;

import android.graphics.Path;
import android.graphics.RectF;

/** A connected group of native controls gets one Kyant surface and one rim. */
final class ComposerContour {
    static final int COUNT = 6;
    final RectF[] rect = new RectF[COUNT];
    final float[] radius = new float[COUNT], reach = new float[COUNT], glow = new float[COUNT];
    final float[][] light = new float[COUNT][];
    final RectF bounds = new RectF();
    final Path path = new Path();
    private final Path piece = new Path();
    private int pending;

    void add(int i, RectF box, float r, float[] hotspot, float press, float drag) {
        if (box.width() < 1f || box.height() < 1f) return;
        pending |= 1 << i;
        rect[i] = box;
        radius[i] = Math.min(r, .5f * Math.min(box.width(), box.height()));
        reach[i] = drag;
        light[i] = hotspot;
        glow[i] = press;
    }

    int take() {
        int first = Integer.numberOfTrailingZeros(pending);
        if (first < COUNT) pending &= ~(1 << first);
        return first;
    }

    // Return the strongest touch in this component. No path operations at rest.
    int build(int first, float leftNeck, float rightNeck) {
        path.rewind();
        int strongest = first;
        int todo = 1 << first;
        while (todo != 0) {
            int i = Integer.numberOfTrailingZeros(todo);
            todo &= ~(1 << i);
            for (int bits = pending; bits != 0; bits &= bits - 1) {
                int j = Integer.numberOfTrailingZeros(bits);
                float neck = Math.max(reach[i], reach[j]);
                if (i == 0 && j == 1) neck = Math.max(neck, rightNeck);
                if (i == 0 && j == 2) neck = Math.max(neck, leftNeck);
                if (!connect(i, j, neck)) continue;
                pending &= ~(1 << j);
                todo |= 1 << j;
                if (glow[j] > glow[strongest]) strongest = j;
            }
        }
        if (!path.isEmpty()) {
            path.computeBounds(bounds, true);
            path.offset(-bounds.left, -bounds.top);
        }
        return strongest;
    }

    private static float clamp(float x, float a, float b) {
        return Math.max(a, Math.min(x, b));
    }

    private boolean connect(int i, int j, float neck) {
        RectF a = rect[i], b = rect[j];
        if (neck <= 0 && !RectF.intersects(a, b)) return false;
        float r = radius[i], s = radius[j];
        // Project onto the two inset rectangles. The nearest points are the
        // centers of the facing circular arcs, including during diagonal drags.
        float x = clamp(b.centerX(), a.left+r, a.right-r);
        float y = clamp(b.centerY(), a.top+r, a.bottom-r);
        float bx = clamp(x, b.left+s, b.right-s);
        float by = clamp(y, b.top+s, b.bottom-s);
        float dx = bx-x, dy = by-y;
        float d = (float) Math.hypot(dx, dy);
        if (!ComposerMorph.connected(d-r-s, neck)) return false;
        if (path.isEmpty()) path.addRoundRect(a, r, r, Path.Direction.CW);
        piece.rewind();
        piece.addRoundRect(b, s, s, Path.Direction.CW);
        if (!path.op(piece, Path.Op.UNION)) return false;
        if (d <= Math.abs(r-s) + .1f || neck < .1f) return true;

        // Smooth maximum of the squared cross sections, sampled only across
        // the neck. Rotate the bridge into the actual drag direction.
        float k = Math.min((r+s) * neck, (d - Math.abs(r-s)) * (d+r+s));
        float mid = (r*r-s*s+d*d) / (2*d);
        float start = Math.max(-r, mid-k/(2*d));
        float end = Math.min(d+s, mid+k/(2*d));
        float ux = dx/d, uy = dy/d;
        piece.rewind();
        for (int step = 0; step <= 64; step++) {
            float u = start + (end-start) * (32 - Math.abs(step-32)) / 32f;
            float ha = r*r-u*u, hb = s*s-(d-u)*(d-u);
            float t = Math.max(0f, k - Math.abs(ha-hb));
            float h = (float) Math.sqrt(Math.max(0f, Math.max(ha,hb) + .25f*t*t/k));
            if (step > 32) h = -h;
            float px = x+ux*u-uy*h, py = y+uy*u+ux*h;
            if (step == 0) piece.moveTo(px, py);
            else piece.lineTo(px, py);
            if (step == 32) piece.lineTo(x+ux*u+uy*h, y+uy*u-ux*h);
        }
        piece.close();
        path.op(piece, Path.Op.UNION);
        return true;
    }
}
