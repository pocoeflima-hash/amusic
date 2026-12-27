package com.example.camera.ai;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.util.Log;
import java.util.List;

/** Jalur zoom tinggi: gabungkan burst tanpa penghalusan berlebih. */
public final class Stack {
    private Stack() {}

    public static Bitmap merge(final List<byte[]> frames) {
        if (frames == null || frames.size() < 2) return null;
        try {
            final BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            options.inMutable = true;
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(frames.get(0), 0, frames.get(0).length, options);
            long pixels = (long) options.outWidth * options.outHeight;
            int sample = 1;
            while (pixels / (sample * sample) > 9000000L) sample *= 2;
            options.inSampleSize = sample;
            options.inJustDecodeBounds = false;
            final int first = sharpest(frames);
            byte[] data = frames.get(first);
            Bitmap base = BitmapFactory.decodeByteArray(data, 0, data.length, options);
            if (base == null) return null;
            final int w = base.getWidth(), h = base.getHeight();
            int[] ref = new int[w * h], cur = new int[w * h];
            base.getPixels(ref, 0, w, 0, 0, w, h);
            StackCore.merge(ref, cur, w, h, new StackCore.Frames() {
                public boolean read(int i, int[] out) {
                    // indeks 0 milik referensi; frame lain dipakai bergantian
                    int at = i <= first ? i - 1 : i;
                    byte[] d = frames.get(at);
                    Bitmap b = BitmapFactory.decodeByteArray(d, 0, d.length, options);
                    if (b == null) return false;
                    boolean same = b.getWidth() == w && b.getHeight() == h;
                    if (same) b.getPixels(out, 0, w, 0, 0, w, h);
                    b.recycle();
                    return same;
                }
            }, frames.size());
            base.setPixels(ref, 0, w, 0, 0, w, h);
            return base;
        } catch (Throwable e) {
            Log.w("Stack", "penggabungan gagal", e);
            return null;
        }
    }

    private static int sharpest(List<byte[]> frames) {
        BitmapFactory.Options small = new BitmapFactory.Options();
        small.inSampleSize = 4;
        int best = 0;
        long top = -1;
        for (int f = 0; f < frames.size(); f++) {
            Bitmap b = BitmapFactory.decodeByteArray(frames.get(f), 0, frames.get(f).length, small);
            if (b == null) continue;
            int w = b.getWidth(), h = b.getHeight();
            int[] p = new int[w * h];
            b.getPixels(p, 0, w, 0, 0, w, h);
            b.recycle();
            long sum = 0;
            for (int y = h / 4; y < h * 3 / 4; y++) for (int x = w / 4; x < w * 3 / 4; x++) {
                int i = y * w + x;
                sum += Math.abs(((p[i] >> 8) & 255) - ((p[i + 1] >> 8) & 255)) + Math.abs(((p[i] >> 8) & 255) - ((p[i + w] >> 8) & 255));
            }
            if (sum > top) { top = sum; best = f; }
        }
        return best;
    }

    /** Pengganti penghalusan bawaan pada zoom tinggi: hanya warna LUT yang diterapkan. */
    public static Bitmap finish(Bitmap src, float[] lut) {
        if (lut == null || lut.length < 20) return src;
        Bitmap out = src.isMutable() ? src : src.copy(Bitmap.Config.ARGB_8888, true);
        Bitmap copy = out.copy(Bitmap.Config.ARGB_8888, false);
        float[] matrix = new float[20];
        System.arraycopy(lut, 0, matrix, 0, 20);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(matrix)));
        new Canvas(out).drawBitmap(copy, 0f, 0f, paint);
        copy.recycle();
        return out;
    }
}
