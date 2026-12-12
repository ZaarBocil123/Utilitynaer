package com.crystalhub.gui;

import net.minecraft.client.gui.DrawContext;

/** Purple / cyan accent palette and small rounded-shape helpers used by the advanced module screen. */
public final class AccentTheme {
    private AccentTheme() {}

    public static final int BACKDROP = 0xFF05050A;
    public static final int PANEL = 0xFF0F0F18;
    public static final int PANEL_BORDER = 0xFF2A2347;
    public static final int ROW = 0xFF171724;
    public static final int ROW_HOVER = 0xFF1F1F31;
    public static final int TRACK = 0xFF262638;
    public static final int PURPLE = 0xFF9B5CFF;
    public static final int CYAN = 0xFF22D3EE;
    public static final int TEXT = 0xFFE8E8F4;
    public static final int TEXT_DIM = 0xFF8E8EAA;
    public static final int OFF = 0xFF3A3A52;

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

    /** Horizontal purple -> cyan bar of the given width (drawn in small chunks). */
    public static void gradientBar(DrawContext ctx, int x, int y, int w, int h, float alpha) {
        if (w <= 0) return;
        final int chunk = 3;
        for (int i = 0; i < w; i += chunk) {
            int cw = Math.min(chunk, w - i);
            float t = w <= 1 ? 0f : (float) i / (float) (w - 1);
            ctx.fill(x + i, y, x + i + cw, y + h, Theme.alpha(Theme.lerp(PURPLE, CYAN, t), alpha));
        }
    }
}
