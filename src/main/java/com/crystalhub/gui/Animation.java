package com.crystalhub.gui;

public final class Animation {
    private Animation() {}

    /** Frame-rate independent exponential easing of {@code current} toward {@code target}. */
    public static float approach(float current, float target, float dt, float speed) {
        float next = current + (target - current) * (1f - (float) Math.exp(-speed * dt));
        return Math.abs(target - next) < 0.002f ? target : next;
    }
}
