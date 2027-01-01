package com.redline.visuals.modules;

import com.redline.visuals.config.RedlineConfig;
import com.redline.visuals.theme.ThemeBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.InteractionHand;
import org.lwjgl.glfw.GLFW;

/** Quick, no-keybind viewmodel editor shown alongside the existing HUD editor. */
public final class ViewmodelEditOverlay {
    private static final int WIDTH = 198;
    private static final int HEIGHT = 252;
    private static boolean wasMouseDown;
    private static int draggingSlider = -1;
    private static long lastSliderSave;

    private ViewmodelEditOverlay() {}

    public static void tick(Minecraft client) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (client == null || !cfg.hudEditMode || client.screen != null || client.player == null) {
            wasMouseDown = false;
            return;
        }
        long window = client.getWindow().handle();
        double[] mx = new double[1], my = new double[1];
        GLFW.glfwGetCursorPos(window, mx, my);
        double x = toGuiX(client, mx[0]);
        double y = toGuiY(client, my[0]);
        boolean down = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_1) == GLFW.GLFW_PRESS;
        if (down && !wasMouseDown && contains(panelX(client), panelY(client), x, y, WIDTH, HEIGHT)) {
            handleClick(client, x, y);
        }
        if (down && draggingSlider >= 0) {
            updateSwingSlider(client, x);
        }
        if (!down && draggingSlider >= 0) {
            RedlineConfig.save();
            draggingSlider = -1;
        }
        wasMouseDown = down;
    }

    public static boolean handleScroll(long window, double verticalAmount) {
        Minecraft client = Minecraft.getInstance();
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (client == null || client.screen != null || !cfg.hudEditMode || verticalAmount == 0.0) return false;

        double[] mx = new double[1], my = new double[1];
        GLFW.glfwGetCursorPos(window, mx, my);
        double x = toGuiX(client, mx[0]);
        double y = toGuiY(client, my[0]);
        int px = panelX(client), py = panelY(client);
        // Wheel scaling only activates while the pointer is over the scale row.
        if (!contains(px + 7, py + 59, x, y, WIDTH - 14, 22)) return false;
        ViewmodelModule.adjustSelectedScale(verticalAmount > 0 ? 0.05f : -0.05f);
        return true;
    }

    public static void render(GuiGraphics g) {
        Minecraft client = Minecraft.getInstance();
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (client == null || !cfg.hudEditMode || client.options.hideGui) return;

        ThemeBridge.Palette p = ThemeBridge.palette();
        int x = panelX(client), y = panelY(client);
        rounded(g, x + 2, y + 3, WIDTH, HEIGHT, 12, 0x44000000);
        rounded(g, x, y, WIDTH, HEIGHT, 12, p.panel());
        g.renderOutline(x, y, WIDTH, HEIGHT, p.outline());
        if (p.liquidGlass()) g.fill(x + 13, y + 1, x + WIDTH - 13, y + 2, 0x77FFFFFF);
        g.drawString(client.font, "VIEWMODEL EDIT", x + 10, y + 8, p.text(), false);
        button(g, x + 126, y + 5, 64, 18, cfg.viewmodelEnabled ? "ON" : "OFF", cfg.viewmodelEnabled, p);
        g.drawString(client.font, "HUD edit  •  wheel = scale", x + 10, y + 21, p.muted(), false);

        boolean off = "OFF".equalsIgnoreCase(cfg.viewmodelSelectedHand);
        button(g, x + 8, y + 40, 86, 20, "MAIN HAND", !off, p);
        button(g, x + 102, y + 40, 88, 20, "OFF HAND", off, p);

        float scale = off ? cfg.offHandScale : cfg.mainHandScale;
        button(g, x + 8, y + 62, 52, 16, "LEAD " + ("LEFT".equalsIgnoreCase(cfg.leadingHand) ? "L" : "R"), false, p);
        label(g, x + 66, y + 66, "SCALE", p.muted());
        String scaleText = String.format(java.util.Locale.ROOT, "%.2fx", scale);
        g.drawString(client.font, scaleText, x + 108, y + 66, p.text(), false);
        button(g, x + 145, y + 62, 18, 16, "−", false, p);
        button(g, x + 168, y + 62, 18, 16, "+", false, p);

        drawAdjustRow(g, client, x, y + 82, "X", off ? cfg.offHandX : cfg.mainHandX, p);
        drawAdjustRow(g, client, x, y + 99, "Y", off ? cfg.offHandY : cfg.mainHandY, p);
        drawAdjustRow(g, client, x, y + 116, "Z", off ? cfg.offHandZ : cfg.mainHandZ, p);
        drawRotationRow(g, client, x, y + 136, "RX", off ? cfg.offHandRotX : cfg.mainHandRotX, p);
        drawRotationRow(g, client, x, y + 153, "RY", off ? cfg.offHandRotY : cfg.mainHandRotY, p);
        drawRotationRow(g, client, x, y + 170, "RZ", off ? cfg.offHandRotZ : cfg.mainHandRotZ, p);

        String item = currentItemKey(client);
        String style = ViewmodelModule.styleFor(cfg, item);
        button(g, x + 8, y + 190, WIDTH - 16, 17, "SWING " + item + "  /  " + style + "  ›", false, p);
        drawValueSlider(g, x, y + 211, "SWING SPEED", cfg.handSwingSpeed, 0.1f, 3.0f, p);
        drawValueSlider(g, x, y + 230, "SWING POWER", cfg.handSwingPower, 0.0f, 3.0f, p);
    }

    private static void handleClick(Minecraft client, double mouseX, double mouseY) {
        int x = panelX(client), y = panelY(client);
        if (contains(x + 126, y + 5, mouseX, mouseY, 64, 18)) {
            RedlineConfig.get().viewmodelEnabled = !RedlineConfig.get().viewmodelEnabled;
            RedlineConfig.save();
            ViewmodelModule.tick(client);
            return;
        }
        if (contains(x + 8, y + 40, mouseX, mouseY, 86, 20)) {
            ViewmodelModule.selectHand("MAIN"); return;
        }
        if (contains(x + 102, y + 40, mouseX, mouseY, 88, 20)) {
            ViewmodelModule.selectHand("OFF"); return;
        }
        if (contains(x + 8, y + 62, mouseX, mouseY, 52, 16)) {
            RedlineConfig.Data cfg = RedlineConfig.get();
            cfg.leadingHand = "LEFT".equalsIgnoreCase(cfg.leadingHand) ? "RIGHT" : "LEFT";
            RedlineConfig.save();
            ViewmodelModule.tick(client);
            return;
        }
        if (contains(x + 145, y + 62, mouseX, mouseY, 18, 16)) {
            ViewmodelModule.adjustSelectedScale(-0.05f); return;
        }
        if (contains(x + 168, y + 62, mouseX, mouseY, 18, 16)) {
            ViewmodelModule.adjustSelectedScale(0.05f); return;
        }
        if (adjustAxis(x, y + 82, mouseX, mouseY, 'x')) return;
        if (adjustAxis(x, y + 99, mouseX, mouseY, 'y')) return;
        if (adjustAxis(x, y + 116, mouseX, mouseY, 'z')) return;
        if (adjustRotation(x, y + 136, mouseX, mouseY, 'x')) return;
        if (adjustRotation(x, y + 153, mouseX, mouseY, 'y')) return;
        if (adjustRotation(x, y + 170, mouseX, mouseY, 'z')) return;
        if (contains(x + 8, y + 190, mouseX, mouseY, WIDTH - 16, 17)) {
            ViewmodelModule.cycleCurrentStyle(client);
            return;
        }
        if (contains(x + 8, y + 211, mouseX, mouseY, WIDTH - 16, 15)) {
            draggingSlider = 0;
            updateSwingSlider(client, mouseX);
            return;
        }
        if (contains(x + 8, y + 230, mouseX, mouseY, WIDTH - 16, 15)) {
            draggingSlider = 1;
            updateSwingSlider(client, mouseX);
        }
    }

    private static void drawValueSlider(GuiGraphics g, int x, int y, String title,
                                        float value, float min, float max, ThemeBridge.Palette p) {
        g.drawString(Minecraft.getInstance().font, title, x + 9, y + 2, p.muted(), false);
        String number = String.format(java.util.Locale.ROOT, "%.2f", value);
        g.drawString(Minecraft.getInstance().font, number, x + WIDTH - 9 - Minecraft.getInstance().font.width(number), y + 2, p.text(), false);
        int left = x + 9, right = x + WIDTH - 9;
        int barY = y + 13;
        g.fill(left, barY, right, barY + 3, 0x66505C70);
        float t = (value - min) / (max - min);
        int knobX = left + Math.round((right - left) * Math.max(0.0f, Math.min(1.0f, t)));
        g.fill(left, barY, knobX, barY + 3, p.accent());
        rounded(g, knobX - 3, barY - 2, 6, 7, 3, p.text());
    }

    private static void updateSwingSlider(Minecraft client, double mouseX) {
        if (draggingSlider < 0) return;
        int x = panelX(client);
        float t = (float) Math.max(0.0, Math.min(1.0, (mouseX - (x + 9)) / (double) (WIDTH - 18)));
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (draggingSlider == 0) cfg.handSwingSpeed = 0.1f + 2.9f * t;
        else cfg.handSwingPower = 3.0f * t;
        long now = System.currentTimeMillis();
        if (now - lastSliderSave > 300) {
            RedlineConfig.save();
            lastSliderSave = now;
        }
    }

    private static boolean adjustAxis(int panelX, int rowY, double mx, double my, char axis) {
        if (contains(panelX + 8, rowY, mx, my, 24, 16)) {
            ViewmodelModule.adjustSelectedPosition(axis, -0.025f); return true;
        }
        if (contains(panelX + 164, rowY, mx, my, 24, 16)) {
            ViewmodelModule.adjustSelectedPosition(axis, 0.025f); return true;
        }
        return false;
    }

    private static boolean adjustRotation(int panelX, int rowY, double mx, double my, char axis) {
        if (contains(panelX + 8, rowY, mx, my, 24, 16)) {
            ViewmodelModule.adjustSelectedRotation(axis, -2.0f); return true;
        }
        if (contains(panelX + 164, rowY, mx, my, 24, 16)) {
            ViewmodelModule.adjustSelectedRotation(axis, 2.0f); return true;
        }
        return false;
    }

    private static void drawRotationRow(GuiGraphics g, Minecraft client, int x, int y,
                                        String axis, float value, ThemeBridge.Palette p) {
        button(g, x + 8, y, 24, 16, "−", false, p);
        button(g, x + 164, y, 24, 16, "+", false, p);
        String text = axis + "  " + Math.round(value) + "°";
        g.drawString(client.font, text, x + 76 - client.font.width(text) / 2, y + 4, p.text(), false);
    }

    private static void drawAdjustRow(GuiGraphics g, Minecraft client, int x, int y,
                                      String axis, float value, ThemeBridge.Palette p) {
        button(g, x + 8, y, 24, 16, "−", false, p);
        button(g, x + 164, y, 24, 16, "+", false, p);
        String text = axis + "  " + String.format(java.util.Locale.ROOT, "%+.3f", value);
        g.drawString(client.font, text, x + 76 - client.font.width(text) / 2, y + 4, p.text(), false);
    }

    private static void label(GuiGraphics g, int x, int y, String text, int color) {
        g.drawString(Minecraft.getInstance().font, text, x, y, color, false);
    }

    private static void button(GuiGraphics g, int x, int y, int w, int h,
                               String text, boolean selected, ThemeBridge.Palette p) {
        rounded(g, x, y, w, h, 5, selected ? p.accent() : p.card());
        int color = selected ? p.text() : p.muted();
        g.drawString(Minecraft.getInstance().font, text,
                x + (w - Minecraft.getInstance().font.width(text)) / 2,
                y + (h - 8) / 2, color, false);
    }

    private static String currentItemKey(Minecraft client) {
        if (client.player == null) return "EMPTY";
        InteractionHand hand = "OFF".equalsIgnoreCase(RedlineConfig.get().viewmodelSelectedHand)
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return ViewmodelModule.itemKey(client.player.getItemInHand(hand));
    }

    private static int panelX(Minecraft client) {
        return Math.max(6, client.getWindow().getGuiScaledWidth() - WIDTH - 12);
    }

    private static int panelY(Minecraft client) {
        return Math.max(36, client.getWindow().getGuiScaledHeight() - HEIGHT - 14);
    }

    private static double toGuiX(Minecraft client, double x) {
        return x * client.getWindow().getGuiScaledWidth() / Math.max(1, client.getWindow().getScreenWidth());
    }

    private static double toGuiY(Minecraft client, double y) {
        return y * client.getWindow().getGuiScaledHeight() / Math.max(1, client.getWindow().getScreenHeight());
    }

    private static boolean contains(double x, double y, double mouseX, double mouseY, double w, double h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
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
