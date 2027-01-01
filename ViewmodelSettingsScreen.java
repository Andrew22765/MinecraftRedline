package com.redline.visuals.gui;

import com.redline.visuals.config.RedlineConfig;
import com.redline.visuals.modules.ViewmodelModule;
import com.redline.visuals.theme.ThemeBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Dedicated ClickGUI section for all first-person viewmodel controls. */
public final class ViewmodelSettingsScreen extends Screen {
    private static final int W = 560;
    private static final int H = 438;
    private final Screen parent;
    private int draggingSlider = -1;
    private long lastSave;

    public ViewmodelSettingsScreen(Screen parent) {
        super(Component.literal("REDLINE VIEWMODEL"));
        this.parent = parent;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        ThemeBridge.Palette p = ThemeBridge.palette();
        RedlineConfig.Data cfg = RedlineConfig.get();
        int x = (width - W) / 2;
        int y = (height - H) / 2;

        g.fill(0, 0, width, height, 0x99000000);
        rounded(g, x + 2, y + 3, W, H, 16, 0x44000000);
        rounded(g, x, y, W, H, 16, p.panel());
        g.renderOutline(x, y, W, H, p.outline());
        if (p.liquidGlass()) g.fill(x + 18, y + 1, x + W - 18, y + 2, 0x77FFFFFF);

        g.drawString(font, "VIEWMODEL", x + 18, y + 12, p.text(), false);
        g.drawString(font, "Independent main/off-hand transforms and per-item swing animation", x + 18, y + 28, p.muted(), false);
        button(g, x + 18, y + 43, 112, 22, cfg.viewmodelEnabled ? "MODULE ON" : "MODULE OFF", cfg.viewmodelEnabled, p);
        button(g, x + 140, y + 43, 130, 22,
                "LEADING: " + cfg.leadingHand, "LEFT".equalsIgnoreCase(cfg.leadingHand), p);
        button(g, x + W - 112, y + 43, 94, 22, "RESET ALL", false, p);

        drawHandCard(g, x + 14, y + 76, 260, "MAIN HAND", false, cfg, p);
        drawHandCard(g, x + 286, y + 76, 260, "OFF HAND", true, cfg, p);

        g.drawString(font, "SWING STYLE PER ITEM", x + 18, y + 274, p.muted(), false);
        String[] keys = {"SWORD", "AXE", "PICKAXE", "BOW", "EMPTY"};
        String[] names = {"Sword", "Axe", "Pickaxe", "Bow", "Empty hand"};
        for (int i = 0; i < keys.length; i++) {
            int bx = x + 14 + i * 107;
            String style = ViewmodelModule.styleFor(cfg, keys[i]);
            rounded(g, bx, y + 291, 101, 38, 7, p.card());
            g.drawString(font, names[i], bx + 7, y + 297, p.muted(), false);
            String styleLabel = style.replace('_', ' ');
            g.drawString(font, styleLabel, bx + 7, y + 313, p.text(), false);
        }

        drawSlider(g, x + 18, y + 341, W - 36, "SWING SPEED", cfg.handSwingSpeed, 0.1f, 3.0f, p);
        drawSlider(g, x + 18, y + 383, W - 36, "SWING AMPLITUDE", cfg.handSwingPower, 0.0f, 3.0f, p);
        g.drawString(font, "Wheel scaling remains available over the Viewmodel scale control in HUD Edit mode.",
                x + 18, y + H - 14, p.muted(), false);
        super.render(g, mouseX, mouseY, delta);
    }

    private void drawHandCard(GuiGraphics g, int x, int y, int w, String title,
                              boolean off, RedlineConfig.Data c, ThemeBridge.Palette p) {
        rounded(g, x, y, w, 190, 10, p.card());
        g.drawString(font, title, x + 11, y + 9, p.text(), false);
        float px = off ? c.offHandX : c.mainHandX;
        float py = off ? c.offHandY : c.mainHandY;
        float pz = off ? c.offHandZ : c.mainHandZ;
        float rx = off ? c.offHandRotX : c.mainHandRotX;
        float ry = off ? c.offHandRotY : c.mainHandRotY;
        float rz = off ? c.offHandRotZ : c.mainHandRotZ;
        float scale = off ? c.offHandScale : c.mainHandScale;
        drawAdjust(g, x, y + 31, "X", px, false, p);
        drawAdjust(g, x, y + 51, "Y", py, false, p);
        drawAdjust(g, x, y + 71, "Z", pz, false, p);
        drawAdjust(g, x, y + 96, "ROT X", rx, true, p);
        drawAdjust(g, x, y + 116, "ROT Y", ry, true, p);
        drawAdjust(g, x, y + 136, "ROT Z", rz, true, p);
        String label = "SCALE  " + String.format(java.util.Locale.ROOT, "%.2fx", scale);
        g.drawString(font, label, x + 11, y + 160, p.muted(), false);
        int bx = x + 11, by = y + 176, bw = w - 22;
        g.fill(bx, by, bx + bw, by + 4, 0x66505C70);
        float t = (scale - 0.3f) / 1.7f;
        int knob = bx + Math.round(bw * t);
        g.fill(bx, by, knob, by + 4, p.accent());
        rounded(g, knob - 3, by - 2, 6, 8, 3, p.text());
    }

    private void drawAdjust(GuiGraphics g, int x, int y, String label, float value,
                            boolean degrees, ThemeBridge.Palette p) {
        g.drawString(font, label, x + 11, y + 4, p.muted(), false);
        String val = degrees ? Math.round(value) + "°" : String.format(java.util.Locale.ROOT, "%+.3f", value);
        g.drawString(font, val, x + 105, y + 4, p.text(), false);
        button(g, x + 174, y, 28, 17, "−", false, p);
        button(g, x + 209, y, 28, 17, "+", false, p);
    }

    private void drawSlider(GuiGraphics g, int x, int y, int w, String label,
                            float value, float min, float max, ThemeBridge.Palette p) {
        g.drawString(font, label, x, y, p.muted(), false);
        String valueText = String.format(java.util.Locale.ROOT, "%.2f", value);
        g.drawString(font, valueText, x + w - font.width(valueText), y, p.text(), false);
        int barY = y + 14;
        g.fill(x, barY, x + w, barY + 4, 0x66505C70);
        float t = (value - min) / (max - min);
        int knob = x + Math.round(w * Math.max(0.0f, Math.min(1.0f, t)));
        g.fill(x, barY, knob, barY + 4, p.accent());
        rounded(g, knob - 3, barY - 2, 6, 8, 3, p.text());
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, String text,
                        boolean selected, ThemeBridge.Palette p) {
        rounded(g, x, y, w, h, 6, selected ? p.accent() : p.card());
        g.drawString(font, text, x + (w - font.width(text)) / 2,
                y + (h - 8) / 2, selected ? p.text() : p.muted(), false);
        if (p.liquidGlass()) g.fill(x + 6, y + 1, x + w - 6, y + 2, 0x77FFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        double mx = event.x(), my = event.y();
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        RedlineConfig.Data c = RedlineConfig.get();

        if (inside(mx, my, x + 18, y + 43, 112, 22)) {
            c.viewmodelEnabled = !c.viewmodelEnabled;
            RedlineConfig.save();
            ViewmodelModule.tick(Minecraft.getInstance());
            return true;
        }
        if (inside(mx, my, x + 140, y + 43, 130, 22)) {
            c.leadingHand = "LEFT".equalsIgnoreCase(c.leadingHand) ? "RIGHT" : "LEFT";
            RedlineConfig.save();
            ViewmodelModule.tick(Minecraft.getInstance());
            return true;
        }
        if (inside(mx, my, x + W - 112, y + 43, 94, 22)) {
            ViewmodelModule.reset();
            return true;
        }

        if (handleHandClick(mx, my, x + 14, y + 76, false)) return true;
        if (handleHandClick(mx, my, x + 286, y + 76, true)) return true;

        String[] keys = {"SWORD", "AXE", "PICKAXE", "BOW", "EMPTY"};
        if (inside(mx, my, x + 14, y + 291, 535, 38)) {
            int index = Math.max(0, Math.min(4, (int) ((mx - (x + 14)) / 107)));
            String current = ViewmodelModule.styleFor(c, keys[index]);
            String[] styles = {"VANILLA", "SMOOTH", "SLIDE", "SPIN", "OLD_1_7", "PUNCH"};
            int next = 0;
            for (int i = 0; i < styles.length; i++) if (styles[i].equals(current)) next = i;
            ViewmodelModule.setStyle(keys[index], styles[(next + 1) % styles.length]);
            return true;
        }
        if (inside(mx, my, x + 18, y + 341, W - 36, 20)) {
            draggingSlider = 2;
            updateSlider(mx);
            return true;
        }
        if (inside(mx, my, x + 18, y + 383, W - 36, 20)) {
            draggingSlider = 3;
            updateSlider(mx);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean handleHandClick(double mx, double my, int x, int y, boolean off) {
        int[] rowY = {y + 31, y + 51, y + 71, y + 96, y + 116, y + 136};
        char[] axes = {'x', 'y', 'z', 'x', 'y', 'z'};
        for (int i = 0; i < rowY.length; i++) {
            if (inside(mx, my, x + 174, rowY[i], 28, 17)) {
                adjustHand(off, i >= 3, axes[i], i >= 3 ? -2.0f : -0.025f);
                return true;
            }
            if (inside(mx, my, x + 209, rowY[i], 28, 17)) {
                adjustHand(off, i >= 3, axes[i], i >= 3 ? 2.0f : 0.025f);
                return true;
            }
        }
        if (inside(mx, my, x + 11, y + 172, 238, 12)) {
            draggingSlider = off ? 1 : 0;
            updateSlider(mx);
            return true;
        }
        return false;
    }

    private void adjustHand(boolean off, boolean rotation, char axis, float amount) {
        RedlineConfig.Data c = RedlineConfig.get();
        if (!rotation) {
            switch (axis) {
                case 'x' -> { if (off) c.offHandX = clamp(c.offHandX + amount, -1, 1); else c.mainHandX = clamp(c.mainHandX + amount, -1, 1); }
                case 'y' -> { if (off) c.offHandY = clamp(c.offHandY + amount, -1, 1); else c.mainHandY = clamp(c.mainHandY + amount, -1, 1); }
                case 'z' -> { if (off) c.offHandZ = clamp(c.offHandZ + amount, -1, 1); else c.mainHandZ = clamp(c.mainHandZ + amount, -1, 1); }
            }
        } else {
            switch (axis) {
                case 'x' -> { if (off) c.offHandRotX = clamp(c.offHandRotX + amount, -180, 180); else c.mainHandRotX = clamp(c.mainHandRotX + amount, -180, 180); }
                case 'y' -> { if (off) c.offHandRotY = clamp(c.offHandRotY + amount, -180, 180); else c.mainHandRotY = clamp(c.mainHandRotY + amount, -180, 180); }
                case 'z' -> { if (off) c.offHandRotZ = clamp(c.offHandRotZ + amount, -180, 180); else c.mainHandRotZ = clamp(c.mainHandRotZ + amount, -180, 180); }
            }
        }
        RedlineConfig.save();
    }

    private void updateSlider(double mouseX) {
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        RedlineConfig.Data c = RedlineConfig.get();
        float value;
        switch (draggingSlider) {
            case 0, 1 -> {
                boolean off = draggingSlider == 1;
                float t = (float) Math.max(0, Math.min(1, (mouseX - (x + (off ? 297 : 25))) / 238.0));
                ViewmodelModule.setScale(off ? "OFF" : "MAIN", 0.3f + 1.7f * t);
            }
            case 2 -> {
                float t = (float) Math.max(0, Math.min(1, (mouseX - (x + 18)) / (double) (W - 36)));
                ViewmodelModule.setSwingSpeed(0.1f + 2.9f * t);
            }
            case 3 -> {
                float t = (float) Math.max(0, Math.min(1, (mouseX - (x + 18)) / (double) (W - 36)));
                ViewmodelModule.setSwingPower(3.0f * t);
            }
            default -> { return; }
        }
        long now = System.currentTimeMillis();
        if (now - lastSave > 250) {
            RedlineConfig.save();
            lastSave = now;
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (draggingSlider >= 0 && event.button() == 0) {
            updateSlider(event.x());
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && draggingSlider >= 0) {
            updateSlider(event.x());
            draggingSlider = -1;
            RedlineConfig.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static boolean inside(double mx, double my, double x, double y, double w, double h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static void rounded(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        for (int row = 0; row < h; row++) {
            int inset = 0;
            if (row < r) { int d = r - row; inset = r - (int) Math.sqrt(Math.max(0, r * r - d * d)); }
            else if (row >= h - r) { int d = row - (h - r - 1); inset = r - (int) Math.sqrt(Math.max(0, r * r - d * d)); }
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }
}
