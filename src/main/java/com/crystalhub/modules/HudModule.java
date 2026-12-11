package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;

/** Master switch + per-element toggles for the HUD (rendering lives in HudRenderer). */
public class HudModule extends ClientModule {
    public final BooleanSetting watermark = add(new BooleanSetting("Watermark", true));
    public final BooleanSetting fps = add(new BooleanSetting("FPS", true));
    public final BooleanSetting cps = add(new BooleanSetting("CPS", true));
    public final BooleanSetting coordinates = add(new BooleanSetting("Coordinates", true));
    public final BooleanSetting ping = add(new BooleanSetting("Ping", true));
    public final BooleanSetting activeModules = add(new BooleanSetting("Active Modules", true));

    public HudModule() {
        super("HUD", "Watermark, FPS, CPS, coordinates, ping and active module list.", Category.UTILITY, -1);
        this.enabled = true;
    }

    @Override
    public boolean persistsEnabled() { return true; }
}
