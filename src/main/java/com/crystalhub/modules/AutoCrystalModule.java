package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;

/**
 * Auto Crystal, ported from the Remnant/Chorus client ({@code AutoCrystal.java}).
 *
 * Crosshair driven: with an End Crystal in the main hand it places a crystal on the Obsidian/Bedrock you look at
 * and breaks the End Crystal you look at. Everything goes through the normal client interaction manager, with fixed
 * tick delays. Not ported on purpose: Fail Chance, randomized delays and the simulated-click / raw-packet input modes.
 * Use it only where server rules allow.
 */
public class AutoCrystalModule extends ClientModule {
    private static final int CONFIRM_TICKS = 3;
    private static final double PLACE_RANGE = 4.0;

    private final BooleanSetting place = add(new BooleanSetting("Place", true));
    private final BooleanSetting breakCrystal = add(new BooleanSetting("Break", true));
    private final BooleanSetting onRightClick = add(new BooleanSetting("On Right Click", true));
    private final BooleanSetting pauseOnKill = add(new BooleanSetting("Pause On Kill", true));
    private final BooleanSetting damageTick = add(new BooleanSetting("Damage Tick", true));
    private final NumberSetting placeDelay = add(new NumberSetting("Place Delay", 1, 0, 20, 1));
    private final NumberSetting breakDelay = add(new NumberSetting("Break Delay", 1, 0, 20, 1));
    private final NumberSetting maxSelfDamage = add(new NumberSetting("Max Self Damage", 10, 0, 20, 1));
    private final BooleanSetting preventVanillaPlace = add(new BooleanSetting("Prevent Minecraft Place", true));
    private final BooleanSetting hold = add(new BooleanSetting("Hold To Use", false));

    private int placeClock;
    private int breakClock;
    private int lastAttackAge;
    private BlockPos lastPlacePos;
    private long lastPlaceTick = -100;
    private int lastHitId = -1;
    private long lastHitTick = -100;
    /** Read by the doItemUse mixin. */
    private volatile boolean active;

    public AutoCrystalModule() {
        super("Auto Crystal",
                "Places and breaks End Crystals at your crosshair.",
                Category.COMBAT, -1);
        useHoldSetting(hold);
    }

    @Override
    public boolean persistsEnabled() { return true; }

    @Override
    protected void onEnable() {
        placeClock = 0;
        breakClock = 0;
        active = false;
        lastPlacePos = null;
        lastHitId = -1;
    }

    @Override
    protected void onDisable() { active = false; }

    /** doItemUse mixin hook: the module already places, so cancel the vanilla right-click on Obsidian/Bedrock. */
    public boolean shouldCancelItemUse() {
        if (!active || !preventVanillaPlace.get() || !place.get() || mc.player == null || mc.world == null) return false;
        if (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL) return false;
        return mc.crosshairTarget instanceof BlockHitResult h
                && h.getType() == HitResult.Type.BLOCK
                && isCrystalBase(h.getBlockPos());
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null
                || mc.currentScreen != null || !mc.isWindowFocused()) {
            active = false;
            placeClock = 0;
            breakClock = 0;
            return;
        }
        if (placeClock > 0) placeClock--;
        if (breakClock > 0) breakClock--;

        if (onRightClick.get() && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) != GLFW.GLFW_PRESS) {
            active = false;
            return;
        }
        active = true;

        if (pauseOnKill.get() && mc.world.getPlayers().stream()
                .anyMatch(p -> p != mc.player && !p.isAlive() && p.squaredDistanceTo(mc.player) < 36)) return;
        if (mc.player.isUsingItem()) return;
        if (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL) return;

        if (mc.player.getAttacking() instanceof PlayerEntity) lastAttackAge = mc.player.age;

        if (place.get() && placeClock == 0 && mc.crosshairTarget instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            if (isCrystalBase(pos)
                    && pos.isWithinDistance(mc.player.getPos(), PLACE_RANGE)
                    && canPlaceCrystal(pos)
                    && !placePending(pos)) {
                ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                if (result.isAccepted()) mc.player.swingHand(Hand.MAIN_HAND);
                lastPlacePos = pos.toImmutable();
                lastPlaceTick = mc.world.getTime();
                placeClock = placeDelay.getInt();
            }
        }

        if (breakCrystal.get() && breakClock == 0 && damageTickReady()
                && mc.crosshairTarget instanceof EntityHitResult ehit
                && ehit.getEntity() instanceof EndCrystalEntity crystal && crystal.isAlive()) {
            boolean pending = crystal.getId() == lastHitId && mc.world.getTime() - lastHitTick < CONFIRM_TICKS;
            if (!pending && estimateSelfDamage(crystal.getPos()) <= maxSelfDamage.getInt()) {
                mc.interactionManager.attackEntity(mc.player, crystal);
                mc.player.swingHand(Hand.MAIN_HAND);
                lastHitId = crystal.getId();
                lastHitTick = mc.world.getTime();
                breakClock = breakDelay.getInt();
            }
        }
    }

    private boolean damageTickReady() {
        if (!damageTick.get()) return true;
        return mc.player.getAttacking() instanceof PlayerEntity
                || mc.world.getPlayers().stream().anyMatch(p -> p != mc.player && p.hurtTime == 0)
                || mc.player.age - lastAttackAge > 12;
    }

    private boolean placePending(BlockPos pos) {
        return pos.equals(lastPlacePos) && mc.world.getTime() - lastPlaceTick < CONFIRM_TICKS;
    }

    private boolean isCrystalBase(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        return state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
    }

    private boolean canPlaceCrystal(BlockPos base) {
        BlockPos up = base.up();
        if (!mc.world.isAir(up)) return false;
        double x = up.getX(), y = up.getY(), z = up.getZ();
        return mc.world.getOtherEntities(null, new Box(x, y, z, x + 1.0, y + 2.0, z + 1.0)).isEmpty();
    }

    /** Rough self damage from a crystal at {@code pos}: vanilla blast formula + exposure, ignoring armor (so it errs high). */
    private float estimateSelfDamage(Vec3d pos) {
        double distance = mc.player.getPos().distanceTo(pos);
        if (distance > 12.0) return 0f;
        double exposure = exposure(pos);
        double impact = (1.0 - distance / 12.0) * exposure;
        return (float) ((impact * impact + impact) / 2.0 * 7.0 * 12.0 + 1.0);
    }

    /** Fraction of the player's hitbox that a blast at {@code source} reaches (same grid-raycast idea as vanilla). */
    private double exposure(Vec3d source) {
        Box box = mc.player.getBoundingBox();
        double dx = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
        double dy = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
        double dz = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
        double offX = (1.0 - Math.floor(1.0 / dx) * dx) / 2.0;
        double offZ = (1.0 - Math.floor(1.0 / dz) * dz) / 2.0;
        if (dx < 0 || dy < 0 || dz < 0) return 1.0;

        int hit = 0, total = 0;
        for (double x = 0.0; x <= 1.0; x += dx) {
            for (double y = 0.0; y <= 1.0; y += dy) {
                for (double z = 0.0; z <= 1.0; z += dz) {
                    Vec3d point = new Vec3d(
                            MathHelper.lerp(x, box.minX, box.maxX) + offX,
                            MathHelper.lerp(y, box.minY, box.maxY),
                            MathHelper.lerp(z, box.minZ, box.maxZ) + offZ);
                    HitResult r = mc.world.raycast(new RaycastContext(point, source,
                            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
                    if (r.getType() == HitResult.Type.MISS) hit++;
                    total++;
                }
            }
        }
        return total == 0 ? 1.0 : (double) hit / total;
    }
}
