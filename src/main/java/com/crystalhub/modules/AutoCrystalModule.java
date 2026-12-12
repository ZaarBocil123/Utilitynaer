package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.ModeSetting;
import com.crystalhub.core.setting.NumberSetting;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Auto Crystal: places End Crystals on Obsidian/Bedrock next to a nearby target and detonates
 * crystals that would hurt the target more than they hurt you.
 *
 * Everything goes through the normal client interaction manager (same packets as a manual
 * right/left click), the server still validates every action. Damage numbers are an estimate of the
 * vanilla explosion formula (distance, exposure, difficulty, armor) - enchantments and potion effects
 * are not simulated.
 */
public class AutoCrystalModule extends ClientModule {
    private static final String[] PRESETS = {"Custom", "Safe", "Balanced", "Aggressive"};
    /** Crystal explosion power in vanilla. */
    private static final float POWER = 6.0f;
    /** Armor toughness is not read from the target; diamond-level is assumed. */
    private static final float TOUGHNESS_GUESS = 2.0f;
    /** Max placement candidates that get the (expensive) exact exposure check per attempt. */
    private static final int EXACT_CHECKS = 10;
    private static final int MAX_TARGETS = 3;

    // ----- settings (order = order in the GUI) -----
    private final ModeSetting mode = add(new ModeSetting("Mode", "Place & Break", "Place & Break", "Place Only", "Break Only"));
    private final ModeSetting preset = add(new ModeSetting("Preset", PRESETS[0], PRESETS));
    private final NumberSetting placeDelay = add(new NumberSetting("Place Delay", 2, 0, 10, 1));
    private final NumberSetting breakDelay = add(new NumberSetting("Break Delay", 1, 0, 10, 1));
    private final NumberSetting targetRange = add(new NumberSetting("Target Range", 10, 3, 16, 1));
    private final NumberSetting placeRange = add(new NumberSetting("Place Range", 4.5, 1, 6, 0.5));
    private final NumberSetting breakRange = add(new NumberSetting("Break Range", 3.0, 1, 6, 0.5));
    private final NumberSetting minDamage = add(new NumberSetting("Min Damage", 4, 1, 20, 0.5));
    private final NumberSetting maxSelfDamage = add(new NumberSetting("Max Self Damage", 6, 0, 20, 0.5));
    private final BooleanSetting antiSuicide = add(new BooleanSetting("Anti Suicide", true));
    private final BooleanSetting offhand = add(new BooleanSetting("Include Offhand", true));
    private final BooleanSetting targetMobs = add(new BooleanSetting("Target Mobs", false));
    private final BooleanSetting pauseUsing = add(new BooleanSetting("Pause When Using Item", true));
    private final BooleanSetting hold = add(new BooleanSetting("Hold To Use", false));
    private final BooleanSetting notifications = add(new BooleanSetting("Notifications", true));

    private int placeTimer;
    private int breakTimer;
    private boolean applyingPreset;

    public AutoCrystalModule() {
        super("Auto Crystal",
                "Places End Crystals near a target and detonates them when the damage trade is good.",
                Category.COMBAT, -1);
        useHoldSetting(hold);

        // Preset <-> manual values: picking a preset writes its values, editing a value switches back to Custom.
        preset.onChange(this::applyPreset);
        Runnable markCustom = () -> {
            if (!applyingPreset && !preset.is(PRESETS[0])) preset.set(PRESETS[0]);
        };
        placeDelay.onChange(markCustom);
        breakDelay.onChange(markCustom);
        placeRange.onChange(markCustom);
        breakRange.onChange(markCustom);
        minDamage.onChange(markCustom);
        maxSelfDamage.onChange(markCustom);
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public boolean persistsEnabled() { return true; }

    @Override
    public boolean hasAdvancedScreen() { return true; }

    @Override
    protected void onEnable() {
        placeTimer = 0;
        breakTimer = 0;
        notifyState(true);
    }

    @Override
    protected void onDisable() { notifyState(false); }

    private void notifyState(boolean on) {
        if (!notifications.get() || mc.player == null) return;
        Text msg = Text.literal("Auto Crystal ").formatted(Formatting.LIGHT_PURPLE)
                .append(Text.literal(on ? "enabled" : "disabled").formatted(on ? Formatting.AQUA : Formatting.GRAY));
        mc.player.sendMessage(msg, true);
    }

    private void applyPreset() {
        applyingPreset = true;
        try {
            switch (preset.get()) {
                case "Safe" -> applyValues(4, 3, 4.0, 3.0, 6.0, 4.0);
                case "Balanced" -> applyValues(2, 1, 4.5, 3.0, 4.0, 6.0);
                case "Aggressive" -> applyValues(0, 0, 4.5, 3.5, 2.0, 10.0);
                default -> { /* Custom keeps the current values */ }
            }
        } finally {
            applyingPreset = false;
        }
    }

    private void applyValues(int place, int brk, double pRange, double bRange, double minDmg, double maxSelf) {
        placeDelay.set((double) place);
        breakDelay.set((double) brk);
        placeRange.set(pRange);
        breakRange.set(bRange);
        minDamage.set(minDmg);
        maxSelfDamage.set(maxSelf);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            placeTimer = 0;
            breakTimer = 0;
            return;
        }
        if (placeTimer > 0) placeTimer--;
        if (breakTimer > 0) breakTimer--;

        if (mc.currentScreen != null) return;
        if (!mc.player.isAlive() || mc.player.isSpectator()) return;
        if (pauseUsing.get() && mc.player.isUsingItem()) return;

        List<LivingEntity> targets = findTargets();
        if (targets.isEmpty()) return;

        boolean doBreak = !mode.is("Place Only");
        boolean doPlace = !mode.is("Break Only");

        if (doBreak && breakTimer <= 0 && breakBest(targets)) {
            breakTimer = breakDelay.getInt();
        }
        if (doPlace && placeTimer <= 0 && placeBest(targets)) {
            placeTimer = placeDelay.getInt();
        }
    }

    // ------------------------------------------------------------------ targets

    private List<LivingEntity> findTargets() {
        double range = targetRange.get();
        Vec3d me = mc.player.getPos();
        Box area = mc.player.getBoundingBox().expand(range);
        List<LivingEntity> list = new ArrayList<>(mc.world.getEntitiesByClass(LivingEntity.class, area, e -> {
            if (e == mc.player || !e.isAlive() || e.isSpectator()) return false;
            if (e.squaredDistanceTo(me) > range * range) return false;
            if (e instanceof PlayerEntity p) return !p.isCreative();
            return targetMobs.get() && e instanceof HostileEntity;
        }));
        list.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(me)));
        return list.size() > MAX_TARGETS ? new ArrayList<>(list.subList(0, MAX_TARGETS)) : list;
    }

    // ------------------------------------------------------------------ break

    private boolean breakBest(List<LivingEntity> targets) {
        Vec3d eye = mc.player.getEyePos();
        double range = breakRange.get();
        Box area = new Box(eye, eye).expand(range + 2.0);

        List<EndCrystalEntity> crystals = mc.world.getEntitiesByClass(EndCrystalEntity.class, area,
                c -> c.isAlive() && distanceToBox(eye, c.getBoundingBox()) <= range);

        EndCrystalEntity best = null;
        float bestScore = -Float.MAX_VALUE;
        for (EndCrystalEntity crystal : crystals) {
            Vec3d center = crystal.getPos();
            float self = damageTo(mc.player, center);
            if (!selfDamageOk(self)) continue;
            float dmg = bestTargetDamage(center, targets);
            if (dmg < minDamage.getFloat()) continue;
            float score = dmg - self;
            if (score > bestScore) {
                bestScore = score;
                best = crystal;
            }
        }
        if (best == null) return false;

        mc.interactionManager.attackEntity(mc.player, best);
        mc.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    // ------------------------------------------------------------------ place

    private boolean placeBest(List<LivingEntity> targets) {
        Hand hand = crystalHand();
        if (hand == null) return false;

        Vec3d eye = mc.player.getEyePos();
        double range = placeRange.get();
        int r = (int) Math.ceil(range);
        BlockPos origin = mc.player.getBlockPos();
        float min = minDamage.getFloat();

        // 1) cheap pass: valid bases + optimistic damage (full exposure)
        List<Candidate> candidates = new ArrayList<>();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (eye.squaredDistanceTo(Vec3d.ofCenter(pos)) > range * range) continue;
                    if (!canPlaceCrystal(pos)) continue;
                    Vec3d top = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                    float upper = 0f;
                    for (LivingEntity t : targets) upper = Math.max(upper, rawDamage(t, top, 1.0f));
                    if (upper < min) continue;
                    candidates.add(new Candidate(pos.toImmutable(), top, upper));
                }
            }
        }
        if (candidates.isEmpty()) return false;
        candidates.sort((a, b) -> Float.compare(b.upper, a.upper));

        // 2) exact pass on the most promising few
        Candidate best = null;
        float bestScore = -Float.MAX_VALUE;
        int checked = 0;
        for (Candidate c : candidates) {
            if (checked++ >= EXACT_CHECKS) break;
            float self = damageTo(mc.player, c.top);
            if (!selfDamageOk(self)) continue;
            float dmg = bestTargetDamage(c.top, targets);
            if (dmg < min) continue;
            float score = dmg - self;
            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        if (best == null) return false;

        BlockHitResult hit = new BlockHitResult(best.top, Direction.UP, best.pos, false);
        ActionResult result = mc.interactionManager.interactBlock(mc.player, hand, hit);
        if (result.isAccepted()) {
            mc.player.swingHand(hand);
            return true;
        }
        return false;
    }

    private Hand crystalHand() {
        if (mc.player.getMainHandStack().isOf(Items.END_CRYSTAL)) return Hand.MAIN_HAND;
        if (offhand.get() && mc.player.getOffHandStack().isOf(Items.END_CRYSTAL)) return Hand.OFF_HAND;
        return null;
    }

    /** Same conditions vanilla checks for an End Crystal item on a block. */
    private boolean canPlaceCrystal(BlockPos base) {
        var state = mc.world.getBlockState(base);
        if (!(state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK))) return false;
        BlockPos above = base.up();
        if (!mc.world.isAir(above)) return false;
        Box space = new Box(base.getX(), base.getY() + 1.0, base.getZ(), base.getX() + 1.0, base.getY() + 3.0, base.getZ() + 1.0);
        return mc.world.getOtherEntities(null, space).isEmpty();
    }

    private record Candidate(BlockPos pos, Vec3d top, float upper) {}

    // ------------------------------------------------------------------ damage estimate

    private boolean selfDamageOk(float self) {
        if (self > maxSelfDamage.getFloat()) return false;
        if (antiSuicide.get()) {
            float hp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
            if (self >= hp - 1.0f) return false;
        }
        return true;
    }

    private float bestTargetDamage(Vec3d center, List<LivingEntity> targets) {
        float best = 0f;
        for (LivingEntity t : targets) best = Math.max(best, damageTo(t, center));
        return best;
    }

    /** Estimated damage the explosion at {@code center} deals to {@code entity}. */
    private float damageTo(LivingEntity entity, Vec3d center) {
        if (entity instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) return 0f;
        double dist = Math.sqrt(entity.squaredDistanceTo(center));
        if (dist > POWER * 2.0) return 0f;
        return rawDamage(entity, center, exposure(center, entity));
    }

    private float rawDamage(LivingEntity entity, Vec3d center, float exposure) {
        double q = Math.sqrt(entity.squaredDistanceTo(center)) / (POWER * 2.0);
        if (q > 1.0) return 0f;
        double impact = (1.0 - q) * exposure;
        float damage = (float) Math.floor((impact * impact + impact) / 2.0 * 7.0 * (POWER * 2.0) + 1.0);

        if (entity instanceof PlayerEntity) {
            Difficulty difficulty = mc.world.getDifficulty();
            if (difficulty == Difficulty.PEACEFUL) return 0f;
            if (difficulty == Difficulty.EASY) damage = Math.min(damage / 2.0f + 1.0f, damage);
            else if (difficulty == Difficulty.HARD) damage = damage * 3.0f / 2.0f;
        }

        // armor reduction (vanilla formula, toughness assumed)
        float armor = entity.getArmor();
        float f = 2.0f + TOUGHNESS_GUESS / 4.0f;
        float reduction = MathHelper.clamp(armor - damage / f, armor * 0.2f, 20.0f);
        return Math.max(0f, damage * (1.0f - reduction / 25.0f));
    }

    /** Fraction of the entity's bounding box that is not blocked from the explosion center (vanilla sampling). */
    private float exposure(Vec3d source, Entity entity) {
        Box box = entity.getBoundingBox();
        double dx = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
        double dy = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
        double dz = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
        if (dx < 0.0 || dy < 0.0 || dz < 0.0) return 0f;
        double ox = (1.0 - Math.floor(1.0 / dx) * dx) / 2.0;
        double oz = (1.0 - Math.floor(1.0 / dz) * dz) / 2.0;

        int clear = 0, total = 0;
        for (double x = 0.0; x <= 1.0; x += dx) {
            for (double y = 0.0; y <= 1.0; y += dy) {
                for (double z = 0.0; z <= 1.0; z += dz) {
                    Vec3d point = new Vec3d(
                            MathHelper.lerp(x, box.minX, box.maxX) + ox,
                            MathHelper.lerp(y, box.minY, box.maxY),
                            MathHelper.lerp(z, box.minZ, box.maxZ) + oz);
                    RaycastContext ctx = new RaycastContext(point, source,
                            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, entity);
                    if (mc.world.raycast(ctx).getType() == HitResult.Type.MISS) clear++;
                    total++;
                }
            }
        }
        return total == 0 ? 0f : (float) clear / (float) total;
    }

    private static double distanceToBox(Vec3d p, Box b) {
        double dx = Math.max(Math.max(b.minX - p.x, 0.0), p.x - b.maxX);
        double dy = Math.max(Math.max(b.minY - p.y, 0.0), p.y - b.maxY);
        double dz = Math.max(Math.max(b.minZ - p.z, 0.0), p.z - b.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
