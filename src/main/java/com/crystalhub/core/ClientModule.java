package com.crystalhub.core;

import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.Setting;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Base class for every Crystal Hub module. */
public abstract class ClientModule {
    protected static final Logger LOGGER = LoggerFactory.getLogger("CrystalHub/Module");

    protected final MinecraftClient mc = MinecraftClient.getInstance();

    private final String name;
    private final String description;
    private final Category category;
    private final int defaultKey;
    private final List<Setting<?>> settings = new ArrayList<>();

    protected boolean enabled;
    private int key;
    private BooleanSetting holdSetting;

    protected ClientModule(String name, String description, Category category, int defaultKey) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.defaultKey = defaultKey;
        this.key = defaultKey;
    }

    // ----- lifecycle hooks -----
    protected void onEnable() {}
    protected void onDisable() {}
    public void onTick() {}

    /** Return false when the module cannot be turned on right now (e.g. no world loaded). */
    protected boolean canEnable() { return true; }

    /** Only modules that return true here keep their on/off state in the config file. */
    public boolean persistsEnabled() { return false; }

    /** Opt-in: modules returning true get an "Advanced GUI" row in the ClickGUI that opens the styled settings screen. */
    public boolean hasAdvancedScreen() { return false; }

    // ----- state -----
    public final void setEnabled(boolean value) {
        if (value == enabled) return;
        if (value && !canEnable()) return;
        enabled = value;
        try {
            if (value) onEnable(); else onDisable();
        } catch (Throwable t) {
            LOGGER.error("Module {} failed during {}", name, value ? "enable" : "disable", t);
            if (value) {
                enabled = false;
                try { onDisable(); } catch (Throwable ignored) { }
            }
        }
    }

    public final void toggle() { setEnabled(!enabled); }

    public final boolean isEnabled() { return enabled; }

    // ----- settings -----
    protected <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    /** Marks a BooleanSetting as the "hold to use" switch of this module. */
    protected void useHoldSetting(BooleanSetting setting) { this.holdSetting = setting; }

    public boolean isHoldMode() { return holdSetting != null && holdSetting.get(); }

    public List<Setting<?>> getSettings() { return Collections.unmodifiableList(settings); }

    // ----- meta -----
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public int getKey() { return key; }
    public void setKey(int key) { this.key = key; }
    public int getDefaultKey() { return defaultKey; }
}
