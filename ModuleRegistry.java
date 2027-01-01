package com.redline.visuals;

import com.redline.visuals.config.RedlineConfig;

import java.util.List;
import java.util.stream.Collectors;

/** Existing ClickGUI reads this registry, so added modules appear in its original tabs. */
public final class ModuleRegistry {
    private static final List<FeatureModule> MODULES = List.of(
            module("Custom Hitboxes", "Цвет контура и заливка сущностей", FeatureCategory.VISUALS,
                    d -> d.hitboxes, (d, v) -> d.hitboxes = v),
            module("Player Trails", "Декоративный след за игроком", FeatureCategory.VISUALS,
                    d -> d.trails, (d, v) -> d.trails = v),
            module("FullBright", "Повышенная яркость без факелов", FeatureCategory.VISUALS,
                    d -> d.fullBright, (d, v) -> d.fullBright = v),
            module("Custom Clouds", "Off / Fast / Volumetric shader", FeatureCategory.VISUALS,
                    d -> !"OFF".equals(d.cloudMode), (d, v) -> d.cloudMode = v ? "FAST" : "OFF"),
            module("Custom Sky", "Солнце, луна, звёзды и космические эффекты", FeatureCategory.VISUALS,
                    d -> d.customSky, (d, v) -> d.customSky = v),
            module("China Hat", "Коническая декоративная шляпа", FeatureCategory.VISUALS,
                    d -> d.chinaHat, (d, v) -> { d.chinaHat = v; d.hatEnabled = v; }),
            module("Viewmodel", "Положение рук, масштаб и анимации предметов", FeatureCategory.VISUALS,
                    d -> d.viewmodelEnabled, (d, v) -> d.viewmodelEnabled = v),

            module("FPS HUD", "Счётчик кадров", FeatureCategory.HUD,
                    d -> d.fpsHud, (d, v) -> d.fpsHud = v),
            module("Coordinates HUD", "XYZ и измерение", FeatureCategory.HUD,
                    d -> d.coordsHud, (d, v) -> d.coordsHud = v),
            module("Ping HUD", "Задержка до сервера", FeatureCategory.HUD,
                    d -> d.pingHud, (d, v) -> d.pingHud = v),

            module("Cosmetics", "Клиентские декоративные аксессуары", FeatureCategory.COSMETICS,
                    d -> d.cosmeticsEnabled, (d, v) -> d.cosmeticsEnabled = v),
            module("Halo Accessory", "Светящееся кольцо над персонажем", FeatureCategory.COSMETICS,
                    d -> d.cosmeticHalo, (d, v) -> d.cosmeticHalo = v),
            module("Orbit Accessory", "Декоративные орбитальные кольца", FeatureCategory.COSMETICS,
                    d -> d.cosmeticOrbit, (d, v) -> d.cosmeticOrbit = v),

            module("Performance Optimizer", "Уменьшает тяжёлые клиентские эффекты", FeatureCategory.PERFORMANCE,
                    d -> d.performanceOptimizer, (d, v) -> d.performanceOptimizer = v),
            module("Auto Profile", "Автоматический профиль по FPS", FeatureCategory.PERFORMANCE,
                    d -> d.autoProfile, (d, v) -> d.autoProfile = v),

            module("Dynamic Island", "Мини-плеер и системные медиаклавиши", FeatureCategory.MUSIC,
                    d -> d.musicIsland, (d, v) -> d.musicIsland = v),
            module("Local Audio", "MP3 / OGG / FLAC, очередь и crossfade", FeatureCategory.MUSIC,
                    d -> d.localAudioEnabled, (d, v) -> d.localAudioEnabled = v),
            module("AI Mood Picker", "Поиск треков по описанию настроения", FeatureCategory.MUSIC,
                    d -> d.aiMoodEnabled, (d, v) -> d.aiMoodEnabled = v)
    );

    private ModuleRegistry() {}

    private static FeatureModule module(String title, String description, FeatureCategory category,
                                        java.util.function.Function<RedlineConfig.Data, Boolean> getter,
                                        FeatureModule.Toggle setter) {
        return new FeatureModule(title, description, category, getter, setter);
    }

    public static List<FeatureModule> all() { return MODULES; }
    public static List<FeatureModule> in(FeatureCategory category) {
        return MODULES.stream().filter(m -> m.category() == category).collect(Collectors.toList());
    }
}
