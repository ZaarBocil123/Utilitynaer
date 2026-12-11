package com.crystalhub.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/** Polls module keybinds every tick (toggle or hold mode). */
public class KeybindManager {
    private final ModuleManager modules;
    private final Map<ClientModule, Boolean> down = new HashMap<>();

    public KeybindManager(ModuleManager modules) { this.modules = modules; }

    public void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getWindow() == null) return;
        long handle = mc.getWindow().getHandle();
        boolean canAct = mc.currentScreen == null;

        for (ClientModule module : modules.getAll()) {
            int key = module.getKey();
            if (key < 0) {
                down.remove(module);
                continue;
            }
            boolean now = InputUtil.isKeyPressed(handle, key);
            boolean was = down.getOrDefault(module, false);
            if (now == was) continue;
            down.put(module, now);

            if (module.isHoldMode()) {
                if (now && canAct) module.setEnabled(true);
                else if (!now) module.setEnabled(false);
            } else if (now && canAct) {
                module.toggle();
            }
        }
    }

    public static String keyName(int key) {
        if (key < 0) return "NONE";
        try {
            String s = InputUtil.fromKeyCode(key, GLFW.glfwGetKeyScancode(key)).getLocalizedText().getString();
            return s.length() > 10 ? s.substring(0, 10) : s.toUpperCase();
        } catch (Throwable t) {
            return "KEY " + key;
        }
    }
}
