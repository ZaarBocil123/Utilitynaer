package com.crystalhub.core;

import com.crystalhub.event.EventManager;
import com.crystalhub.event.TickEvent;
import com.crystalhub.modules.AutoCrystalModule;
import com.crystalhub.modules.BlockEspModule;
import com.crystalhub.modules.FastCrystalModule;
import com.crystalhub.modules.FastExpModule;
import com.crystalhub.modules.FastObsidianModule;
import com.crystalhub.modules.FreecamModule;
import com.crystalhub.modules.HudModule;
import com.crystalhub.modules.ZoomModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ModuleManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("CrystalHub/ModuleManager");

    private final Map<Class<? extends ClientModule>, ClientModule> modules = new LinkedHashMap<>();
    private final KeybindManager keybinds = new KeybindManager(this);

    public ModuleManager(EventManager events) {
        register(new FastCrystalModule());
        register(new FastObsidianModule());
        register(new AutoCrystalModule());
        register(new ZoomModule());
        register(new BlockEspModule());
        register(new FreecamModule());
        register(new FastExpModule());
        register(new HudModule());

        events.subscribe(TickEvent.class, e -> tick());
    }

    private void register(ClientModule module) { modules.put(module.getClass(), module); }

    private void tick() {
        keybinds.tick();
        for (ClientModule module : new ArrayList<>(modules.values())) {
            if (!module.isEnabled()) continue;
            try {
                module.onTick();
            } catch (Throwable t) {
                LOGGER.error("Module {} crashed in tick and was disabled", module.getName(), t);
                module.setEnabled(false);
            }
        }
    }

    /**
     * Single entry point for changing a module key. A key can belong to only one module, so any other
     * module holding the same key is unbound first (no duplicated keybinds). {@code -1} = unbound.
     */
    public void bind(ClientModule module, int key) {
        if (key >= 0) {
            for (ClientModule other : modules.values()) {
                if (other != module && other.getKey() == key) other.setKey(-1);
            }
        }
        module.setKey(key);
    }

    /** Removes duplicate keys after loading a config (first module in registration order keeps the key). */
    public void dedupeKeys() {
        Map<Integer, ClientModule> owners = new LinkedHashMap<>();
        for (ClientModule m : modules.values()) {
            int k = m.getKey();
            if (k < 0) continue;
            if (k == com.crystalhub.CrystalHubClient.OPEN_GUI_KEY) { m.setKey(-1); continue; }
            if (owners.containsKey(k)) m.setKey(-1); else owners.put(k, m);
        }
    }

    /** The module that currently owns this key, or null. */
    public ClientModule owner(int key) {
        if (key < 0) return null;
        for (ClientModule m : modules.values()) if (m.getKey() == key) return m;
        return null;
    }

    @SuppressWarnings("unchecked")
    public <T extends ClientModule> T get(Class<T> type) { return (T) modules.get(type); }

    public List<ClientModule> getAll() { return Collections.unmodifiableList(new ArrayList<>(modules.values())); }

    public List<ClientModule> getByCategory(Category category) {
        List<ClientModule> result = new ArrayList<>();
        for (ClientModule m : modules.values()) if (m.getCategory() == category) result.add(m);
        return result;
    }
}
