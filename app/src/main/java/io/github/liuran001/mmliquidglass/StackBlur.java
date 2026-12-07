package io.github.liuran001.mmliquidglass;

import android.graphics.Bitmap;

/* JADX INFO: loaded from: classes.dex */
final class StackBlur {
    private StackBlur() {
    }

    static void blur(Bitmap bitmap, int i) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        if (width <= 0 || height <= 0 || i < 1) {
            return;
        }
        int i2 = width * height;
        int[] iArr = new int[i2];
        bitmap.getPixels(iArr, 0, width, 0, 0, width, height);
        int[] iArr2 = new int[i2];
        int i3 = width - 1;
        int i4 = height - 1;
        int i5 = i + i + 1;
        int i6 = 0;
        while (i6 < 3) {
            int[] iArr3 = iArr;
            boxBlurH(iArr, iArr2, width, height, i, i3, i5);
            boxBlurV(iArr2, iArr3, width, height, i, i4, i5);
            i6++;
            iArr = iArr3;
        }
        bitmap.setPixels(iArr, 0, width, 0, 0, width, height);
    }

    private static void boxBlurH(int[] iArr, int[] iArr2, int i, int i2, int i3, int i4, int i5) {
        for (int i6 = 0; i6 < i2; i6++) {
            int i7 = i6 * i;
            int i8 = 0;
            int i9 = 0;
            int i10 = 0;
            int i11 = 0;
            for (int i12 = -i3; i12 <= i3; i12++) {
                int i13 = iArr[Math.min(i4, Math.max(0, i12)) + i7];
                i8 += (i13 >>> 24) & 255;
                i9 += (i13 >>> 16) & 255;
                i10 += (i13 >>> 8) & 255;
                i11 += i13 & 255;
            }
            for (int i14 = 0; i14 < i; i14++) {
                iArr2[i7 + i14] = ((i8 / i5) << 24) | ((i9 / i5) << 16) | ((i10 / i5) << 8) | (i11 / i5);
                int iMax = Math.max(i14 - i3, 0);
                int iMin = Math.min(i14 + i3 + 1, i4);
                int i15 = iArr[iMax + i7];
                int i16 = iArr[iMin + i7];
                i8 += ((i16 >>> 24) & 255) - ((i15 >>> 24) & 255);
                i9 += ((i16 >>> 16) & 255) - ((i15 >>> 16) & 255);
                i10 += ((i16 >>> 8) & 255) - ((i15 >>> 8) & 255);
                i11 += (i16 & 255) - (i15 & 255);
            }
        }
    }

    private static void boxBlurV(int[] iArr, int[] iArr2, int i, int i2, int i3, int i4, int i5) {
        for (int i6 = 0; i6 < i; i6++) {
            int i7 = 0;
            int i8 = 0;
            int i9 = 0;
            int i10 = 0;
            for (int i11 = -i3; i11 <= i3; i11++) {
                int i12 = iArr[(Math.min(i4, Math.max(0, i11)) * i) + i6];
                i7 += (i12 >>> 24) & 255;
                i8 += (i12 >>> 16) & 255;
                i9 += (i12 >>> 8) & 255;
                i10 += i12 & 255;
            }
            for (int i13 = 0; i13 < i2; i13++) {
                iArr2[(i13 * i) + i6] = ((i7 / i5) << 24) | ((i8 / i5) << 16) | ((i9 / i5) << 8) | (i10 / i5);
                int iMax = Math.max(i13 - i3, 0);
                int iMin = Math.min(i13 + i3 + 1, i4);
                int i14 = iArr[(iMax * i) + i6];
                int i15 = iArr[(iMin * i) + i6];
                i7 += ((i15 >>> 24) & 255) - ((i14 >>> 24) & 255);
                i8 += ((i15 >>> 16) & 255) - ((i14 >>> 16) & 255);
                i9 += ((i15 >>> 8) & 255) - ((i14 >>> 8) & 255);
                i10 += (i15 & 255) - (i14 & 255);
            }
        }
    }
}
