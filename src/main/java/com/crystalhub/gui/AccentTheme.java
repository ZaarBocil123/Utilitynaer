package com.crystalhub.gui;

import net.minecraft.client.gui.DrawContext;

/** Ocean palette for the module settings screen plus rounded-shape / glow / gradient helpers (no textures needed). */
public final class AccentTheme {
    private AccentTheme() {}

    public static final int BACKDROP = 0xFF020B16;
    public static final int PANEL = 0xFF081D33;
    public static final int PANEL_TOP = 0xFF0B2B4A;
    public static final int PANEL_BOTTOM = 0xFF061625;
    public static final int PANEL_BORDER = 0xFF1B6A8F;
    public static final int ROW = 0xFF0D2A45;
    public static final int ROW_HOVER = 0xFF13405F;
    public static final int TRACK = 0xFF163F61;
    public static final int PRIMARY = 0xFF0E7490;
    public static final int CYAN = Theme.CYAN;
    public static final int AQUA = Theme.AQUA;
    public static final int TURQUOISE = Theme.TURQUOISE;
    public static final int TEXT = Theme.TEXT;
    public static final int TEXT_DIM = Theme.TEXT_DIM;
    public static final int OFF = Theme.SWITCH_OFF;

    /** Filled rounded rectangle built from one-pixel strips (no textures needed). */
    public static void roundedRect(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            ctx.fill(x, y, x + w, y + h, color);
            return;
        }
        ctx.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * (double) r - dy * dy));
            ctx.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            ctx.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
    }

    /** Rounded rectangle with a 1px border. */
    public static void roundedRect(DrawContext ctx, int x, int y, int w, int h, int r, int fill, int border) {
        roundedRect(ctx, x, y, w, h, r, border);
        roundedRect(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }

    /** Rounded rectangle filled with a vertical gradient (top colour -> bottom colour). */
    public static void roundedRectV(DrawContext ctx, int x, int y, int w, int h, int r, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int row = 0; row < h; row++) {
            int inset = 0;
            if (row < r) {
                double dy = r - row - 0.5;
                inset = r - (int) Math.round(Math.sqrt(r * (double) r - dy * dy));
            } else if (row >= h - r) {
                double dy = row - (h - r) + 0.5;
                inset = r - (int) Math.round(Math.sqrt(r * (double) r - dy * dy));
            }
            float t = h <= 1 ? 0f : (float) row / (float) (h - 1);
            ctx.fill(x + inset, y + row, x + w - inset, y + row + 1, Theme.lerp(top, bottom, t));
        }
    }

    /** Soft glow around a (rounded) rectangle: a few expanding, very transparent layers. Draw it BEFORE the shape. */
    public static void glow(DrawContext ctx, int x, int y, int w, int h, int r, int color, float strength, int spread) {
        if (strength <= 0.003f || spread <= 0) return;
        for (int i = spread; i >= 1; i--) {
            float k = (float) (spread - i + 1) / (float) spread;
            roundedRect(ctx, x - i, y - i, w + 2 * i, h + 2 * i, r + i, Theme.alpha(color, strength * 0.12f * k));
        }
    }

    /** Horizontal wash of one colour that fades out from left to right. */
    public static void hFade(DrawContext ctx, int x, int y, int w, int h, int color, float alpha) {
        if (w <= 0 || alpha <= 0.003f) return;
        final int chunk = 6;
        for (int i = 0; i < w; i += chunk) {
            int cw = Math.min(chunk, w - i);
            float t = w <= 1 ? 0f : (float) i / (float) (w - 1);
            ctx.fill(x + i, y, x + i + cw, y + h, Theme.alpha(color, alpha * (1f - t)));
        }
    }

    /** Azure -> cyan -> turquoise colour ramp. */
    public static int oceanRamp(float t) {
        return t < 0.5f ? Theme.lerp(Theme.AZURE, Theme.CYAN, t * 2f)
                        : Theme.lerp(Theme.CYAN, Theme.TURQUOISE, (t - 0.5f) * 2f);
    }

    /** Horizontal azure -> cyan -> turquoise bar of the given width (drawn in small chunks). */
    public static void gradientBar(DrawContext ctx, int x, int y, int w, int h, float alpha) {
        if (w <= 0) return;
        final int chunk = 3;
        for (int i = 0; i < w; i += chunk) {
            int cw = Math.min(chunk, w - i);
            float t = w <= 1 ? 0f : (float) i / (float) (w - 1);
            ctx.fill(x + i, y, x + i + cw, y + h, Theme.alpha(oceanRamp(t), alpha));
        }
    }

    /** Horizontal two-colour gradient bar. */
    public static void gradientBar(DrawContext ctx, int x, int y, int w, int h, float alpha, int from, int to) {
        if (w <= 0) return;
        final int chunk = 3;
        for (int i = 0; i < w; i += chunk) {
            int cw = Math.min(chunk, w - i);
            float t = w <= 1 ? 0f : (float) i / (float) (w - 1);
            ctx.fill(x + i, y, x + i + cw, y + h, Theme.alpha(Theme.lerp(from, to, t), alpha));
        }
    }
}
