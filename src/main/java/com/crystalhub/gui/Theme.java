package com.crystalhub.gui;

/** Dark grey / black translucent theme with white & silver accents. */
public final class Theme {
    private Theme() {}

    public static final int WHITE = 0xFFFFFFFF;
    public static final int SILVER = 0xFFC0C0C0;
    public static final int TEXT = 0xFFD8D8D8;
    public static final int TEXT_DIM = 0xFF8A8A8A;

    public static final int PANEL_HEADER = 0xE0141414;
    public static final int MODULE_BG = 0xD01B1B1B;
    public static final int MODULE_HOVER = 0xD0282828;
    public static final int MODULE_ON = 0xD0383838;
    public static final int SETTING_BG = 0xD00D0D0D;

    /** Multiplies the alpha channel of an ARGB colour. */
    public static int alpha(int color, float multiplier) {
        float m = Math.max(0f, Math.min(1f, multiplier));
        int a = Math.round((color >>> 24) * m);
        return (a << 24) | (color & 0xFFFFFF);
    }

    public static int lerp(int from, int to, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int a = Math.round(((from >>> 24) & 0xFF) + ((((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * k));
        int r = Math.round(((from >> 16) & 0xFF) + ((((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * k));
        int g = Math.round(((from >> 8) & 0xFF) + ((((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * k));
        int b = Math.round((from & 0xFF) + (((to & 0xFF) - (from & 0xFF)) * k));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
