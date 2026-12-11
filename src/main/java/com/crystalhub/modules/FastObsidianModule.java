package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.Items;

/**
 * Faster obsidian placing (use delay) and faster re-mining of obsidian (delay between breaks).
 * Block hardness / break speed itself is controlled by the server and is not changed.
 */
public class FastObsidianModule extends ClientModule {
    private final BooleanSetting fastPlace = add(new BooleanSetting("Fast Place", true));
    private final NumberSetting placeDelay = add(new NumberSetting("Place Delay", 1, 0, 4, 1));
    private final BooleanSetting fastBreak = add(new BooleanSetting("Fast Break", true));
    private final NumberSetting breakDelay = add(new NumberSetting("Break Delay", 1, 0, 5, 1));

    public FastObsidianModule() {
        super("Fast Obsidian", "Faster Obsidian placing and re-mining delay.", Category.COMBAT, -1);
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;

        if (fastPlace.get() && FastUse.holding(mc, true, Items.OBSIDIAN, Items.CRYING_OBSIDIAN)) {
            FastUse.limitUseCooldown(mc, placeDelay.getInt());
        }

        if (fastBreak.get()) {
            BlockState target = FastUse.targetedBlock(mc);
            if (target != null && (target.isOf(Blocks.OBSIDIAN) || target.isOf(Blocks.CRYING_OBSIDIAN))) {
                FastUse.limitBreakCooldown(mc, breakDelay.getInt());
            }
        }
    }
}
