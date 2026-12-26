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
        // thicker body than the flat placeholder underneath
        float grow = ref * (tablet ? 0.006f : 0.012f);
        outer.inset(-grow, -grow);
        corner += grow;

        // metal body ring with banded reflections
        int[] tone = tone(type);
        Paint metal = new Paint(Paint.ANTI_ALIAS_FLAG);
        metal.setShader(new LinearGradient(outer.left, outer.top, outer.right, outer.bottom,
                new int[]{tone[0], tone[1], tone[2], tone[1], tone[0]},
                new float[]{0f, 0.22f, 0.5f, 0.78f, 1f}, Shader.TileMode.CLAMP));

        buttons(c, outer, ref, type, land, tone, density);
        ring(c, outer, corner, screen, inner, metal);

        // black glass border around the display
        float rail = grow + Math.max(bez * 0.2f, 1f);
        RectF glass = inset(outer, rail);
        Paint black = new Paint(Paint.ANTI_ALIAS_FLAG);
        black.setColor(0xFF050507);
        ring(c, glass, Math.max(corner - rail, inner), screen, inner, black);

        float line = Math.max(ref * 0.0028f, 0.8f);
        stroke(c, inset(outer, line * 0.5f), corner, line, 0xB0FFFFFF & (tone[0] | 0xFF000000));
        stroke(c, inset(outer, line * 1.6f), Math.max(corner - line, 0f), line, 0x55000000);
        stroke(c, inset(glass, -line * 0.5f), Math.max(corner - rail, inner), line, 0x70FFFFFF);
        stroke(c, screen, inner, line * 0.8f, 0x30FFFFFF);
        stroke(c, outer, corner, line * 0.8f, 0xFF0A0A0D);
        stroke(c, inset(outer, grow * 0.55f), Math.max(corner - grow * 0.55f, 0f), line * 1.2f, 0x66FFFFFF);
        antennas(c, outer, grow, ref, land);
        if (!tablet && !type.equals("SLIM_BEZEL") && !type.equals("NOTCH_CLASSIC")) {
            speaker(c, screen, bez + grow - rail, ref, land);
        }

        cutout(c, screen, bez + grow - rail, ref, type, land, tablet);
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
            float pw = w * 0.27f, ph = w * 0.075f, y = top + w * 0.025f;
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
            float r = w * 0.024f, y = top + w * 0.044f;
            c.drawCircle(0f, y, r, p);
            lens(c, 0f, y, r * 0.6f);
        }
        c.restore();
    }

    /** Side keys, drawn before the body so only the protruding part shows. */
    private static void buttons(Canvas c, RectF body, float ref, String type, boolean land,
                                int[] tone, float density) {
        float w = land ? body.height() : body.width();
        float h = land ? body.width() : body.height();
        float out = Math.max(ref * 0.0095f, 2f);
        c.save();
        c.translate(body.centerX(), body.centerY());
        if (land) c.rotate(-90f);
        float l = -w / 2f, r = w / 2f, t = -h / 2f;
        if (type.equals("TABLET_PAD")) {
            key(c, r - w * 0.2f, t - out, r - w * 0.08f, t + out, tone, out);
            key(c, r - out, t + h * 0.08f, r + out, t + h * 0.15f, tone, out);
            key(c, r - out, t + h * 0.16f, r + out, t + h * 0.23f, tone, out);
        } else if (type.startsWith("IPHONE")) {
            key(c, l - out, t + h * 0.16f, l + out, t + h * 0.20f, tone, out);
            key(c, l - out, t + h * 0.23f, l + out, t + h * 0.31f, tone, out);
            key(c, l - out, t + h * 0.33f, l + out, t + h * 0.41f, tone, out);
            key(c, r - out, t + h * 0.26f, r + out, t + h * 0.39f, tone, out);
        } else {
            key(c, r - out, t + h * 0.19f, r + out, t + h * 0.31f, tone, out);
            key(c, r - out, t + h * 0.34f, r + out, t + h * 0.42f, tone, out);
        }
        c.restore();
    }

    private static void key(Canvas c, float left, float top, float right, float bottom,
                            int[] tone, float out) {
        RectF k = new RectF(left, top, right, bottom);
        float radius = out * 0.6f;
        boolean horizontal = k.width() > k.height();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(left, top, horizontal ? left : right, horizontal ? bottom : top,
                new int[]{tone[2], tone[0], tone[1]}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(k, radius, radius, p);
        stroke(c, k, radius, Math.max(out * 0.14f, 0.8f), 0xC0101014);
    }

    /** Small insulating breaks in the metal rail. */
    private static void antennas(Canvas c, RectF body, float grow, float ref, boolean land) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x99101014);
        float g = ref * 0.009f;
        if (land) {
            for (float x : new float[]{body.left + body.width() * 0.11f, body.right - body.width() * 0.11f}) {
                c.drawRect(x, body.top, x + g, body.top + grow, p);
                c.drawRect(x, body.bottom - grow, x + g, body.bottom, p);
            }
        } else {
            for (float y : new float[]{body.top + body.height() * 0.11f, body.bottom - body.height() * 0.11f}) {
                c.drawRect(body.left, y, body.left + grow, y + g, p);
                c.drawRect(body.right - grow, y, body.right, y + g, p);
            }
        }
    }

    /** Earpiece slit in the top border. */
    private static void speaker(Canvas c, RectF s, float border, float ref, boolean land) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF3A3C45);
        float half = ref * 0.08f, thick = Math.max(border * 0.3f, 1f);
        c.save();
        c.translate(s.centerX(), s.centerY());
        if (land) c.rotate(-90f);
        float y = -(land ? s.width() : s.height()) / 2f - border / 2f;
        c.drawRoundRect(new RectF(-half, y - thick / 2f, half, y + thick / 2f), thick, thick, p);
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
