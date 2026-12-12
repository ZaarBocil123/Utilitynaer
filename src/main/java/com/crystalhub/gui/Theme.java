package com.crystalhub.gui;

/** Ocean theme: deep-ocean blues with cyan / aqua accents and turquoise highlights (translucent panels). */
public final class Theme {
    private Theme() {}

    // ---- accents
    public static final int WHITE = 0xFFFFFFFF;
    public static final int AQUA = 0xFF67E8F9;
    public static final int CYAN = 0xFF22D3EE;
    public static final int TURQUOISE = 0xFF40E0D0;
    public static final int AZURE = 0xFF2B8FD6;
    public static final int OCEAN_MID = 0xFF0B5F8F;
    public static final int OCEAN_LIGHT = 0xFF16A9C7;

    // ---- text
    public static final int TEXT = 0xFFE3F6FF;
    public static final int SOFT = 0xFFB9E4F0;
    public static final int TEXT_DIM = 0xFF8DB4CC;

    // ---- click GUI surfaces (alpha values kept from the previous theme so transparency is unchanged)
    public static final int BACKDROP_TOP = 0x8C04243E;
    public static final int BACKDROP_BOTTOM = 0xA6010A14;
    public static final int PANEL_HEADER_TOP = 0xE00C3A5E;
    public static final int PANEL_HEADER_BOTTOM = 0xE0072640;
    public static final int PANEL_HEADER = PANEL_HEADER_BOTTOM;
    public static final int MODULE_BG = 0xD00A2540;
    public static final int MODULE_HOVER = 0xD0103D63;
    public static final int MODULE_ON = 0xD0125A80;
    public static final int SETTING_BG = 0xD0061A2E;

    // ---- switches
    public static final int SWITCH_OFF = 0xFF1B3A52;
    public static final int KNOB_OFF = 0xFF7FA3BD;
    public static final int KNOB_ON = 0xFF04263A;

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
