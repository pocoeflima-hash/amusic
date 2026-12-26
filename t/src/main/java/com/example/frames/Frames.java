package com.example.frames;

import android.graphics.*;

/** Original generic phone frame, drawn over the screen content. */
public final class Frames {
    private Frames() {}

    public static void draw(Canvas c, RectF screen, float density, String type,
                            float cornerRatio, float bezelRatio, boolean land) {
        float b = bezelRatio * (land ? 2f : 1f);
        float ref = Math.min(screen.width(), screen.height()) / (1f - 2f * b);
        float bez = b * ref;
        if (bez <= 0f || ref <= 0f) return;
        float corner = cornerRatio * ref * (land ? 2.1f : 1f);
        float inner = Math.max(corner - bez, 6f);
        RectF outer = new RectF(screen);
        outer.inset(-bez, -bez);
        boolean tablet = type.equals("TABLET_PAD");

        // metal body ring with banded reflections
        int[] tone = tone(type);
        Paint metal = new Paint(Paint.ANTI_ALIAS_FLAG);
        metal.setShader(new LinearGradient(outer.left, outer.top, outer.right, outer.bottom,
                new int[]{tone[0], tone[1], tone[2], tone[1], tone[0]},
                new float[]{0f, 0.22f, 0.5f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        ring(c, outer, corner, screen, inner, metal);

        // black glass border around the display
        float rail = Math.max(bez * 0.34f, 1.5f);
        RectF glass = inset(outer, rail);
        Paint black = new Paint(Paint.ANTI_ALIAS_FLAG);
        black.setColor(0xFF050507);
        ring(c, glass, Math.max(corner - rail, inner), screen, inner, black);

        float line = Math.max(ref * 0.0028f, 0.8f);
        stroke(c, inset(outer, line * 0.5f), corner, line, 0xB0FFFFFF & (tone[0] | 0xFF000000));
        stroke(c, inset(outer, line * 1.6f), Math.max(corner - line, 0f), line, 0x55000000);
        stroke(c, inset(glass, -line * 0.5f), Math.max(corner - rail, inner), line, 0x70FFFFFF);
        stroke(c, screen, inner, line * 0.8f, 0x30FFFFFF);

        cutout(c, screen, bez - rail, ref, type, land, tablet);
    }

    private static void cutout(Canvas c, RectF s, float border, float ref, String type,
                               boolean land, boolean tablet) {
        if (type.equals("SLIM_BEZEL")) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF000000);
        c.save();
        // draw in portrait coordinates, rotate for landscape (top edge -> left edge)
        float w = land ? s.height() : s.width();
        c.translate(s.centerX(), s.centerY());
        if (land) c.rotate(-90f);
        float top = -(land ? s.width() : s.height()) / 2f;
        if (tablet) {
            lens(c, 0f, top - border / 2f, Math.min(border * 0.3f, ref * 0.008f));
        } else if (type.startsWith("IPHONE")) {
            float pw = w * 0.27f, ph = w * 0.075f, y = top + w * 0.03f;
            c.drawRoundRect(new RectF(-pw / 2f, y, pw / 2f, y + ph), ph / 2f, ph / 2f, p);
            lens(c, pw / 2f - ph / 2f, y + ph / 2f, ph * 0.26f);
        } else if (type.equals("NOTCH_CLASSIC")) {
            float nw = w * 0.44f, nh = w * 0.07f, r = nh * 0.6f;
            Path n = new Path();
            n.addRoundRect(new RectF(-nw / 2f, top - 1f, nw / 2f, top + nh),
                    new float[]{0, 0, 0, 0, r, r, r, r}, Path.Direction.CW);
            c.drawPath(n, p);
            lens(c, nw * 0.24f, top + nh * 0.45f, nh * 0.2f);
            Paint speaker = new Paint(Paint.ANTI_ALIAS_FLAG);
            speaker.setColor(0xFF23242B);
            c.drawRoundRect(new RectF(-nw * 0.16f, top + nh * 0.36f, nw * 0.1f, top + nh * 0.54f),
                    nh * 0.1f, nh * 0.1f, speaker);
        } else {
            float r = w * 0.024f, y = top + w * 0.052f;
            c.drawCircle(0f, y, r, p);
            lens(c, 0f, y, r * 0.6f);
        }
        c.restore();
    }

    private static void lens(Canvas c, float x, float y, float r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF15171F);
        c.drawCircle(x, y, r, p);
        p.setColor(0xFF1D2A4A);
        c.drawCircle(x, y, r * 0.55f, p);
        p.setColor(0x99FFFFFF);
        c.drawCircle(x - r * 0.25f, y - r * 0.25f, r * 0.16f, p);
    }

    /** {highlight, body, shade} */
    private static int[] tone(String type) {
        if (type.startsWith("IPHONE")) return new int[]{0xFFD6D1C9, 0xFF77726B, 0xFFA9A49C};
        if (type.startsWith("SAMSUNG")) return new int[]{0xFFB9BCC4, 0xFF565961, 0xFF83868F};
        if (type.startsWith("PIXEL")) return new int[]{0xFFE4E6EA, 0xFF80848D, 0xFFB4B7BE};
        return new int[]{0xFF9A9DA8, 0xFF33353D, 0xFF5A5D67};
    }

    private static RectF inset(RectF r, float d) {
        RectF o = new RectF(r);
        o.inset(d, d);
        return o;
    }

    private static void ring(Canvas c, RectF outer, float or, RectF hole, float hr, Paint paint) {
        Path path = new Path();
        path.addRoundRect(outer, or, or, Path.Direction.CW);
        path.addRoundRect(hole, hr, hr, Path.Direction.CW);
        path.setFillType(Path.FillType.EVEN_ODD);
        c.drawPath(path, paint);
    }

    private static void stroke(Canvas c, RectF r, float radius, float width, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(color);
        c.drawRoundRect(r, radius, radius, p);
    }
}
