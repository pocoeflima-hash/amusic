package com.example.camera.ai;

import java.util.Arrays;

/** Penggabungan multi-frame (ide Gcam): tiap frame diluruskan sampai sub-piksel lalu dirata-rata. */
public final class StackCore {
    private StackCore() {}

    /** Sumber frame: isi out dengan piksel ARGB frame ke-i; false bila tidak bisa dipakai. */
    public interface Frames { boolean read(int i, int[] out); }

    private static final int STEP = 96, WIN = 32, PHASES = 64;

    private interface Band { void run(int y0, int y1); }

    private static void parallel(int h, final Band band) {
        int n = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors()));
        Thread[] threads = new Thread[n];
        final Throwable[] failed = new Throwable[1];
        for (int i = 0; i < n; i++) {
            final int a = h * i / n, b = h * (i + 1) / n;
            threads[i] = new Thread() {
                public void run() {
                    try {
                        band.run(a, b);
                    } catch (Throwable e) {
                        failed[0] = e;
                    }
                }
            };
            threads[i].start();
        }
        try {
            for (Thread t : threads) t.join();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        if (failed[0] != null) throw new IllegalStateException(failed[0]);
    }

    private static void luma(final int[] p, final byte[] out, final int w, int h) {
        parallel(h, new Band() {
            public void run(int y0, int y1) {
                for (int i = y0 * w; i < y1 * w; i++) {
                    int c = p[i];
                    out[i] = (byte) ((((c >> 16) & 255) * 77 + ((c >> 8) & 255) * 150 + (c & 255) * 29) >> 8);
                }
            }
        });
    }

    /** Rata-rata 3x3: dipakai untuk membedakan gerakan sungguhan dari bintik noise. */
    private static void smooth(final byte[] in, final byte[] out, final int w, final int h) {
        parallel(h, new Band() {
            public void run(int y0, int y1) {
                for (int y = y0; y < y1; y++) {
                    int up = Math.max(y - 1, 0) * w, mid = y * w, down = Math.min(y + 1, h - 1) * w;
                    for (int x = 0; x < w; x++) {
                        int l = Math.max(x - 1, 0), r = Math.min(x + 1, w - 1);
                        int s = (in[up + l] & 255) + (in[up + x] & 255) + (in[up + r] & 255)
                                + (in[mid + l] & 255) + (in[mid + x] & 255) + (in[mid + r] & 255)
                                + (in[down + l] & 255) + (in[down + x] & 255) + (in[down + r] & 255);
                        out[mid + x] = (byte) (s / 9);
                    }
                }
            }
        });
    }

    private static long sad(byte[] a, byte[] b, int w, int h, int cx, int cy, int dx, int dy, int half, int skip) {
        long sum = 0;
        for (int y = cy - half; y <= cy + half; y += skip) {
            int ya = Math.max(0, Math.min(h - 1, y)), yb = Math.max(0, Math.min(h - 1, y + dy));
            for (int x = cx - half; x <= cx + half; x += skip) {
                int xa = Math.max(0, Math.min(w - 1, x)), xb = Math.max(0, Math.min(w - 1, x + dx));
                sum += Math.abs((a[ya * w + xa] & 255) - (b[yb * w + xb] & 255));
            }
        }
        return sum;
    }

    private static float peak(long left, long mid, long right) {
        long den = left - 2 * mid + right;
        if (den <= 0) return 0f;
        float v = 0.5f * (left - right) / den;
        return v < -0.5f ? -0.5f : (v > 0.5f ? 0.5f : v);
    }

    private static void align(final byte[] ref, final byte[] cur, final int w, final int h,
                              final int gw, final int gh, final float[] sx, final float[] sy) {
        // geseran kasar seluruh gambar
        int bx = 0, by = 0;
        long best = Long.MAX_VALUE;
        int half = Math.min(w, h) / 3, skip = Math.max(4, half / 90);
        for (int dy = -64; dy <= 64; dy += 4) for (int dx = -64; dx <= 64; dx += 4) {
            long s = sad(ref, cur, w, h, w / 2, h / 2, dx, dy, half, skip);
            if (s < best) { best = s; bx = dx; by = dy; }
        }
        final int cx0 = bx, cy0 = by;
        final float[] rx = new float[gw * gh], ry = new float[gw * gh];
        parallel(gh, new Band() {
            public void run(int y0, int y1) {
                for (int gy = y0; gy < y1; gy++) for (int gx = 0; gx < gw; gx++) {
                    int px = Math.min(w - 1, gx * STEP), py = Math.min(h - 1, gy * STEP);
                    int ux = cx0, uy = cy0;
                    long low = Long.MAX_VALUE;
                    for (int dy = cy0 - 6; dy <= cy0 + 6; dy++) for (int dx = cx0 - 6; dx <= cx0 + 6; dx++) {
                        long s = sad(ref, cur, w, h, px, py, dx, dy, WIN, 3);
                        if (s < low) { low = s; ux = dx; uy = dy; }
                    }
                    long mid = sad(ref, cur, w, h, px, py, ux, uy, WIN, 2);
                    rx[gy * gw + gx] = ux + peak(sad(ref, cur, w, h, px, py, ux - 1, uy, WIN, 2), mid,
                            sad(ref, cur, w, h, px, py, ux + 1, uy, WIN, 2));
                    ry[gy * gw + gx] = uy + peak(sad(ref, cur, w, h, px, py, ux, uy - 1, WIN, 2), mid,
                            sad(ref, cur, w, h, px, py, ux, uy + 1, WIN, 2));
                }
            }
        });
        median(rx, sx, gw, gh);
        median(ry, sy, gw, gh);
    }

    private static void median(float[] in, float[] out, int w, int h) {
        float[] v = new float[9];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int n = 0;
            for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++)
                v[n++] = in[Math.max(0, Math.min(h - 1, y + j)) * w + Math.max(0, Math.min(w - 1, x + i))];
            Arrays.sort(v);
            out[y * w + x] = v[4];
        }
    }

    /**
     * Menggabungkan frame ke dalam ref (diubah langsung). cur adalah penampung sementara seukuran ref.
     * Mengembalikan jumlah frame yang ikut digabung.
     */
    public static int merge(final int[] ref, final int[] cur, final int w, final int h, Frames frames, int count) {
        final int n = w * h;
        final byte[] refY = new byte[n], refS = new byte[n], curY = new byte[n], curS = new byte[n];
        luma(ref, refY, w, h);
        smooth(refY, refS, w, h);
        final char[] ar = new char[n], ag = new char[n], ab = new char[n], aw = new char[n];
        for (int i = 0; i < n; i++) {
            int c = ref[i];
            ar[i] = (char) (((c >> 16) & 255) * 16);
            ag[i] = (char) (((c >> 8) & 255) * 16);
            ab[i] = (char) ((c & 255) * 16);
            aw[i] = 16;
        }
        final float[][] taps = new float[PHASES + 1][4];
        for (int p = 0; p <= PHASES; p++) {
            float t = p / (float) PHASES, t2 = t * t, t3 = t2 * t;
            taps[p][0] = 0.5f * (-t3 + 2 * t2 - t);
            taps[p][1] = 0.5f * (3 * t3 - 5 * t2 + 2);
            taps[p][2] = 0.5f * (-3 * t3 + 4 * t2 + t);
            taps[p][3] = 0.5f * (t3 - t2);
        }
        final int gw = (w - 1) / STEP + 2, gh = (h - 1) / STEP + 2;
        final float[] sx = new float[gw * gh], sy = new float[gw * gh];
        int used = 1;
        for (int f = 1; f < count && used < 12; f++) {
            if (!frames.read(f, cur)) continue;
            luma(cur, curY, w, h);
            smooth(curY, curS, w, h);
            align(refY, curY, w, h, gw, gh, sx, sy);
            // tingkat noise diperkirakan dari selisih khas kedua frame setelah diluruskan
            int[] hist = new int[256];
            int samples = 0;
            for (int y = 8; y < h - 8; y += 7) for (int x = 8; x < w - 8; x += 7) {
                int g = (y / STEP) * gw + x / STEP;
                int xx = Math.max(0, Math.min(w - 1, x + Math.round(sx[g])));
                int yy = Math.max(0, Math.min(h - 1, y + Math.round(sy[g])));
                hist[Math.abs((refS[y * w + x] & 255) - (curS[yy * w + xx] & 255))]++;
                samples++;
            }
            int med = 0, seen = hist[0];
            while (seen < samples / 2 && med < 255) seen += hist[++med];
            final int tau = Math.max(6, med * 3);
            parallel(h, new Band() {
                public void run(int y0, int y1) {
                    for (int y = y0; y < y1; y++) {
                        int gy = y / STEP;
                        float fy = (y - gy * STEP) / (float) STEP;
                        for (int x = 0; x < w; x++) {
                            int gx = x / STEP;
                            float fx = (x - gx * STEP) / (float) STEP;
                            int g = gy * gw + gx;
                            float dx = (sx[g] * (1 - fx) + sx[g + 1] * fx) * (1 - fy) + (sx[g + gw] * (1 - fx) + sx[g + gw + 1] * fx) * fy;
                            float dy = (sy[g] * (1 - fx) + sy[g + 1] * fx) * (1 - fy) + (sy[g + gw] * (1 - fx) + sy[g + gw + 1] * fx) * fy;
                            float px = x + dx, py = y + dy;
                            int ix = (int) Math.floor(px), iy = (int) Math.floor(py);
                            if (ix < 1 || iy < 1 || ix > w - 3 || iy > h - 3) continue;
                            int i = y * w + x;
                            int diff = Math.abs((refS[i] & 255) - (curS[Math.round(py) * w + Math.round(px)] & 255));
                            int weight = diff <= tau ? 16 : (diff >= tau * 2 ? 0 : 16 * (tau * 2 - diff) / tau);
                            if (weight == 0) continue;
                            float[] wx = taps[(int) ((px - ix) * PHASES + 0.5f)], wy = taps[(int) ((py - iy) * PHASES + 0.5f)];
                            float r = 0, gr = 0, b = 0;
                            for (int j = 0; j < 4; j++) {
                                int at = (iy + j - 1) * w + ix - 1;
                                int a = cur[at], c = cur[at + 1], d = cur[at + 2], e = cur[at + 3];
                                r += wy[j] * (wx[0] * ((a >> 16) & 255) + wx[1] * ((c >> 16) & 255) + wx[2] * ((d >> 16) & 255) + wx[3] * ((e >> 16) & 255));
                                gr += wy[j] * (wx[0] * ((a >> 8) & 255) + wx[1] * ((c >> 8) & 255) + wx[2] * ((d >> 8) & 255) + wx[3] * ((e >> 8) & 255));
                                b += wy[j] * (wx[0] * (a & 255) + wx[1] * (c & 255) + wx[2] * (d & 255) + wx[3] * (e & 255));
                            }
                            ar[i] += byteOf(r) * weight;
                            ag[i] += byteOf(gr) * weight;
                            ab[i] += byteOf(b) * weight;
                            aw[i] += weight;
                        }
                    }
                }
            });
            used++;
        }
        for (int i = 0; i < n; i++) {
            int s = aw[i], half = s / 2;
            ref[i] = 0xFF000000 | (((ar[i] + half) / s) << 16) | (((ag[i] + half) / s) << 8) | ((ab[i] + half) / s);
        }
        luma(ref, curY, w, h);
        sharpen(ref, curY, curS, w, h);
        return used;
    }

    /** Noise sudah berkurang oleh penggabungan, jadi tepi aman ditajamkan. */
    private static void sharpen(final int[] p, final byte[] y, final byte[] tmp, final int w, final int h) {
        final byte[] soft = new byte[w * h];
        smooth(y, tmp, w, h);
        smooth(tmp, soft, w, h);
        parallel(h, new Band() {
            public void run(int y0, int y1) {
                for (int i = y0 * w; i < y1 * w; i++) {
                    int diff = (y[i] & 255) - (soft[i] & 255);
                    if (diff > -2 && diff < 2) continue;
                    int add = Math.max(-24, Math.min(24, diff * 9 / 10));
                    int c = p[i];
                    p[i] = 0xFF000000 | (byteOf(((c >> 16) & 255) + add) << 16) | (byteOf(((c >> 8) & 255) + add) << 8) | byteOf((c & 255) + add);
                }
            }
        });
    }

    private static int byteOf(float v) { return v < 0 ? 0 : (v > 255 ? 255 : (int) (v + 0.5f)); }
}
