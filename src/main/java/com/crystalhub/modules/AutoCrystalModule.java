package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.ModeSetting;
import com.crystalhub.core.setting.NumberSetting;
import com.crystalhub.mixin.ClientPlayerInteractionManagerAccessor;
import com.crystalhub.mixin.MinecraftClientAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SwordItem;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

/**
 * Auto Crystal - replacement implementation ported from the Argon reference
 * (MinerovyLP/argon, tag build-20250925-e52e5bc, {@code AutoCrystal.java} + {@code CrystalUtils.java}).
 *
 * Crosshair driven "crystalling": while the activate key is held and an End Crystal is in the main hand,
 * the module places a crystal on the Obsidian/Bedrock block you are looking at and breaks the crystal
 * (or Slime) you are looking at. Every action goes through the normal client interaction manager.
 *
 * Differences to the reference (see README): the reference's Click Simulation is not ported (it needs a
 * Mouse accessor + a CPS HUD that CrystalHub does not have) and the activate key is a mode setting
 * instead of a KeybindSetting, because CrystalHub has no keybind-type setting.
 */
public class AutoCrystalModule extends ClientModule {
    private static final String[] ACTIVATE_KEYS = {"Right Mouse", "Left Mouse", "Middle Mouse", "Always"};

    // ----- settings (order = order in the GUI) -----
    private final ModeSetting activateKey = add(new ModeSetting("Activate Key", ACTIVATE_KEYS[0], ACTIVATE_KEYS));
    private final NumberSetting placeDelay = add(new NumberSetting("Place Delay", 0, 0, 20, 1));
    private final NumberSetting breakDelay = add(new NumberSetting("Break Delay", 0, 0, 20, 1));
    private final NumberSetting placeChance = add(new NumberSetting("Place Chance", 100, 0, 100, 1));
    private final NumberSetting breakChance = add(new NumberSetting("Break Chance", 100, 0, 100, 1));
    private final BooleanSetting stopOnKill = add(new BooleanSetting("Stop on Kill", false));
    private final BooleanSetting fakePunch = add(new BooleanSetting("Fake Punch", false));
    private final BooleanSetting damageTick = add(new BooleanSetting("Damage Tick", false));
    private final BooleanSetting antiWeakness = add(new BooleanSetting("Anti-Weakness", false));
    private final NumberSetting particleChance = add(new NumberSetting("Particle Chance", 20, 0, 100, 1));
    private final BooleanSetting hold = add(new BooleanSetting("Hold To Use", false));
    private final BooleanSetting notifications = add(new BooleanSetting("Notifications", true));

    private final Random random = new Random();
    private int placeClock;
    private int breakClock;
    /** True while the activate key is held (or "Always"); read by the doItemUse mixin. */
    private volatile boolean crystalling;

    public AutoCrystalModule() {
        super("Auto Crystal",
                "Automatically places and breaks End Crystals at your crosshair.",
                Category.COMBAT, -1);
        useHoldSetting(hold);
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public boolean persistsEnabled() { return true; }

    @Override
    public boolean hasAdvancedScreen() { return true; }

    @Override
    protected void onEnable() {
        placeClock = 0;
        breakClock = 0;
        crystalling = false;
        notifyState(true);
    }

    @Override
    protected void onDisable() {
        crystalling = false;
        notifyState(false);
    }

    private void notifyState(boolean on) {
        if (!notifications.get() || mc.player == null) return;
        Text msg = Text.literal("Auto Crystal ").formatted(Formatting.LIGHT_PURPLE)
                .append(Text.literal(on ? "enabled" : "disabled").formatted(on ? Formatting.AQUA : Formatting.GRAY));
        mc.player.sendMessage(msg, true);
    }

    /**
     * Called from the doItemUse mixin (reference: ItemUseListener). While crystalling, the vanilla
     * right-click on Obsidian/Bedrock is cancelled because the module already places the crystal.
     */
    public boolean shouldCancelItemUse() {
        if (!crystalling || mc.player == null || mc.world == null) return false;
        if (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL) return false;
        return mc.crosshairTarget instanceof BlockHitResult h
                && h.getType() == HitResult.Type.BLOCK
                && isCrystalBase(h.getBlockPos());
    }

    // ------------------------------------------------------------------ tick (ported from AutoCrystal#onTick)

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            crystalling = false;
            placeClock = 0;
            breakClock = 0;
            return;
        }
        if (mc.currentScreen != null) {
            crystalling = false;
            return;
        }

        boolean dontPlace = placeClock != 0;
        boolean dontBreak = breakClock != 0;

        if (stopOnKill.get() && isDeadBodyNearby()) return;

        int randomInt = random.nextInt(1, 101);

        if (dontPlace) placeClock--;
        if (dontBreak) breakClock--;

        if (mc.player.isUsingItem()) return;

        if (damageTick.get() && damageTickCheck()) return;

        if (!activatePressed()) {
            placeClock = 0;
            breakClock = 0;
            crystalling = false;
            return;
        }
        crystalling = true;

        if (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL) return;

        if (mc.crosshairTarget instanceof BlockHitResult hit) {
            if (mc.crosshairTarget.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = hit.getBlockPos();

                if (!dontPlace && randomInt <= placeChance.getInt()) {
                    // The reference's condition lacks parentheses (Obsidian always passed); the intended
                    // check is "Obsidian/Bedrock AND space for a crystal", which is what is used here.
                    if (isCrystalBase(pos) && canPlaceCrystalClientAssumeObsidian(pos)) {
                        placeBlock(hit);

                        if (fakePunch.get() && randomInt <= particleChance.getInt()) {
                            if (canPlaceCrystalClientAssumeObsidian(pos) && hit.getSide() == Direction.UP) {
                                mc.particleManager.addBlockBreakingParticles(pos, hit.getSide());
                            }
                        }
                        placeClock = placeDelay.getInt();
                    }
                }

                if (fakePunch.get() && !dontBreak && randomInt <= breakChance.getInt()) {
                    if (isCrystalBase(pos)) return;

                    mc.interactionManager.attackBlock(pos, hit.getSide());
                    mc.player.swingHand(Hand.MAIN_HAND);
                    mc.particleManager.addBlockBreakingParticles(pos, hit.getSide());
                    mc.interactionManager.updateBlockBreakingProgress(pos, hit.getSide());

                    breakClock = breakDelay.getInt();
                }
            }

            if (mc.crosshairTarget.getType() == HitResult.Type.MISS) {
                if (fakePunch.get() && !dontBreak && randomInt <= breakChance.getInt()) {
                    if (mc.interactionManager.hasLimitedAttackSpeed()) {
                        ((MinecraftClientAccessor) mc).crystalhub$setAttackCooldown(10);
                    }
                    mc.player.resetLastAttackedTicks();
                    mc.player.swingHand(Hand.MAIN_HAND);

                    breakClock = breakDelay.getInt();
                }
            }
        }

        randomInt = random.nextInt(1, 101);

        if (mc.crosshairTarget instanceof EntityHitResult hit) {
            if (!dontBreak && randomInt <= breakChance.getInt()) {
                Entity entity = hit.getEntity();
                boolean crystalLike = entity instanceof EndCrystalEntity || entity instanceof SlimeEntity;

                if (!fakePunch.get() && !crystalLike) return;

                int previousSlot = mc.player.getInventory().selectedSlot;

                if (crystalLike && antiWeakness.get() && cantBreakCrystal()) selectSword();

                hitEntity(entity);
                breakClock = breakDelay.getInt();

                if (antiWeakness.get()) setInvSlot(previousSlot);
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private boolean activatePressed() {
        if (activateKey.is("Always")) return true;
        int button = switch (activateKey.get()) {
            case "Left Mouse" -> GLFW.GLFW_MOUSE_BUTTON_LEFT;
            case "Middle Mouse" -> GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
            default -> GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        };
        return GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), button) == GLFW.GLFW_PRESS;
    }

    private boolean isCrystalBase(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        return state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
    }

    /** CrystalUtils#canPlaceCrystalClientAssumeObsidian. */
    private boolean canPlaceCrystalClientAssumeObsidian(BlockPos block) {
        BlockPos up = block.up();
        if (!mc.world.isAir(up)) return false;
        double x = up.getX(), y = up.getY(), z = up.getZ();
        return mc.world.getOtherEntities(null, new Box(x, y, z, x + 1.0, y + 2.0, z + 1.0)).isEmpty();
    }

    /** WorldUtils#placeBlock (main hand). */
    private void placeBlock(BlockHitResult hit) {
        ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        if (result.isAccepted()) mc.player.swingHand(Hand.MAIN_HAND);
    }

    /** WorldUtils#hitEntity. */
    private void hitEntity(Entity entity) {
        mc.interactionManager.attackEntity(mc.player, entity);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    /** WorldUtils#isDeadBodyNearby. */
    private boolean isDeadBodyNearby() {
        return mc.world.getPlayers().stream()
                .filter(p -> p != mc.player)
                .filter(p -> p.squaredDistanceTo(mc.player) <= 36)
                .anyMatch(PlayerEntity::isDead);
    }

    /** AutoCrystal#damageTickCheck. */
    private boolean damageTickCheck() {
        return mc.world.getPlayers().stream()
                .filter(e -> e != mc.player)
                .filter(e -> e.squaredDistanceTo(mc.player) < 36)
                .filter(e -> e.getLastAttacker() == null)
                .filter(e -> !e.isOnGround())
                .anyMatch(e -> e.hurtTime >= 2)
                && !(mc.player.getAttacking() instanceof PlayerEntity);
    }

    /** AutoCrystal#cantBreakCrystal. */
    private boolean cantBreakCrystal() {
        StatusEffectInstance weakness = mc.player.getStatusEffect(StatusEffects.WEAKNESS);
        StatusEffectInstance strength = mc.player.getStatusEffect(StatusEffects.STRENGTH);
        return !(weakness == null
                || (strength != null && strength.getAmplifier() > weakness.getAmplifier())
                || isTool(mc.player.getMainHandStack()));
    }

    /** WorldUtils#isTool. */
    private static boolean isTool(ItemStack stack) {
        Item item = stack.getItem();
        return item == Items.DIAMOND_SWORD || item == Items.DIAMOND_PICKAXE || item == Items.DIAMOND_AXE
                || item == Items.DIAMOND_SHOVEL || item == Items.DIAMOND_HOE
                || item == Items.NETHERITE_SWORD || item == Items.NETHERITE_PICKAXE || item == Items.NETHERITE_AXE
                || item == Items.NETHERITE_SHOVEL || item == Items.NETHERITE_HOE;
    }

    /** InventoryUtils#selectSword. */
    private void selectSword() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).getItem() instanceof SwordItem) {
                setInvSlot(i);
                return;
            }
        }
    }

    /** InventoryUtils#setInvSlot. */
    private void setInvSlot(int slot) {
        mc.player.getInventory().selectedSlot = slot;
        ((ClientPlayerInteractionManagerAccessor) mc.interactionManager).crystalhub$syncSelectedSlot();
    }
}
