package com.crystalhub.gui;

public final class Animation {
    private Animation() {}

    /** Frame-rate independent exponential easing of {@code current} toward {@code target}. */
    public static float approach(float current, float target, float dt, float speed) {
        float next = current + (target - current) * (1f - (float) Math.exp(-speed * dt));
        return Math.abs(target - next) < 0.002f ? target : next;
    }

    /** Smoothstep easing (0..1 -> 0..1) used to soften colour transitions. */
    public static float smooth(float t) {
        float k = Math.max(0f, Math.min(1f, t));
        return k * k * (3f - 2f * k);
    }

    /** Slow 0..1 sine pulse, used for the gentle glow breathing on active elements. */
    public static float pulse(float speed) {
        return 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 1000.0 * speed);
    }
}
