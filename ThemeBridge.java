package com.redline.visuals.theme;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

/** Adapter only: the existing theme manager remains the owner of the selected theme. */
public final class ThemeBridge {
    public record Palette(int panel, int card, int outline, int accent,
                          int text, int muted, boolean liquidGlass) {}

    private static volatile Supplier<String> themeId = () -> "macos-dark";
    private static volatile String fallbackTheme = "macos-dark";

    private static final Palette MACOS = new Palette(
            0xE8171A22, 0xD9232937, 0xFF414B60, 0xFF8A78FF,
            0xFFF4F6FC, 0xFF9BA7BA, false);
    private static final Palette GLASS = new Palette(
            0xB8202634, 0xA62C3547, 0x887D91B3, 0xFF9D8BFF,
            0xFFF7F8FC, 0xFFB8C2D4, true);
    private static final Palette LIQUID = new Palette(
            0x7F17202C, 0x6B263448, 0x99D4E5F5, 0xFFA8D8FF,
            0xFFF7FBFF, 0xFFD0DCE8, true);
    private static final Palette LIGHT = new Palette(
            0xE9F1F4F8, 0xDDE1E8F0, 0xFFB8C5D4, 0xFF547CCB,
            0xFF172235, 0xFF64748B, false);

    private ThemeBridge() {}

    public static void bind(Supplier<String> provider) {
        themeId = Objects.requireNonNull(provider, "provider");
    }

    /** Optional hook for the original theme selector; this does not create another theme manager. */
    public static void setThemeId(String id) {
        fallbackTheme = id == null || id.isBlank() ? "macos-dark" : id;
    }

    public static String activeThemeId() {
        try {
            String value = themeId.get();
            return value == null || value.isBlank() ? fallbackTheme : value;
        } catch (RuntimeException ignored) {
            return fallbackTheme;
        }
    }

    public static Palette palette() {
        String id = activeThemeId().toLowerCase(Locale.ROOT).replace('_', '-').replace(' ', '-');
        if (id.contains("liquid")) return LIQUID;
        if (id.contains("glass") || id.contains("blur")) return GLASS;
        if (id.contains("light")) return LIGHT;
        return MACOS;
    }

    public static boolean isLiquidGlass() { return palette().liquidGlass(); }
}
