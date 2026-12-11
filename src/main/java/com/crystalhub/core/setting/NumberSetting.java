package com.crystalhub.core.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class NumberSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double step;

    public NumberSetting(String name, double defaultValue, double min, double max, double step) {
        super(name, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step;
        this.value = sanitize(defaultValue);
    }

    public double getMin() { return min; }
    public double getMax() { return max; }
    public double getStep() { return step; }

    public float getFloat() { return get().floatValue(); }
    public int getInt() { return (int) Math.round(get()); }

    @Override
    protected Double sanitize(Double input) {
        if (input == null || input.isNaN()) return null;
        double v = Math.max(min, Math.min(max, input));
        if (step > 0) v = min + Math.round((v - min) / step) * step;
        v = Math.max(min, Math.min(max, v));
        return Math.round(v * 10000.0) / 10000.0;
    }

    @Override
    public JsonElement toJson() { return new JsonPrimitive(value); }

    @Override
    public void fromJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            set(element.getAsDouble());
        }
    }
}
