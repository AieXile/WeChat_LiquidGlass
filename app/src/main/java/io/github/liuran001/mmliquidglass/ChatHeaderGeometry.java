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

    // Reserve the same rounded ends as the title. Shrink only the status row
    // when even the widest centered capsule cannot contain its native width.
    static float statusScale(float width, float safeLeft, float safeRight, float rowWidth) {
        int available = nameWidth(width, safeLeft, safeRight, 0);
        return available > 0 && rowWidth > available ? available / rowWidth : 1f;
    }

    static final float ROW_DP = 62, BUTTON_DP = 46, SIDE_DP = 8;

    // Keep a clear gap to both controls, including unread counts and call icons.
    static final class Capsule {
        float left, top, right, bottom, contentShiftY;

        boolean fit(float start, float end, float textTop, float textBottom,
                    float leftButtonEnd, float rightButtonStart, float height, float dp,
                    float buttonTop, float buttonBottom) {
            if (end <= start || textBottom <= textTop || height <= 4 * dp || buttonBottom <= buttonTop)
                return false;
            float center = height * .5f;
            float reach = Math.max(center - textTop, textBottom - center);
            // Keep the existing width calculation even for very short names.
            float minHalfWidth = Math.min(center - 2 * dp, Math.max(18 * dp, reach + 5 * dp));
            float space = Math.min(start - leftButtonEnd, rightButtonStart - end) - 4 * dp;
            if (space < 3 * dp || reach > center) return false;
            float padding = Math.min(space, Math.max(14 * dp, minHalfWidth - (end - start) * .5f));
            left = start - padding;
            right = end + padding;
            // Use the resting button bounds, independent of line count or press animation.
            top = buttonTop;
            bottom = buttonBottom;
            contentShiftY = ((top - textTop) + (bottom - textBottom)) * .5f;
            return right - left >= 2 * minHalfWidth;
        }
    }

    // Give each action a full back-button diameter, preserving wider native spacing.
    static float pairWidth(float first, float last, float diameter) {
        return diameter + Math.max(diameter, Math.abs(last - first));
    }

    static float actionRadius(float barWidth,float barHeight,float x,float y,float prev,float next,float dp) {
        float radius=Math.min(21.5f*dp,Math.min(Math.min(x-2*dp,barWidth-x-2*dp),
                Math.min(y-dp,barHeight-y-dp)));
        if(!Float.isNaN(prev))radius=Math.min(radius,(x-prev-4*dp)*.5f);
        if(!Float.isNaN(next))radius=Math.min(radius,(next-x-4*dp)*.5f);
        return Math.max(0,radius);
    }

    static float capStart(float firstCenter, float left, float radius, float dp) {
        return Math.min(firstCenter - radius, left - 6 * dp);
    }

    static float capEnd(float lastCenter, float right, float radius, float dp) {
        return Math.max(lastCenter + radius, right + 6 * dp);
    }
}
