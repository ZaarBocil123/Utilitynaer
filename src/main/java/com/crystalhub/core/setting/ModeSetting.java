package com.crystalhub.core.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.List;

public class ModeSetting extends Setting<String> {
    private final List<String> modes;

    public ModeSetting(String name, String defaultValue, String... modes) {
        super(name, defaultValue);
        this.modes = List.of(modes);
    }

    public List<String> getModes() { return modes; }

    public boolean is(String mode) { return value.equals(mode); }

    public void cycle(boolean forward) {
        int i = modes.indexOf(value);
        int next = forward ? (i + 1) % modes.size() : (i - 1 + modes.size()) % modes.size();
        set(modes.get(next));
    }

    @Override
    protected String sanitize(String input) {
        return input != null && modes.contains(input) ? input : null;
    }

    @Override
    public JsonElement toJson() { return new JsonPrimitive(value); }

    @Override
    public void fromJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            set(element.getAsString());
        }
    }
}
