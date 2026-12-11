package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.NumberSetting;
import net.minecraft.item.Items;

/** Removes the client-side right-click repeat delay while holding an Experience Bottle. */
public class FastExpModule extends ClientModule {
    private final NumberSetting delay = add(new NumberSetting("Throw Delay", 0, 0, 4, 1));
    private final BooleanSetting offhand = add(new BooleanSetting("Include Offhand", true));

    public FastExpModule() {
        super("Fast EXP", "Faster XP Bottle throwing (client-side use delay).", Category.UTILITY, -1);
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;
        if (FastUse.holding(mc, offhand.get(), Items.EXPERIENCE_BOTTLE)) {
            FastUse.limitUseCooldown(mc, delay.getInt());
        }
    }
}
