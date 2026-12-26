package com.example.frames;

import android.graphics.*;
import java.util.WeakHashMap;

/** Per-pixel liquid glass capsule (blur, edge refraction, dispersion, rim light) plus its content. */
public final class Glass {
    private Glass() {}

    private static final WeakHashMap<Canvas, Bitmap> targets = new WeakHashMap<>();

    /** Software canvases used for stills: the glass refracts what is already drawn on them. */
    public static synchronized void target(Canvas canvas, Bitmap bitmap) { targets.put(canvas, bitmap); }

    private static synchronized Bitmap targetOf(Canvas canvas) { return targets.get(canvas); }

    /** Old per-frame hook: it ran under the overlay and only when the scene moved. Kept as a no-op. */
    public static void video(Canvas canvas, Bitmap frame, RectF pill) {}

    /**
     * Last step of every exported video frame, above the static overlay: the glass is rebuilt from the
     * video frame as it lies on the canvas, then the text is drawn again on top of it.
     * The job is the encoder coroutine, which holds $config and $metadata.
     */
    public static void videoTop(Canvas canvas, Bitmap frame, Object job) {
        try {
            if (frame == null || frame.isRecycled()) return;
            Object config = field(job, "$config"), metadata = field(job, "$metadata");
            Class<?> type = Class.forName("com.example.watermark.WatermarkRenderer");
            Object renderer = type.getField("INSTANCE").get(null);
            int w = canvas.getWidth(), h = canvas.getHeight();
            RectF pill = (RectF) type.getMethod("calculateSamplePillRect", int.class, int.class,
                    config.getClass(), metadata.getClass()).invoke(renderer, w, h, config, metadata);
            RectF where = (Boolean) get(config, "getShowDeviceFrame")
                    ? (RectF) type.getMethod("calculateScreenRect", int.class, int.class, config.getClass())
                            .invoke(renderer, w, h, config)
                    : new RectF(0, 0, w, h);
            lens(canvas, frame, where, pill);
            content(canvas, pill, w, h, config, metadata);
        } catch (Exception e) {
            android.util.Log.e("Glass", "video glass failed", e);
        }
    }

    private static Object field(Object o, String name) throws Exception {
        java.lang.reflect.Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    public static void draw(Canvas canvas, Bitmap source, RectF pill, int width, int height,
                            Object config, Object metadata) {
        Bitmap own = targetOf(canvas);
        if (own != null) lens(canvas, own, null, pill);
        else if (!canvas.isHardwareAccelerated() && source != null && !source.isRecycled()) lens(canvas, source, null, pill);
        content(canvas, pill, width, height, config, metadata);
    }

    /** where: the canvas area that src covers, or null when src is in canvas coordinates. */
    private static void lens(Canvas canvas, Bitmap src, RectF where, RectF pill) {
        if (where == null) where = new RectF(0, 0, src.getWidth(), src.getHeight());
        float d = pill.height() / 64.8f;
        float pad = (float) Math.ceil(16f * d);
        float margin = pad * 2f;
        float s = Math.min(1f, 1100f / (pill.width() + 2 * pad));
        int ow = Math.round((pill.width() + 2 * pad) * s), oh = Math.round((pill.height() + 2 * pad) * s);
        int extra = Math.round((margin - pad) * s);
        int cw = ow + 2 * extra, ch = oh + 2 * extra;
        if (ow < 8 || oh < 8) return;
        float ox = pill.left - margin, oy = pill.top - margin;

        Bitmap crop = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
        Canvas cc = new Canvas(crop);
        Matrix m = new Matrix();
        m.postTranslate(-ox, -oy);
        m.postScale(s, s);
        Bitmap input = src;
        if (src.getConfig() == Bitmap.Config.HARDWARE) input = src.copy(Bitmap.Config.ARGB_8888, false);
        cc.concat(m);
        cc.drawBitmap(input, null, where, new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] sharp = new int[cw * ch];
        crop.getPixels(sharp, 0, cw, 0, 0, cw, ch);
        crop.recycle();
        // clamp sampling to the part that really lies on the source
        int x0 = Math.max(0, (int) Math.ceil((where.left - ox) * s)), y0 = Math.max(0, (int) Math.ceil((where.top - oy) * s));
        int x1 = Math.min(cw - 1, (int) ((where.right - ox) * s) - 1), y1 = Math.min(ch - 1, (int) ((where.bottom - oy) * s) - 1);
        if (x1 <= x0 || y1 <= y0) return;
        for (int y = 0; y < ch; y++) {
            int yy = y < y0 ? y0 : Math.min(y, y1);
            for (int x = 0; x < cw; x++) {
                int xx = x < x0 ? x0 : Math.min(x, x1);
                if (xx != x || yy != y) sharp[y * cw + x] = sharp[yy * cw + xx];
            }
        }
        int radius = Math.max(1, Math.round(2.4f * d * s));
        int[] soft = sharp.clone();
        int[] tmp = new int[cw * ch];
        for (int i = 0; i < 3; i++) {
            blur(soft, tmp, cw, ch, radius, 1, cw);
            blur(tmp, soft, ch, cw, radius, cw, 1);
        }

        int[] out = new int[ow * oh];
        float cx = ow / 2f, cy = oh / 2f;
        float hw = pill.width() * s / 2f, hh = pill.height() * s / 2f;
        float flat = Math.max(hw - hh, 0f);
        float bezel = hh * 0.8f;
        float rimW = Math.max(2.4f * d * s, 1.5f);
        float shadowSpread = pad * s, shadowDrop = 5f * d * s;
        float[] a = new float[3], b = new float[3];
        for (int y = 0; y < oh; y++) {
            float py = y + 0.5f - cy;
            float qy = Math.abs(py);
            for (int x = 0; x < ow; x++) {
                float px = x + 0.5f - cx;
                float ax = Math.max(Math.abs(px) - flat, 0f);
                float len = (float) Math.sqrt(ax * ax + qy * qy);
                float dist = len - hh;
                if (dist > 0.6f) {
                    float sy = Math.abs(py - shadowDrop);
                    float sd = (float) Math.sqrt(ax * ax + sy * sy) - hh;
                    float k = clamp(1f - sd / shadowSpread);
                    out[y * ow + x] = ((int) (k * k * 105)) << 24;
                    continue;
                }
                float nx = len > 0 ? Math.signum(px) * ax / len : 0f;
                float ny = len > 0 ? Math.signum(py) * qy / len : 0f;
                float t = clamp(1f + dist / bezel);
                float t2 = t * t;
                float disp = bezel * (0.82f * t2 * t + 0.08f * t);
                // slight magnification in the middle, strong bending near the rim
                // rippled thickness: bends columns of the scene, strongest along the middle line
                float wave = (float) (Math.sin(px / hh * 2.4f) * Math.cos(clamp(qy / hh) * 1.5708f)) * hh * 0.34f;
                float bx = cx + extra + px * 0.93f + wave, by = cy + extra + py * 0.82f;
                float frost = 0.22f * (1f - t);
                float r, g, bl;
                if (t > 0.3f) {
                    r = channel(sharp, soft, cw, ch, bx - nx * disp * 1.07f, by - ny * disp * 1.07f, 16, frost);
                    g = channel(sharp, soft, cw, ch, bx - nx * disp, by - ny * disp, 8, frost);
                    bl = channel(sharp, soft, cw, ch, bx - nx * disp * 0.93f, by - ny * disp * 0.93f, 0, frost);
                } else {
                    float sx = bx - nx * disp, sy = by - ny * disp;
                    r = channel(sharp, soft, cw, ch, sx, sy, 16, frost);
                    g = channel(sharp, soft, cw, ch, sx, sy, 8, frost);
                    bl = channel(sharp, soft, cw, ch, sx, sy, 0, frost);
                }
                float lum = 0.299f * r + 0.587f * g + 0.114f * bl;
                r = lum + (r - lum) * 1.18f;
                g = lum + (g - lum) * 1.18f;
                bl = lum + (bl - lum) * 1.18f;
                // keep white text readable over bright scenes, lift dark ones
                float gain = lum > 150 ? 1f - (lum - 150) / 105f * 0.24f : 1.02f;
                float lift = lum > 150 ? 2f : 7f;
                r = r * gain + lift;
                g = g * gain + lift;
                bl = bl * gain + lift;
                float light = t2 * t2 * t2 * 40f;
                float edge = clamp(1f + dist / rimW);
                if (edge > 0) {
                    float dot = nx * -0.5f + ny * -0.866f;
                    float facing = dot > 0 ? dot * dot * 175f : dot * dot * 110f;
                    light += edge * edge * (facing + 28f);
                }
                float v = py / hh;
                if (v < -0.2f && t < 0.92f) light += (-0.2f - v) * 34f * clamp((0.92f - t) * 4f);
                if (v > 0.35f) light -= (v - 0.35f) * 18f * (1f - t);
                r += light;
                g += light;
                bl += light;
                int alpha = (int) (clamp(0.6f - dist) * 255);
                out[y * ow + x] = (alpha << 24) | (byteOf(r) << 16) | (byteOf(g) << 8) | byteOf(bl);
            }
        }
        Bitmap glass = Bitmap.createBitmap(out, ow, oh, Bitmap.Config.ARGB_8888);
        canvas.drawBitmap(glass, null, new RectF(pill.left - pad, pill.top - pad, pill.right + pad, pill.bottom + pad),
                new Paint(Paint.FILTER_BITMAP_FLAG));
    }

    private static float channel(int[] sharp, int[] soft, int w, int h, float x, float y, int shift, float frost) {
        x = x < 0 ? 0 : (x > w - 1.001f ? w - 1.001f : x);
        y = y < 0 ? 0 : (y > h - 1.001f ? h - 1.001f : y);
        int ix = (int) x, iy = (int) y;
        float fx = x - ix, fy = y - iy;
        int i = iy * w + ix;
        float a = ((sharp[i] >> shift) & 255) * (1 - fx) + ((sharp[i + 1] >> shift) & 255) * fx;
        float b = ((sharp[i + w] >> shift) & 255) * (1 - fx) + ((sharp[i + w + 1] >> shift) & 255) * fx;
        float clear = a * (1 - fy) + b * fy;
        float blurred = (soft[i] >> shift) & 255;
        return clear + (blurred - clear) * frost;
    }

    /** One box blur pass along lines of length n; step moves along a line, pitch to the next line. */
    private static void blur(int[] in, int[] out, int n, int lines, int r, int step, int pitch) {
        int div = 2 * r + 1;
        for (int l = 0; l < lines; l++) {
            int base = l * pitch;
            int sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int c = in[base + Math.max(0, Math.min(n - 1, i)) * step];
                sr += (c >> 16) & 255;
                sg += (c >> 8) & 255;
                sb += c & 255;
            }
            for (int i = 0; i < n; i++) {
                out[base + i * step] = 0xFF000000 | (sr / div << 16) | (sg / div << 8) | (sb / div);
                int add = in[base + Math.min(n - 1, i + r + 1) * step];
                int sub = in[base + Math.max(0, i - r) * step];
                sr += ((add >> 16) & 255) - ((sub >> 16) & 255);
                sg += ((add >> 8) & 255) - ((sub >> 8) & 255);
                sb += (add & 255) - (sub & 255);
            }
        }
    }

    private static float clamp(float v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }

    private static int byteOf(float v) { return v < 0 ? 0 : (v > 255 ? 255 : (int) v); }

    private static Object get(Object o, String name) {
        try {
            return o.getClass().getMethod(name).invoke(o);
        } catch (Exception e) {
            throw new IllegalStateException(name, e);
        }
    }

    private static String str(Object o, String name) {
        Object v = get(o, name);
        return v == null ? "" : v.toString();
    }

    private static float num(Object o, String name) { return ((Number) get(o, name)).floatValue(); }

    private static int color(String hex, int fallback) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static Paint text(float size, int color, boolean bold, float d) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL));
        p.setShadowLayer(3.5f * d, 0f, 1.2f * d, 0x99000000);
        return p;
    }

    private static void content(Canvas c, RectF pill, int width, int height, Object config, Object metadata) {
        float d = pill.height() / 64.8f;
        if (((Boolean) get(config, "getHasBorder"))) {
            Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(Math.max(d, 1f));
            line.setShader(new LinearGradient(pill.left, pill.top, pill.right, pill.bottom,
                    new int[]{0xCCFFFFFF, 0x22FFFFFF, 0x22FFFFFF, 0x99FFFFFF},
                    new float[]{0f, 0.3f, 0.7f, 1f}, Shader.TileMode.CLAMP));
            c.drawRoundRect(pill, pill.height() / 2f, pill.height() / 2f, line);
        }
        String name = str(config, "getDeviceName");
        if (name.isEmpty()) name = "POCO F5";
        String brand = str(config, "getCameraBrand");
        if (brand.isEmpty()) brand = "POCO";
        String res = str(config, "getResolutionText");
        if (res.isEmpty()) res = str(metadata, "getResolution");
        if (res.isEmpty()) res = width + "x" + height;
        res = res.replace('x', '\u00d7').replace('X', '\u00d7');
        String date = str(config, "getDateTimeText");
        boolean showBadge = ((Boolean) get(config, "getShowLogo")) && brand.trim().length() > 0;
        boolean leica = brand.equalsIgnoreCase("Leica");
        float fs = num(config, "getFontSizeSp");
        float badgeScale = Math.max(0.5f, Math.min(2.5f, num(config, "getBrandBadgeScale")));

        Paint namePaint = text(Math.max(fs * d * 1.3f, 24f), Color.WHITE, true, d);
        Paint resPaint = text(Math.max(fs * d * 0.82f, 16f), Color.WHITE, true, d);
        Paint datePaint = text(Math.max(fs * d * 0.82f, 16f), 0xE6FFFFFF, false, d);
        Paint brandPaint = text(Math.max(fs * d * 0.9f * badgeScale, 9f),
                leica ? Color.WHITE : color(str(config, "getBrandBadgeTextColorHex"), Color.BLACK), true, d);
        brandPaint.clearShadowLayer();
        brandPaint.setTextAlign(Paint.Align.CENTER);

        float pad = 24f * d;
        float specsW = Math.max(res.trim().isEmpty() ? 0 : resPaint.measureText(res),
                date.trim().isEmpty() ? 0 : datePaint.measureText(date));
        float badgeH = 26f * d * badgeScale;
        float badgeW = !showBadge ? 0 : (leica ? badgeH : brandPaint.measureText(brand) + 22f * d * badgeScale);
        // text fitting uses the unscaled badge, so resizing the logo never resizes the text
        float slot = !showBadge ? 0 : (leica ? 26f * d : brandPaint.measureText(brand) / badgeScale + 22f * d);
        float needed = namePaint.measureText(name) + specsW + slot;
        float gaps = pad * 2 + 34f * d;
        if (needed + gaps > pill.width() && needed > 0) {
            float k = Math.max(0.4f, (pill.width() - gaps) / needed);
            namePaint.setTextSize(namePaint.getTextSize() * k);
            resPaint.setTextSize(resPaint.getTextSize() * k);
            datePaint.setTextSize(datePaint.getTextSize() * k);
            specsW *= k;
        }

        float cy = pill.centerY();
        c.drawText(name, pill.left + pad, cy + namePaint.getTextSize() * 0.35f, namePaint);
        float specsX = pill.right - pad - specsW;
        float divX = specsX - 11f * d;
        if (specsW > 0) {
            Paint div = new Paint(Paint.ANTI_ALIAS_FLAG);
            div.setColor(0x80FFFFFF);
            div.setStrokeWidth(Math.max(1.2f * d, 1f));
            c.drawLine(divX, cy - 13f * d, divX, cy + 13f * d, div);
            boolean hasRes = !res.trim().isEmpty(), hasDate = !date.trim().isEmpty();
            if (hasRes && hasDate) {
                c.drawText(res, specsX, cy - 3.5f * d, resPaint);
                c.drawText(date, specsX, cy + 14.5f * d, datePaint);
            } else {
                c.drawText(hasRes ? res : date, specsX, cy + 5.5f * d, hasRes ? resPaint : datePaint);
            }
        }
        if (!showBadge) return;
        float slotRight = (specsW > 0 ? divX - 11f * d : pill.right - pad);
        float centerX = slotRight - Math.max(badgeW, slot) / 2f + num(config, "getBrandBadgeOffsetX") * pill.width();
        float centerY = cy + num(config, "getBrandBadgeOffsetY") * pill.height();
        RectF badge = new RectF(centerX - badgeW / 2f, centerY - badgeH / 2f, centerX + badgeW / 2f, centerY + badgeH / 2f);
        float round = leica ? badgeH / 2f : 6f * d * badgeScale;
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(leica ? Color.parseColor("#E4002B")
                : color(str(config, "getBrandBadgeColorHex"), Color.parseColor("#FFCE00")));
        bg.setShadowLayer(4f * d, 0f, 2f * d, 0x80000000);
        c.drawRoundRect(badge, round, round, bg);
        Paint gloss = new Paint(Paint.ANTI_ALIAS_FLAG);
        gloss.setShader(new LinearGradient(0, badge.top, 0, badge.centerY(), 0x5AFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(badge, round, round, gloss);
        c.drawText(brand, centerX, centerY + brandPaint.getTextSize() * 0.35f, brandPaint);
    }
}
