package com.redline.visuals.gui;

import com.redline.visuals.FeatureCategory;
import com.redline.visuals.FeatureModule;
import com.redline.visuals.ModuleRegistry;
import com.redline.visuals.config.RedlineConfig;
import com.redline.visuals.modules.CloudPreset;
import com.redline.visuals.modules.SkyCloudModule;
import com.redline.visuals.modules.ViewmodelModule;
import com.redline.visuals.music.MusicEngine;
import com.redline.visuals.performance.AutoProfile;
import com.redline.visuals.theme.ThemeBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Existing REDLINE ClickGUI with an additional Visuals section navigator. */
public final class ClickGui extends Screen {
    private static final int PANEL_W = 620;
    private static final int PANEL_H = 374;
    private static final long ANIMATION_MS = 210L;

    private enum VisualSection {
        MODULES("Modules"), VIEWMODEL("Viewmodel"), CLOUDS("Clouds"), SKY("Sky"),
        THEME("Theme"), PERFORMANCE("Performance"), PROFILES("Profiles");
        private final String title;
        VisualSection(String title) { this.title = title; }
    }

    private FeatureCategory category = FeatureCategory.VISUALS;
    private VisualSection visualSection = VisualSection.MODULES;
    private long openedAt;
    private long closingAt = -1L;
    private boolean closeRequested;
    private EditBox vibeInput;
    private EditBox profileInput;

    public ClickGui() {
        super(Component.literal("REDLINE VISUALS 2.3"));
    }

    @Override
    protected void init() {
        openedAt = System.currentTimeMillis();
        closingAt = -1L;
        closeRequested = false;
        int x = (width - PANEL_W) / 2;
        int y = (height - PANEL_H) / 2;
        vibeInput = new EditBox(font, x + 157, y + 238, 425, 25,
                Component.literal("Describe your music vibe"));
        vibeInput.setMaxLength(180);
        vibeInput.setValue(RedlineConfig.get().lastQuery);
        vibeInput.setVisible(category == FeatureCategory.MUSIC);
        addRenderableWidget(vibeInput);

        profileInput = new EditBox(font, x + 170, y + 230, 240, 20,
                Component.literal("Profile name"));
        profileInput.setMaxLength(32);
        profileInput.setValue("default");
        profileInput.setVisible(false);
        addRenderableWidget(profileInput);
    }

    public void requestClose() {
        if (!closeRequested) {
            closeRequested = true;
            closingAt = System.currentTimeMillis();
        }
    }

    private float progress() {
        long start = closeRequested ? closingAt : openedAt;
        float t = Math.min(1.0f, Math.max(0.0f,
                (System.currentTimeMillis() - start) / (float) ANIMATION_MS));
        t = t * t * (3.0f - 2.0f * t);
        return closeRequested ? 1.0f - t : t;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        float a = progress();
        if (closeRequested && a <= 0.001f) {
            Minecraft.getInstance().setScreen(null);
            return;
        }
        ThemeBridge.Palette theme = ThemeBridge.palette();
        int px = (width - PANEL_W) / 2;
        int py = (height - PANEL_H) / 2 + Math.round((1.0f - a) * 12.0f);
        g.fill(0, 0, width, height, alpha(0xB8000000, a));
        rounded(g, px, py, PANEL_W, PANEL_H, 18, alpha(theme.panel(), a));
        g.renderOutline(px, py, PANEL_W, PANEL_H, alpha(theme.outline(), a));
        rounded(g, px + 1, py + 1, PANEL_W - 2, 48, 16, alpha(theme.card(), a));
        if (theme.liquidGlass()) g.fill(px + 18, py + 2, px + PANEL_W - 18, py + 3, alpha(0x66FFFFFF, a));

        g.drawString(font, "REDLINE VISUALS", px + 20, py + 12, alpha(theme.text(), a), false);
        g.drawString(font, "2.3.1  /  FABRIC 1.21.11", px + 20, py + 28, alpha(theme.muted(), a), false);
        g.fill(px + PANEL_W - 47, py + 16, px + PANEL_W - 37, py + 26, alpha(0xFFFF605C, a));
        g.fill(px + PANEL_W - 29, py + 16, px + PANEL_W - 19, py + 26, alpha(0xFFFFBD44, a));

        rounded(g, px + 12, py + 60, 128, PANEL_H - 72, 12, alpha(theme.panel(), a));
        int tabY = py + 76;
        for (FeatureCategory tab : FeatureCategory.values()) {
            boolean selected = tab == category;
            if (selected) rounded(g, px + 20, tabY - 5, 112, 31, 8, alpha(theme.accent(), a));
            g.drawString(font, tab.title(), px + 31, tabY + 5,
                    alpha(selected ? theme.text() : theme.muted(), a), false);
            tabY += 48;
        }

        int contentX = px + 157;
        int contentY = py + 68;
        g.drawString(font, category.title().toUpperCase(), contentX, contentY,
                alpha(0xFF9CA8BC, a), false);
        drawCategory(g, contentX, contentY + 23, a, theme, mouseX, mouseY);
        g.drawString(font, "ESC  CLOSE     •     Ё / ~  TOGGLE", px + 355, py + PANEL_H - 19,
                alpha(theme.muted(), a), false);
        super.render(g, mouseX, mouseY, delta);
    }

    private void drawCategory(GuiGraphics g, int x, int y, float a,
                              ThemeBridge.Palette theme, int mouseX, int mouseY) {
        if (category == FeatureCategory.VISUALS) {
            drawVisualSections(g, x, y, a, theme);
            return;
        }

        RedlineConfig.Data cfg = RedlineConfig.get();
        List<FeatureModule> modules = ModuleRegistry.in(category);
        int row = y;
        for (FeatureModule module : modules) {
            rounded(g, x, row, 425, 34, 8, alpha(theme.card(), a));
            g.drawString(font, module.title(), x + 13, row + 6, alpha(theme.text(), a), false);
            g.drawString(font, module.description(), x + 13, row + 21, alpha(theme.muted(), a), false);
            drawToggle(g, x + 384, row + 9, module.enabled(), a, theme);
            row += 39;
        }

        if (category == FeatureCategory.HUD) {
            drawAction(g, x, row + 2, 425, 34, "HUD EDIT MODE", cfg.hudEditMode ? "ON" : "OFF", a, theme);
        } else if (category == FeatureCategory.PERFORMANCE) {
            drawPerformanceQuickProfiles(g, x, row + 2, a, theme);
        } else if (category == FeatureCategory.MUSIC) {
            g.drawString(font, "AI ENDPOINT + API KEY: config/redline-visuals.json", x + 2, row + 4,
                    alpha(0xFF8F9BAF, a), false);
            g.drawString(font, "Local catalogue: config/" + cfg.musicDirectory + "/", x + 2, row + 21,
                    alpha(0xFF8F9BAF, a), false);
            g.drawString(font, "Status: " + MusicEngine.status(), x + 2, row + 40,
                    alpha(0xFF9BA7BA, a), false);
            if (vibeInput != null) {
                vibeInput.setX(x);
                vibeInput.setY(row + 64);
                vibeInput.setVisible(true);
            }
            drawAction(g, x, row + 96, 130, 30, "AI MOOD", "ANALYSE VIBE", a, theme);
            drawAction(g, x + 143, row + 96, 62, 30, "TRACK", "PREV", a, theme);
            drawAction(g, x + 211, row + 96, 62, 30, "TRACK", "NEXT", a, theme);
            drawAction(g, x + 286, row + 96, 139, 30, "PLAYER", "PLAY / PAUSE", a, theme);
        } else if (vibeInput != null) {
            vibeInput.setVisible(false);
        }
    }

    private void drawVisualSections(GuiGraphics g, int x, int y, float a, ThemeBridge.Palette p) {
        VisualSection[] sections = VisualSection.values();
        int gap = 4;
        int w = (425 - gap * 3) / 4;
        for (int i = 0; i < sections.length; i++) {
            int col = i % 4;
            int row = i / 4;
            int bx = x + col * (w + gap);
            int by = y + row * 25;
            boolean selected = visualSection == sections[i];
            button(g, bx, by, w, 21, sections[i].title, selected, a, p);
        }

        int bodyY = y + 56;
        if (visualSection == VisualSection.MODULES) {
            drawVisualModuleGrid(g, x, bodyY, a, p);
        } else if (visualSection == VisualSection.VIEWMODEL) {
            drawViewmodelSection(g, x, bodyY, a, p);
        } else if (visualSection == VisualSection.CLOUDS) {
            drawCloudSection(g, x, bodyY, a, p);
        } else if (visualSection == VisualSection.SKY) {
            drawSkySection(g, x, bodyY, a, p);
        } else if (visualSection == VisualSection.THEME) {
            drawThemeSection(g, x, bodyY, a, p);
        } else if (visualSection == VisualSection.PERFORMANCE) {
            drawPerformanceSection(g, x, bodyY, a, p);
        } else if (visualSection == VisualSection.PROFILES) {
            drawProfilesSection(g, x, bodyY, a, p);
        }
        if (profileInput != null) profileInput.setVisible(category == FeatureCategory.VISUALS
                && visualSection == VisualSection.PROFILES);
        if (vibeInput != null) vibeInput.setVisible(category == FeatureCategory.MUSIC);
    }

    private void drawVisualModuleGrid(GuiGraphics g, int x, int y, float a, ThemeBridge.Palette p) {
        List<FeatureModule> modules = ModuleRegistry.in(FeatureCategory.VISUALS);
        int cardW = 207;
        for (int i = 0; i < modules.size(); i++) {
            FeatureModule module = modules.get(i);
            int col = i % 2;
            int row = i / 2;
            int bx = x + col * (cardW + 10);
            int by = y + row * 40;
            rounded(g, bx, by, cardW, 35, 8, alpha(p.card(), a));
            g.drawString(font, module.title(), bx + 9, by + 6, alpha(p.text(), a), false);
            g.drawString(font, trim(module.description(), 29), bx + 9, by + 21, alpha(p.muted(), a), false);
            drawToggle(g, bx + 169, by + 10, module.enabled(), a, p);
        }
        int y2 = y + ((modules.size() + 1) / 2) * 40 + 2;
        drawAction(g, x, y2, 207, 32, "HITBOX FILL", RedlineConfig.get().hitboxFill ? "ENABLED" : "DISABLED", a, p);
        drawAction(g, x + 218, y2, 207, 32, "HITBOX COLOR", String.format("#%08X", RedlineConfig.get().hitboxColor), a, p);
    }

    private void drawViewmodelSection(GuiGraphics g, int x, int y, float a, ThemeBridge.Palette p) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        rounded(g, x, y, 425, 68, 10, alpha(p.card(), a));
        g.drawString(font, "VIEWMODEL", x + 14, y + 10, alpha(p.text(), a), false);
        g.drawString(font, "Independent first-person hand transforms and swing styles", x + 14, y + 25,
                alpha(p.muted(), a), false);
        g.drawString(font, "Leading hand: " + cfg.leadingHand + "    Main: " + String.format("%.2fx", cfg.mainHandScale)
                        + "    Off: " + String.format("%.2fx", cfg.offHandScale),
                x + 14, y + 43, alpha(p.text(), a), false);
        button(g, x + 287, y + 9, 124, 24, cfg.viewmodelEnabled ? "ENABLED" : "DISABLED", cfg.viewmodelEnabled, a, p);
        button(g, x + 287, y + 38, 124, 22, "OPEN EDITOR", true, a, p);

        rounded(g, x, y + 78, 425, 84, 10, alpha(p.panel(), a));
        g.drawString(font, "QUICK VIEWMODEL", x + 13, y + 88, alpha(p.muted(), a), false);
        g.drawString(font, "Select MAIN / OFF, tune X Y Z and RX RY RZ, choose per-item swing styles,",
                x + 13, y + 108, alpha(p.text(), a), false);
        g.drawString(font, "then adjust speed, amplitude and independent 0.3x–2.0x scales.",
                x + 13, y + 124, alpha(p.text(), a), false);
        g.drawString(font, "The same editor is available in HUD Edit mode; wheel scaling stays enabled there.",
                x + 13, y + 142, alpha(p.muted(), a), false);
    }

    private void drawCloudSection(GuiGraphics g, int x, int y, float a, ThemeBridge.Palette p) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        rounded(g, x, y, 425, 78, 10, alpha(p.card(), a));
        g.drawString(font, "CUSTOM CLOUDS", x + 13, y + 10, alpha(p.text(), a), false);
        g.drawString(font, "MODE", x + 13, y + 31, alpha(p.muted(), a), false);
        button(g, x + 90, y + 25, 90, 22, cfg.cloudMode, true, a, p);
        g.drawString(font, "PRESET", x + 194, y + 31, alpha(p.muted(), a), false);
        button(g, x + 256, y + 25, 155, 22, CloudPreset.current().label(), false, a, p);
        g.drawString(font, "Density " + String.format("%.2f", cfg.cloudDensity)
                + "   Speed " + String.format("%.2f", cfg.cloudSpeed)
                + "   Height " + (int) cfg.cloudHeight, x + 13, y + 56, alpha(p.muted(), a), false);
        drawAction(g, x, y + 88, 425, 34, "ADVANCED CLOUD CONTROLS", "OPEN SETTINGS", a, p);
    }

    private void drawSkySection(GuiGraphics g, int x, int y, float a, ThemeBridge.Palette p) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        rounded(g, x, y, 425, 118, 10, alpha(p.card(), a));
        g.drawString(font, "CUSTOM SKY", x + 13, y + 10, alpha(p.text(), a), false);
        button(g, x + 13, y + 31, 92, 22, "SUN  " + onOff(cfg.customSun), cfg.customSun, a, p);
        button(g, x + 115, y + 31, 92, 22, "MOON  " + onOff(cfg.customMoon), cfg.customMoon, a, p);
        button(g, x + 217, y + 31, 92, 22, "STARS  " + onOff(cfg.starfield), cfg.starfield, a, p);
        button(g, x + 319, y + 31, 92, 22, "BLACK HOLE  " + onOff(cfg.blackHole), cfg.blackHole, a, p);
        g.drawString(font, "Black-hole strength " + String.format("%.2f", cfg.blackHoleStrength)
                + "    Moon phase " + String.format("%.2f", cfg.moonPhase), x + 13, y + 68,
                alpha(p.muted(), a), false);
        drawAction(g, x, y + 128, 425, 34, "ADVANCED SKY CONTROLS", "OPEN SETTINGS", a, p);
    }

    private void drawThemeSection(GuiGraphics g, int x, int y, float a, ThemeBridge.Palette p) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        rounded(g, x, y, 425, 110, 10, alpha(p.card(), a));
        g.drawString(font, "APPEARANCE & THEME", x + 13, y + 10, alpha(p.text(), a), false);
        String[] ids = {"macos-dark", "light", "glass", "liquid-glass"};
        String[] labels = {"macOS Dark", "Light", "Glass", "Liquid Glass"};
        for (int i = 0; i < ids.length; i++) {
            int bx = x + 13 + i * 102;
            button(g, bx, y + 39, 94, 30, labels[i], ids[i].equalsIgnoreCase(cfg.themeId), a, p);
        }
        g.drawString(font, "Theme changes apply to the ClickGUI, HUD cards, Viewmodel editor and Dynamic Island.",
                x + 13, y + 84, alpha(p.muted(), a), false);
    }

    private void drawPerformanceSection(GuiGraphics g, int x, int y, float a, ThemeBridge.Palette p) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        rounded(g, x, y, 425, 104, 10, alpha(p.card(), a));
        g.drawString(font, "PERFORMANCE PROFILE", x + 13, y + 10, alpha(p.text(), a), false);
        button(g, x + 13, y + 35, 122, 28, "AUTO", cfg.autoProfile, a, p);
        button(g, x + 151, y + 35, 122, 28, "HIGH QUALITY", !cfg.autoProfile && cfg.volumetricSteps >= 48, a, p);
        button(g, x + 289, y + 35, 122, 28, "LOW LATENCY", !cfg.autoProfile && cfg.volumetricSteps < 48, a, p);
        g.drawString(font, "Shader steps " + cfg.volumetricSteps + "   Cloud buffer 1/" + cfg.cloudBufferScale
                + "   Smart entity range " + String.format("%.2f", cfg.smartEntityDistance),
                x + 13, y + 79, alpha(p.muted(), a), false);
    }

    private void drawProfilesSection(GuiGraphics g, int x, int y, float a, ThemeBridge.Palette p) {
        rounded(g, x, y, 425, 100, 10, alpha(p.card(), a));
        g.drawString(font, "CONFIGURATION PROFILES", x + 13, y + 10, alpha(p.text(), a), false);
        g.drawString(font, "Save or load named JSON snapshots under config/profiles/.", x + 13, y + 28,
                alpha(p.muted(), a), false);
        if (profileInput != null) {
            profileInput.setX(x + 13);
            profileInput.setY(y + 49);
            profileInput.setWidth(230);
            profileInput.setVisible(true);
        }
        button(g, x + 257, y + 47, 74, 24, "SAVE", true, a, p);
        button(g, x + 339, y + 47, 73, 24, "LOAD", false, a, p);
        g.drawString(font, "Use letters, numbers, underscore or hyphen (max 32).", x + 13, y + 81,
                alpha(p.muted(), a), false);
    }

    private void drawPerformanceQuickProfiles(GuiGraphics g, int x, int y, float a, ThemeBridge.Palette p) {
        drawAction(g, x, y, 425, 34, "QUICK PROFILE", "AUTO / HIGH / LOW", a, p);
    }

    private void drawAction(GuiGraphics g, int x, int y, int w, int h,
                            String title, String value, float a, ThemeBridge.Palette p) {
        rounded(g, x, y, w, h, 8, alpha(p.card(), a));
        g.drawString(font, title, x + 10, y + 5, alpha(p.muted(), a), false);
        g.drawString(font, value, x + 10, y + h - 13, alpha(p.text(), a), false);
    }

    private void drawToggle(GuiGraphics g, int x, int y, boolean enabled, float a, ThemeBridge.Palette theme) {
        rounded(g, x, y, 29, 16, 8, alpha(enabled ? theme.accent() : 0xFF535D70, a));
        rounded(g, x + (enabled ? 14 : 2), y + 2, 12, 12, 6, alpha(0xFFFFFFFF, a));
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label,
                        boolean selected, float a, ThemeBridge.Palette p) {
        rounded(g, x, y, w, h, 7, alpha(selected ? p.accent() : p.card(), a));
        String text = trim(label, Math.max(8, w / 6));
        g.drawString(font, text, x + (w - font.width(text)) / 2,
                y + (h - 8) / 2, alpha(selected ? p.text() : p.muted(), a), false);
        if (p.liquidGlass()) g.fill(x + 7, y + 1, x + w - 7, y + 2, alpha(0x77FFFFFF, a));
    }

    private static String trim(String value, int maxChars) {
        if (value == null || value.length() <= maxChars) return value == null ? "" : value;
        return value.substring(0, Math.max(1, maxChars - 1)) + "…";
    }

    private static String onOff(boolean value) { return value ? "ON" : "OFF"; }

    private static void rounded(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        for (int line = 0; line < h; line++) {
            int inset = 0;
            if (line < r) {
                int d = r - line;
                inset = r - (int) Math.sqrt(Math.max(0, r * r - d * d));
            } else if (line >= h - r) {
                int d = line - (h - r - 1);
                inset = r - (int) Math.sqrt(Math.max(0, r * r - d * d));
            }
            g.fill(x + inset, y + line, x + w - inset, y + line + 1, color);
        }
    }

    private static int alpha(int color, float multiplier) {
        int a = Math.max(0, Math.min(255, Math.round(((color >>> 24) & 255) * multiplier)));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        if (button != 0 || closeRequested) return super.mouseClicked(event, doubleClick);
        int px = (width - PANEL_W) / 2;
        int py = (height - PANEL_H) / 2;
        int tabY = py + 71;
        for (FeatureCategory tab : FeatureCategory.values()) {
            if (inside(mx, my, px + 18, tabY, 118, 34)) {
                category = tab;
                if (vibeInput != null) vibeInput.setVisible(category == FeatureCategory.MUSIC);
                if (profileInput != null) profileInput.setVisible(false);
                return true;
            }
            tabY += 48;
        }

        int x = px + 157;
        int y = py + 91;
        if (category == FeatureCategory.VISUALS) {
            if (handleVisualSectionClick(mx, my, x, y)) return true;
        } else {
            int rowY = y;
            for (FeatureModule module : ModuleRegistry.in(category)) {
                if (inside(mx, my, x, rowY, 425, 34)) {
                    module.toggle();
                    return true;
                }
                rowY += 39;
            }
            if (category == FeatureCategory.HUD && inside(mx, my, x, rowY + 2, 425, 34)) {
                RedlineConfig.get().hudEditMode = !RedlineConfig.get().hudEditMode;
                RedlineConfig.save();
                return true;
            }
            if (category == FeatureCategory.PERFORMANCE && inside(mx, my, x, rowY + 2, 425, 34)) {
                visualSection = VisualSection.PERFORMANCE;
                category = FeatureCategory.VISUALS;
                return true;
            }
            if (category == FeatureCategory.MUSIC) {
                int musicRow = rowY + 96;
                if (inside(mx, my, x, musicRow, 130, 30)) {
                    MusicEngine.requestMood(vibeInput == null ? "" : vibeInput.getValue());
                    return true;
                }
                if (inside(mx, my, x + 143, musicRow, 62, 30)) {
                    MusicEngine.mediaPrevious();
                    return true;
                }
                if (inside(mx, my, x + 211, musicRow, 62, 30)) {
                    MusicEngine.mediaNext();
                    return true;
                }
                if (inside(mx, my, x + 286, musicRow, 139, 30)) {
                    MusicEngine.mediaPlayPause();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean handleVisualSectionClick(double mx, double my, int x, int y) {
        VisualSection[] sections = VisualSection.values();
        int gap = 4;
        int w = (425 - gap * 3) / 4;
        for (int i = 0; i < sections.length; i++) {
            int bx = x + (i % 4) * (w + gap);
            int by = y + (i / 4) * 25;
            if (inside(mx, my, bx, by, w, 21)) {
                visualSection = sections[i];
                if (profileInput != null) profileInput.setVisible(visualSection == VisualSection.PROFILES);
                return true;
            }
        }

        int bodyY = y + 56;
        RedlineConfig.Data cfg = RedlineConfig.get();
        switch (visualSection) {
            case MODULES -> {
                List<FeatureModule> modules = ModuleRegistry.in(FeatureCategory.VISUALS);
                int cardW = 207;
                for (int i = 0; i < modules.size(); i++) {
                    int bx = x + (i % 2) * (cardW + 10);
                    int by = bodyY + (i / 2) * 40;
                    if (inside(mx, my, bx, by, cardW, 35)) {
                        modules.get(i).toggle();
                        return true;
                    }
                }
                int actionY = bodyY + ((modules.size() + 1) / 2) * 40 + 2;
                if (inside(mx, my, x, actionY, 207, 32)) {
                    cfg.hitboxFill = !cfg.hitboxFill;
                    RedlineConfig.save();
                    return true;
                }
                if (inside(mx, my, x + 218, actionY, 207, 32)) {
                    int[] colors = {0xFFFF5656, 0xFF42D69A, 0xFF58A6FF, 0xFFFFC857, 0xFFCB8CFF, 0xFFFFFFFF};
                    int index = 0;
                    for (int i = 0; i < colors.length; i++) if (colors[i] == cfg.hitboxColor) index = i;
                    cfg.hitboxColor = colors[(index + 1) % colors.length];
                    RedlineConfig.save();
                    return true;
                }
            }
            case VIEWMODEL -> {
                if (inside(mx, my, x + 287, bodyY + 9, 124, 24)) {
                    cfg.viewmodelEnabled = !cfg.viewmodelEnabled;
                    RedlineConfig.save();
                    ViewmodelModule.tick(Minecraft.getInstance());
                    return true;
                }
                if (inside(mx, my, x + 287, bodyY + 38, 124, 22)) {
                    Minecraft.getInstance().setScreen(new ViewmodelSettingsScreen(this));
                    return true;
                }
            }
            case CLOUDS -> {
                if (inside(mx, my, x + 90, bodyY + 25, 90, 22)) {
                    SkyCloudModule.cycleCloudMode();
                    return true;
                }
                if (inside(mx, my, x + 256, bodyY + 25, 155, 22)) {
                    CloudPreset.apply(CloudPreset.next());
                    return true;
                }
                if (inside(mx, my, x, bodyY + 88, 425, 34)) {
                    Minecraft.getInstance().setScreen(new CloudSettingsScreen(this));
                    return true;
                }
            }
            case SKY -> {
                if (inside(mx, my, x + 13, bodyY + 31, 92, 22)) cfg.customSun = !cfg.customSun;
                else if (inside(mx, my, x + 115, bodyY + 31, 92, 22)) cfg.customMoon = !cfg.customMoon;
                else if (inside(mx, my, x + 217, bodyY + 31, 92, 22)) cfg.starfield = !cfg.starfield;
                else if (inside(mx, my, x + 319, bodyY + 31, 92, 22)) {
                    SkyCloudModule.setBlackHole(!cfg.blackHole);
                    return true;
                } else if (inside(mx, my, x, bodyY + 128, 425, 34)) {
                    Minecraft.getInstance().setScreen(new CloudSettingsScreen(this));
                    return true;
                } else return false;
                cfg.customSky = true;
                RedlineConfig.save();
                return true;
            }
            case THEME -> {
                String[] ids = {"macos-dark", "light", "glass", "liquid-glass"};
                for (int i = 0; i < ids.length; i++) {
                    int bx = x + 13 + i * 102;
                    if (inside(mx, my, bx, bodyY + 39, 94, 30)) {
                        cfg.themeId = ids[i];
                        ThemeBridge.setThemeId(ids[i]);
                        RedlineConfig.save();
                        return true;
                    }
                }
            }
            case PERFORMANCE -> {
                if (inside(mx, my, x + 13, bodyY + 35, 122, 28)) applyPerformanceProfile("AUTO");
                else if (inside(mx, my, x + 151, bodyY + 35, 122, 28)) applyPerformanceProfile("HIGH");
                else if (inside(mx, my, x + 289, bodyY + 35, 122, 28)) applyPerformanceProfile("LOW");
                else return false;
                return true;
            }
            case PROFILES -> {
                if (profileInput == null) return false;
                String name = profileInput.getValue().trim();
                if (inside(mx, my, x + 257, bodyY + 47, 74, 24)) {
                    boolean saved = RedlineConfig.saveProfile(name);
                    setProfileFeedback(saved ? "Profile saved: " + name : "Invalid profile name");
                    return true;
                }
                if (inside(mx, my, x + 339, bodyY + 47, 73, 24)) {
                    boolean loaded = RedlineConfig.loadProfile(name);
                    setProfileFeedback(loaded ? "Profile loaded: " + name : "Profile not found");
                    return true;
                }
            }
        }
        return false;
    }

    private void setProfileFeedback(String message) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) client.player.displayClientMessage(Component.literal(message), true);
    }

    private static void applyPerformanceProfile(String profile) {
        Minecraft client = Minecraft.getInstance();
        AutoProfile.restore(client);
        RedlineConfig.Data cfg = RedlineConfig.get();
        cfg.performanceOptimizer = true;
        switch (profile) {
            case "AUTO" -> cfg.autoProfile = true;
            case "HIGH" -> {
                cfg.autoProfile = false;
                client.options.particles().set(ParticleStatus.ALL);
                client.options.entityDistanceScaling().set(1.0);
                cfg.cloudMode = "VOLUMETRIC";
                cfg.customSky = true;
                cfg.volumetricSteps = 64;
                cfg.cloudBufferScale = 1;
            }
            case "LOW" -> {
                cfg.autoProfile = false;
                client.options.particles().set(ParticleStatus.MINIMAL);
                client.options.entityDistanceScaling().set(0.50);
                cfg.cloudMode = "FAST";
                cfg.customSky = false;
                cfg.volumetricSteps = 16;
                cfg.cloudBufferScale = 3;
            }
            default -> { return; }
        }
        RedlineConfig.save();
    }

    private static boolean inside(double mx, double my, double x, double y, double w, double h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            requestClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
