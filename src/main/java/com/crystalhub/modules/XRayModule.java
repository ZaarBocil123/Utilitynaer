package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

import java.util.HashSet;
import java.util.Set;

/**
 * Ore visualisation: only chosen ore blocks are drawn, everything else is culled.
 * Works with vanilla chunk rendering (not with Sodium). Use it only in single-player or on
 * servers whose rules allow it.
 */
public class XRayModule extends ClientModule {
    private static volatile boolean active;
    private static volatile Set<Block> visible = Set.of();

    private final BooleanSetting coal = add(new BooleanSetting("Coal", true));
    private final BooleanSetting iron = add(new BooleanSetting("Iron", true));
    private final BooleanSetting copper = add(new BooleanSetting("Copper", true));
    private final BooleanSetting gold = add(new BooleanSetting("Gold", true));
    private final BooleanSetting redstone = add(new BooleanSetting("Redstone", true));
    private final BooleanSetting lapis = add(new BooleanSetting("Lapis", true));
    private final BooleanSetting diamond = add(new BooleanSetting("Diamond", true));
    private final BooleanSetting emerald = add(new BooleanSetting("Emerald", true));
    private final BooleanSetting netherOres = add(new BooleanSetting("Nether Ores", true));
    private final BooleanSetting ancientDebris = add(new BooleanSetting("Ancient Debris", true));
    private final BooleanSetting fullbright = add(new BooleanSetting("Fullbright", true));

    private boolean hadNightVision;
    private int effectTimer;

    public XRayModule() {
        super("X-Ray", "Shows only ores. Single-player / allowed servers only.", Category.RENDER, -1);
        BooleanSetting[] oreSettings = {coal, iron, copper, gold, redstone, lapis, diamond, emerald, netherOres, ancientDebris};
        for (BooleanSetting s : oreSettings) s.onChange(this::onOreSettingChanged);
        rebuild();
    }

    public static boolean isActive() { return active; }

    public static boolean isVisible(Block block) { return visible.contains(block); }

    @Override
    protected boolean canEnable() { return mc.world != null && mc.player != null; }

    @Override
    protected void onEnable() {
        rebuild();
        hadNightVision = mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION);
        effectTimer = 0;
        active = true;
        mc.chunkCullingEnabled = false;
        reloadWorld();
    }

    @Override
    protected void onDisable() {
        active = false;
        mc.chunkCullingEnabled = true;
        if (mc.player != null && !hadNightVision) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        reloadWorld();
    }

    @Override
    public void onTick() {
        if (mc.world == null || mc.player == null) {
            setEnabled(false);
            return;
        }
        mc.chunkCullingEnabled = false;
        if (fullbright.get() && !hadNightVision && effectTimer-- <= 0) {
            effectTimer = 20;
            mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 1000, 0, false, false, false));
        }
    }

    private void onOreSettingChanged() {
        rebuild();
        if (enabled) reloadWorld();
    }

    private void reloadWorld() {
        if (mc.worldRenderer != null && mc.world != null) mc.worldRenderer.reload();
    }

    private void rebuild() {
        Set<Block> set = new HashSet<>();
        if (coal.get()) { set.add(Blocks.COAL_ORE); set.add(Blocks.DEEPSLATE_COAL_ORE); }
        if (iron.get()) { set.add(Blocks.IRON_ORE); set.add(Blocks.DEEPSLATE_IRON_ORE); }
        if (copper.get()) { set.add(Blocks.COPPER_ORE); set.add(Blocks.DEEPSLATE_COPPER_ORE); }
        if (gold.get()) { set.add(Blocks.GOLD_ORE); set.add(Blocks.DEEPSLATE_GOLD_ORE); }
        if (redstone.get()) { set.add(Blocks.REDSTONE_ORE); set.add(Blocks.DEEPSLATE_REDSTONE_ORE); }
        if (lapis.get()) { set.add(Blocks.LAPIS_ORE); set.add(Blocks.DEEPSLATE_LAPIS_ORE); }
        if (diamond.get()) { set.add(Blocks.DIAMOND_ORE); set.add(Blocks.DEEPSLATE_DIAMOND_ORE); }
        if (emerald.get()) { set.add(Blocks.EMERALD_ORE); set.add(Blocks.DEEPSLATE_EMERALD_ORE); }
        if (netherOres.get()) { set.add(Blocks.NETHER_GOLD_ORE); set.add(Blocks.NETHER_QUARTZ_ORE); }
        if (ancientDebris.get()) set.add(Blocks.ANCIENT_DEBRIS);
        visible = Set.copyOf(set);
    }
}
