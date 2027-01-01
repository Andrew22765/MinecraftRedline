package com.redline.visuals.gui;

import com.redline.visuals.config.RedlineConfig;
import com.redline.visuals.modules.CloudPreset;
import com.redline.visuals.modules.SkyCloudModule;
import com.redline.visuals.theme.ThemeBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Separate settings sheet; the existing ClickGUI layout is left intact. */
public final class CloudSettingsScreen extends Screen {
    private final Screen parent;
    private int draggingSlider = -1;
    private static final int W = 430;
    private static final int H = 490;

    public CloudSettingsScreen(Screen parent) {
        super(Component.literal("REDLINE SKY / CLOUD SETTINGS"));
        this.parent = parent;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        ThemeBridge.Palette p = ThemeBridge.palette();
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        g.fill(0, 0, width, height, 0x99000000);
        rounded(g, x, y, W, H, 16, p.panel());
        g.renderOutline(x, y, W, H, p.outline());
        g.drawString(font, "CUSTOM SKY & CLOUDS", x + 18, y + 15, p.text(), false);
        g.drawString(font, "Client-side shader controls", x + 18, y + 31, p.muted(), false);

        RedlineConfig.Data cfg = RedlineConfig.get();
        drawAction(g, x + 18, y + 54, 190, "CLOUD MODE", cfg.cloudMode, p);
        drawAction(g, x + 220, y + 54, 192, "CLOUD PRESET", CloudPreset.current().label(), p);
        drawSlider(g, x + 18, y + 101, 394, "Density", cfg.cloudDensity, 0.05f, 1.0f, p);
        drawSlider(g, x + 18, y + 146, 394, "Speed", cfg.cloudSpeed, 0.0f, 1.0f, p);
        drawSlider(g, x + 18, y + 191, 394, "Height", cfg.cloudHeight, 80.0f, 320.0f, p);
        drawSlider(g, x + 18, y + 236, 394, "Black-hole strength", cfg.blackHoleStrength, 0.0f, 1.0f, p);
        drawToggle(g, x + 18, y + 283, "Custom Sky", cfg.customSky, p);
        drawToggle(g, x + 158, y + 283, "Starfield", cfg.starfield, p);
        drawToggle(g, x + 290, y + 283, "Black Hole", cfg.blackHole, p);
        drawToggle(g, x + 18, y + 307, "Sun", cfg.customSun, p);
        drawToggle(g, x + 158, y + 307, "Moon", cfg.customMoon, p);
        drawAction(g, x + 18, y + 337, 190, "HITBOX FILL", cfg.hitboxFill ? "ON" : "OFF", p);
        drawAction(g, x + 220, y + 337, 192, "HITBOX COLOR", String.format("#%08X", cfg.hitboxColor), p);
        drawCloudColorSlider(g, x + 18, y + 374, 394, "CUSTOM CLOUD COLOR", cfg.cloudCustomColor, p);
        drawRgbSlider(g, x + 18, y + 395, 394, "RED", (cfg.cloudCustomColor >>> 16) & 255, 0xFFFF6666, p);
        drawRgbSlider(g, x + 18, y + 420, 394, "GREEN", (cfg.cloudCustomColor >>> 8) & 255, 0xFF66DD99, p);
        drawRgbSlider(g, x + 18, y + 445, 394, "BLUE", cfg.cloudCustomColor & 255, 0xFF6699FF, p);
        g.drawString(font, "Click or drag RGB bars. ESC returns to the menu.", x + 18, y + H - 17, p.muted(), false);
        super.render(g, mouseX, mouseY, delta);
    }

    private void drawAction(GuiGraphics g, int x, int y, int w, String title, String value, ThemeBridge.Palette p) {
        rounded(g, x, y, w, 34, 7, p.card());
        g.drawString(font, title, x + 9, y + 5, p.muted(), false);
        g.drawString(font, value, x + 9, y + 19, p.text(), false);
    }

    private void drawSlider(GuiGraphics g, int x, int y, int w, String label,
                            float value, float min, float max, ThemeBridge.Palette p) {
        g.drawString(font, label, x, y, p.text(), false);
        String display = label.equals("Height") ? ((int) value) + " blocks" : String.format(java.util.Locale.ROOT, "%.2f", value);
        g.drawString(font, display, x + w - font.width(display), y, p.muted(), false);
        int barY = y + 18;
        g.fill(x, barY, x + w, barY + 5, 0x553A4252);
        float t = (value - min) / (max - min);
        int filled = Math.round(w * Math.max(0, Math.min(1, t)));
        g.fill(x, barY, x + filled, barY + 5, p.accent());
        g.fill(x + filled - 3, barY - 3, x + filled + 3, barY + 8, p.text());
    }

    private void drawCloudColorSlider(GuiGraphics g, int x, int y, int w, String label,
                                      int color, ThemeBridge.Palette p) {
        g.drawString(font, label, x, y, p.text(), false);
        String hex = String.format("#%06X", color & 0xFFFFFF);
        g.drawString(font, hex, x + w - font.width(hex) - 25, y, p.muted(), false);
        rounded(g, x + w - 17, y - 2, 17, 15, 4, color | 0xFF000000);
    }

    private void drawRgbSlider(GuiGraphics g, int x, int y, int w, String label,
                               int value, int color, ThemeBridge.Palette p) {
        g.drawString(font, label, x, y, p.muted(), false);
        int barY = y + 12;
        g.fill(x + 54, barY, x + w, barY + 5, 0x553A4252);
        int fill = Math.round((w - 54) * (value / 255.0f));
        g.fill(x + 54, barY, x + 54 + fill, barY + 5, color);
        rounded(g, x + 54 + fill - 3, barY - 2, 6, 9, 3, p.text());
        String number = Integer.toString(value);
        g.drawString(font, number, x + 30, y, p.text(), false);
    }

    private void drawToggle(GuiGraphics g, int x, int y, String label, boolean enabled, ThemeBridge.Palette p) {
        g.drawString(font, label, x, y + 4, p.text(), false);
        rounded(g, x + 84, y, 28, 16, 8, enabled ? p.accent() : 0xFF596274);
        rounded(g, x + (enabled ? 98 : 86), y + 2, 12, 12, 6, 0xFFFFFFFF);
    }

    private static void rounded(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        for (int row = 0; row < h; row++) {
            int inset = 0;
            if (row < r) { int d = r - row; inset = r - (int) Math.sqrt(Math.max(0, r * r - d * d)); }
            else if (row >= h - r) { int d = row - (h - r - 1); inset = r - (int) Math.sqrt(Math.max(0, r * r - d * d)); }
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        double mx = event.x(), my = event.y();
        if (inside(mx, my, x + 18, y + 54, 190, 34)) {
            SkyCloudModule.cycleCloudMode(); return true;
        }
        if (inside(mx, my, x + 220, y + 54, 192, 34)) {
            CloudPreset.apply(CloudPreset.next()); return true;
        }
        if (hitSlider(mx, my, x + 18, y + 101, 394)) { draggingSlider = 0; setSlider(mx); return true; }
        if (hitSlider(mx, my, x + 18, y + 146, 394)) { draggingSlider = 1; setSlider(mx); return true; }
        if (hitSlider(mx, my, x + 18, y + 191, 394)) { draggingSlider = 2; setSlider(mx); return true; }
        if (hitSlider(mx, my, x + 18, y + 236, 394)) { draggingSlider = 3; setSlider(mx); return true; }
        if (hitRgbSlider(mx, my, x + 18, y + 395, 394)) { draggingSlider = 4; setSlider(mx); return true; }
        if (hitRgbSlider(mx, my, x + 18, y + 420, 394)) { draggingSlider = 5; setSlider(mx); return true; }
        if (hitRgbSlider(mx, my, x + 18, y + 445, 394)) { draggingSlider = 6; setSlider(mx); return true; }
        if (inside(mx, my, x + 18, y + 283, 112, 20)) {
            RedlineConfig.get().customSky = !RedlineConfig.get().customSky; RedlineConfig.save(); return true;
        }
        if (inside(mx, my, x + 158, y + 283, 112, 20)) {
            RedlineConfig.get().starfield = !RedlineConfig.get().starfield; RedlineConfig.save(); return true;
        }
        if (inside(mx, my, x + 290, y + 283, 122, 20)) {
            SkyCloudModule.setBlackHole(!RedlineConfig.get().blackHole); return true;
        }
        if (inside(mx, my, x + 18, y + 307, 112, 20)) {
            RedlineConfig.get().customSun = !RedlineConfig.get().customSun; RedlineConfig.save(); return true;
        }
        if (inside(mx, my, x + 158, y + 307, 112, 20)) {
            RedlineConfig.get().customMoon = !RedlineConfig.get().customMoon; RedlineConfig.save(); return true;
        }
        if (inside(mx, my, x + 18, y + 337, 190, 34)) {
            RedlineConfig.get().hitboxFill = !RedlineConfig.get().hitboxFill;
            RedlineConfig.save(); return true;
        }
        if (inside(mx, my, x + 220, y + 337, 192, 34)) {
            int[] colors = {0xFFFF5656, 0xFF42D69A, 0xFF58A6FF, 0xFFFFC857, 0xFFCB8CFF, 0xFFFFFFFF};
            int index = 0;
            for (int i = 0; i < colors.length; i++) if (colors[i] == RedlineConfig.get().hitboxColor) index = i;
            RedlineConfig.get().hitboxColor = colors[(index + 1) % colors.length];
            RedlineConfig.save(); return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (draggingSlider >= 0 && event.button() == 0) {
            setSlider(event.x()); return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) draggingSlider = -1;
        return super.mouseReleased(event);
    }

    private void setSlider(double mouseX) {
        int x = (width - W) / 2 + 18;
        int sliderX = draggingSlider >= 4 ? x + 54 : x;
        int sliderWidth = draggingSlider >= 4 ? 340 : 394;
        float t = (float) Math.max(0, Math.min(1, (mouseX - sliderX) / (double) sliderWidth));
        switch (draggingSlider) {
            case 0 -> SkyCloudModule.setDensity(0.05f + 0.95f * t);
            case 1 -> SkyCloudModule.setSpeed(t);
            case 2 -> SkyCloudModule.setHeight(80.0f + 240.0f * t);
            case 3 -> { RedlineConfig.get().blackHoleStrength = t; RedlineConfig.save(); }
            case 4 -> setCloudColorChannel(16, Math.round(255 * t));
            case 5 -> setCloudColorChannel(8, Math.round(255 * t));
            case 6 -> setCloudColorChannel(0, Math.round(255 * t));
            default -> { }
        }
    }

    private void setCloudColorChannel(int shift, int value) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        int mask = 255 << shift;
        cfg.cloudCustomColor = 0xFF000000 | (cfg.cloudCustomColor & ~mask) | ((value & 255) << shift);
        cfg.cloudPreset = CloudPreset.CUSTOM.name();
        RedlineConfig.save();
    }

    private boolean hitSlider(double mx, double my, int x, int y, int w) {
        return inside(mx, my, x, y + 11, w, 17);
    }

    private boolean hitRgbSlider(double mx, double my, int x, int y, int w) {
        return inside(mx, my, x + 54, y + 9, w - 54, 13);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }
    @Override
    public boolean isPauseScreen() { return false; }
}
