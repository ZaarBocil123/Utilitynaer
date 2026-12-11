package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.NumberSetting;
import com.crystalhub.gui.Animation;
import org.lwjgl.glfw.GLFW;

public class ZoomModule extends ClientModule {
    private final NumberSetting level = add(new NumberSetting("Zoom Level", 4.0, 1.5, 20.0, 0.5));
    private final BooleanSetting smooth = add(new BooleanSetting("Smooth", true));
    private final BooleanSetting reduceSensitivity = add(new BooleanSetting("Reduce Sensitivity", true));
    private final BooleanSetting hold = add(new BooleanSetting("Hold To Zoom", true));

    private float current = 1.0f;
    private long lastNanos = System.nanoTime();

    public ZoomModule() {
        super("Zoom", "Zooms the camera in. Default key: C.", Category.RENDER, GLFW.GLFW_KEY_C);
        useHoldSetting(hold);
    }

    /** FOV divisor for this frame (1.0 = no zoom). Also animates zoom-out after the module is disabled. */
    public float getDivisor() {
        long now = System.nanoTime();
        float dt = Math.min((now - lastNanos) / 1_000_000_000f, 0.1f);
        lastNanos = now;

        float target = enabled ? level.getFloat() : 1.0f;
        current = smooth.get() ? Animation.approach(current, target, dt, 14f) : target;
        return Math.max(current, 1.0f);
    }

    public double getSensitivityScale() {
        return reduceSensitivity.get() && current > 1.01f ? 1.0 / current : 1.0;
    }
}
