package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.Items;

/**
 * Removes the client-side right-click repeat delay while holding an End Crystal.
 * No packets are modified; the server still validates every placement.
 */
public class FastCrystalModule extends ClientModule {
    private final NumberSetting delay = add(new NumberSetting("Place Delay", 0, 0, 4, 1));
    private final BooleanSetting offhand = add(new BooleanSetting("Include Offhand", true));
    private final BooleanSetting onlyValidBase = add(new BooleanSetting("Only On Obsidian/Bedrock", false));

    public FastCrystalModule() {
        super("Fast Crystal", "Faster End Crystal placement (client-side use delay).", Category.COMBAT, -1);
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;
        if (!FastUse.holding(mc, offhand.get(), Items.END_CRYSTAL)) return;
        if (onlyValidBase.get()) {
            BlockState target = FastUse.targetedBlock(mc);
            if (target == null || !(target.isOf(Blocks.OBSIDIAN) || target.isOf(Blocks.BEDROCK))) return;
        }
        FastUse.limitUseCooldown(mc, delay.getInt());
    }
}
