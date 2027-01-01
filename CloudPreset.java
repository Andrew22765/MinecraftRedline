package com.redline.visuals.modules;

import com.redline.visuals.config.RedlineConfig;

public enum CloudPreset {
    CREAM_DAY("Кремовый день", 0xFFF3E9D1, "cream_day"),
    PEACH_SUNSET("Персиковый закат", 0xFFF3B1A2, "peach_sunset"),
    LAVENDER_TWILIGHT("Лавандовые сумерки", 0xFFA7A2D8, "lavender_twilight"),
    MINT_DAWN("Мятный рассвет", 0xFFA6D8C1, "mint_dawn"),
    NIGHT_INDIGO("Ночной индиго", 0xFF67749E, "night_indigo"),
    CUSTOM("Ручной цвет", 0xFFE9E9F2, "custom");

    private final String label;
    private final int argb;
    private final String shaderId;

    CloudPreset(String label, int argb, String shaderId) {
        this.label = label;
        this.argb = argb;
        this.shaderId = shaderId;
    }

    public String label() { return label; }
    public int argb() { return argb; }
    public String shaderId() { return shaderId; }

    public static CloudPreset current() {
        try { return valueOf(RedlineConfig.get().cloudPreset); }
        catch (RuntimeException ignored) { return CREAM_DAY; }
    }

    public static CloudPreset next() {
        CloudPreset[] values = values();
        return values[(current().ordinal() + 1) % values.length];
    }

    public static void apply(CloudPreset preset) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        cfg.cloudPreset = preset.name();
        if (preset != CUSTOM) cfg.cloudCustomColor = preset.argb;
        RedlineConfig.save();
    }
}
