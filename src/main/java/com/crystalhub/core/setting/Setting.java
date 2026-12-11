package com.crystalhub.core.setting;

import com.google.gson.JsonElement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class Setting<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger("CrystalHub/Setting");

    private final String name;
    private final T defaultValue;
    protected T value;
    private Runnable changeListener;

    protected Setting(String name, T defaultValue) {
        this.name = name;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public String getName() { return name; }

    public T get() { return value; }

    public void set(T newValue) {
        T sanitized = sanitize(newValue);
        if (sanitized == null || sanitized.equals(value)) return;
        this.value = sanitized;
        if (changeListener != null) {
            try {
                changeListener.run();
            } catch (Throwable t) {
                LOGGER.error("Setting change listener failed for {}", name, t);
            }
        }
    }

    public void reset() { set(defaultValue); }

    protected T sanitize(T input) { return input; }

    public Setting<T> onChange(Runnable listener) {
        this.changeListener = listener;
        return this;
    }

    public abstract JsonElement toJson();

    public abstract void fromJson(JsonElement element);
}
