package com.crystalhub.config;

import com.crystalhub.core.ClientModule;
import com.crystalhub.core.ModuleManager;
import com.crystalhub.core.setting.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Saves keybinds, module settings and ClickGUI panel positions to config/crystalhub.json. */
public class ConfigManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("CrystalHub/Config");

    private final ModuleManager modules;
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("crystalhub.json");
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Map<String, int[]> panelPositions = new HashMap<>();

    public ConfigManager(ModuleManager modules) { this.modules = modules; }

    public int[] getPanelPosition(String id) { return panelPositions.get(id); }

    public void setPanelPosition(String id, int x, int y) { panelPositions.put(id, new int[]{x, y}); }

    public void load() {
        if (!Files.exists(file)) return;
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonObject()) return;
            JsonObject root = parsed.getAsJsonObject();

            JsonObject mods = root.has("modules") && root.get("modules").isJsonObject()
                    ? root.getAsJsonObject("modules") : new JsonObject();
            for (ClientModule module : modules.getAll()) {
                if (!mods.has(module.getName()) || !mods.get(module.getName()).isJsonObject()) continue;
                JsonObject mo = mods.getAsJsonObject(module.getName());
                try {
                    if (mo.has("key") && mo.get("key").isJsonPrimitive()) module.setKey(mo.get("key").getAsInt());
                    if (module.persistsEnabled() && mo.has("enabled") && mo.get("enabled").isJsonPrimitive()) {
                        module.setEnabled(mo.get("enabled").getAsBoolean());
                    }
                    JsonObject so = mo.has("settings") && mo.get("settings").isJsonObject()
                            ? mo.getAsJsonObject("settings") : new JsonObject();
                    for (Setting<?> setting : module.getSettings()) {
                        if (so.has(setting.getName())) setting.fromJson(so.get(setting.getName()));
                    }
                } catch (Exception e) {
                    LOGGER.warn("Ignoring invalid config entry for {}", module.getName(), e);
                }
            }

            modules.dedupeKeys();

            if (root.has("gui") && root.get("gui").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("gui").entrySet()) {
                    if (e.getKey().equals("KEYBINDS")) continue; // legacy panel, removed
                    if (e.getValue().isJsonArray() && e.getValue().getAsJsonArray().size() == 2) {
                        JsonArray arr = e.getValue().getAsJsonArray();
                        panelPositions.put(e.getKey(), new int[]{arr.get(0).getAsInt(), arr.get(1).getAsInt()});
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Could not read {}; using defaults", file, e);
        }
    }

    public void save() {
        try {
            JsonObject root = new JsonObject();
            JsonObject mods = new JsonObject();
            for (ClientModule module : modules.getAll()) {
                JsonObject mo = new JsonObject();
                mo.addProperty("key", module.getKey());
                if (module.persistsEnabled()) mo.addProperty("enabled", module.isEnabled());
                JsonObject so = new JsonObject();
                for (Setting<?> setting : module.getSettings()) so.add(setting.getName(), setting.toJson());
                mo.add("settings", so);
                mods.add(module.getName(), mo);
            }
            root.add("modules", mods);

            JsonObject gui = new JsonObject();
            for (Map.Entry<String, int[]> e : panelPositions.entrySet()) {
                JsonArray arr = new JsonArray();
                arr.add(e.getValue()[0]);
                arr.add(e.getValue()[1]);
                gui.add(e.getKey(), arr);
            }
            root.add("gui", gui);

            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file)) {
                gson.toJson(root, writer);
            }
        } catch (Exception e) {
            LOGGER.error("Could not save {}", file, e);
        }
    }
}
