package com.crystalhub;

import com.crystalhub.config.ConfigManager;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.ModuleManager;
import com.crystalhub.event.EventManager;
import com.crystalhub.event.HudRenderEvent;
import com.crystalhub.event.TickEvent;
import com.crystalhub.gui.ClickGuiScreen;
import com.crystalhub.hud.HudRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import com.crystalhub.modules.BlockEspModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CrystalHubClient implements ClientModInitializer {
    public static final String MOD_ID = "crystalhub";
    public static final Logger LOGGER = LoggerFactory.getLogger("CrystalHub");

    private static volatile CrystalHubClient instance;

    private EventManager events;
    private ModuleManager modules;
    private ConfigManager config;
    private HudRenderer hud;
    private KeyBinding openGuiKey;
    private ClickGuiScreen gui;

    public static CrystalHubClient getInstance() { return instance; }

    /** Null-safe module lookup used by mixins. */
    public static <T extends ClientModule> T module(Class<T> type) {
        CrystalHubClient c = instance;
        return c == null || c.modules == null ? null : c.modules.get(type);
    }

    @Override
    public void onInitializeClient() {
        events = new EventManager();
        modules = new ModuleManager(events);
        config = new ConfigManager(modules);
        config.load();
        hud = new HudRenderer(events, modules);
        instance = this;

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.crystalhub.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.crystalhub"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                if (client.currentScreen == null) openGui(client);
            }
            events.post(TickEvent.INSTANCE);
        });

        HudRenderCallback.EVENT.register((context, tickCounter) ->
                events.post(new HudRenderEvent(context, tickCounter.getTickDelta(false))));

        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            BlockEspModule esp = modules.get(BlockEspModule.class);
            if (esp != null && esp.isEnabled()) {
                try {
                    esp.render(context);
                } catch (Throwable t) {
                    LOGGER.error("Block ESP render failed, disabling", t);
                    esp.setEnabled(false);
                }
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> config.save());

        LOGGER.info("Crystal Hub loaded with {} modules", modules.getAll().size());
    }

    private void openGui(MinecraftClient client) {
        if (gui == null) gui = new ClickGuiScreen(modules, config, openGuiKey);
        gui.resetAnimation();
        client.setScreen(gui);
    }

    public ModuleManager getModules() { return modules; }
    public ConfigManager getConfig() { return config; }
    public EventManager getEvents() { return events; }
}
