package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.ModeSetting;
import com.crystalhub.core.setting.NumberSetting;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Detaches the camera from the player. The real player stays where it is (its input is replaced
 * by an empty one while Freecam is on), the camera flies around with WASD / Space / Shift.
 */
public class FreecamModule extends ClientModule {
    private static volatile boolean active;

    private final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0.1, 5.0, 0.1));
    private final ModeSetting flightMode = add(new ModeSetting("Flight Mode", "Look Direction", "Look Direction", "Horizontal"));

    private double x, y, z, prevX, prevY, prevZ;
    private float yaw, pitch;
    private ClientPlayerEntity owner;
    private Input savedInput;
    private Input dummyInput;

    public FreecamModule() {
        super("Freecam", "Free camera, the player does not move.", Category.MOVEMENT, -1);
    }

    public static boolean isActive() { return active; }

    @Override
    protected boolean canEnable() { return mc.player != null && mc.world != null; }

    @Override
    protected void onEnable() {
        ClientPlayerEntity player = mc.player;
        owner = player;
        Vec3d eye = player.getEyePos();
        x = prevX = eye.x;
        y = prevY = eye.y;
        z = prevZ = eye.z;
        yaw = player.getYaw();
        pitch = player.getPitch();

        savedInput = player.input;
        dummyInput = new Input();
        player.input = dummyInput;
        active = true;
    }

    @Override
    protected void onDisable() {
        active = false;
        if (owner != null && owner.input == dummyInput && savedInput != null) {
            owner.input = savedInput;
        }
        owner = null;
        savedInput = null;
        dummyInput = null;
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null || mc.player != owner) {
            setEnabled(false);
            return;
        }
        // Keep the player frozen even if something swapped the input object.
        if (owner.input != dummyInput) owner.input = dummyInput;

        prevX = x;
        prevY = y;
        prevZ = z;
        if (mc.currentScreen != null) return;

        double forward = axis(mc.options.forwardKey.isPressed(), mc.options.backKey.isPressed());
        double strafe = axis(mc.options.rightKey.isPressed(), mc.options.leftKey.isPressed());
        double vertical = axis(mc.options.jumpKey.isPressed(), mc.options.sneakKey.isPressed());

        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        boolean look = flightMode.is("Look Direction");
        double cp = look ? Math.cos(pitchRad) : 1.0;

        double fx = -Math.sin(yawRad) * cp;
        double fy = look ? -Math.sin(pitchRad) : 0.0;
        double fz = Math.cos(yawRad) * cp;
        double rx = -Math.cos(yawRad);
        double rz = -Math.sin(yawRad);

        double dx = fx * forward + rx * strafe;
        double dy = fy * forward + vertical;
        double dz = fz * forward + rz * strafe;

        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len > 1.0) {
            dx /= len;
            dy /= len;
            dz /= len;
        }
        double step = speed.get() * 0.5; // blocks per tick
        x += dx * step;
        y += dy * step;
        z += dz * step;
    }

    private static double axis(boolean positive, boolean negative) {
        return (positive ? 1.0 : 0.0) - (negative ? 1.0 : 0.0);
    }

    public void rotate(double deltaX, double deltaY) {
        yaw += (float) (deltaX * 0.15);
        pitch = MathHelper.clamp(pitch + (float) (deltaY * 0.15), -90.0f, 90.0f);
    }

    public float getYaw() { return yaw; }
    public float getPitch() { return pitch; }
    public double getX(float tickDelta) { return MathHelper.lerp((double) tickDelta, prevX, x); }
    public double getY(float tickDelta) { return MathHelper.lerp((double) tickDelta, prevY, y); }
    public double getZ(float tickDelta) { return MathHelper.lerp((double) tickDelta, prevZ, z); }
}
