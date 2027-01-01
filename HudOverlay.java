package com.redline.visuals.hud;

import com.redline.visuals.RedlineClient;
import com.redline.visuals.config.RedlineConfig;
import com.redline.visuals.music.MusicEngine;
import com.redline.visuals.theme.ThemeBridge;
import com.redline.visuals.modules.ViewmodelEditOverlay;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public final class HudOverlay {
    private static boolean wasMouseDown;
    private static int dragging = -1;
    private static double dragOffsetX;
    private static double dragOffsetY;
    private static long lastSaved;

    private HudOverlay() {}

    public static void register() {
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(RedlineClient.MOD_ID, "redline_hud"),
                (graphics, deltaTracker) -> render(graphics)
        );
    }

    public static void tick(Minecraft client) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (!cfg.hudEditMode || client.screen != null || client.player == null) {
            dragging = -1;
            wasMouseDown = false;
            return;
        }

        double[] mx = new double[1], my = new double[1];
        long handle = client.getWindow().handle();
        GLFW.glfwGetCursorPos(handle, mx, my);
        double x = mx[0] * client.getWindow().getGuiScaledWidth() / client.getWindow().getScreenWidth();
        double y = my[0] * client.getWindow().getGuiScaledHeight() / client.getWindow().getScreenHeight();
        boolean down = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_1) == GLFW.GLFW_PRESS;

        if (down && !wasMouseDown) {
            dragging = hitCard(cfg, x, y);
            if (dragging >= 0) {
                dragOffsetX = x - getX(cfg, dragging);
                dragOffsetY = y - getY(cfg, dragging);
            }
        } else if (down && dragging >= 0) {
            setPosition(cfg, dragging, (int) (x - dragOffsetX), (int) (y - dragOffsetY));
        } else if (!down && wasMouseDown) {
            dragging = -1;
            if (System.currentTimeMillis() - lastSaved > 250) {
                RedlineConfig.save();
                lastSaved = System.currentTimeMillis();
            }
        }
        wasMouseDown = down;
    }

    private static int hitCard(RedlineConfig.Data cfg, double x, double y) {
        if (cfg.fpsHud && inside(x, y, cfg.fpsX, cfg.fpsY)) return 0;
        if (cfg.coordsHud && inside(x, y, cfg.coordsX, cfg.coordsY)) return 1;
        if (cfg.pingHud && inside(x, y, cfg.pingX, cfg.pingY)) return 2;
        return -1;
    }

    private static boolean inside(double x, double y, int left, int top) {
        return x >= left && x <= left + 112 && y >= top && y <= top + 23;
    }

    private static int getX(RedlineConfig.Data cfg, int id) {
        return switch (id) { case 0 -> cfg.fpsX; case 1 -> cfg.coordsX; default -> cfg.pingX; };
    }

    private static int getY(RedlineConfig.Data cfg, int id) {
        return switch (id) { case 0 -> cfg.fpsY; case 1 -> cfg.coordsY; default -> cfg.pingY; };
    }

    private static void setPosition(RedlineConfig.Data cfg, int id, int x, int y) {
        x = Math.max(0, Math.min(3000, x));
        y = Math.max(0, Math.min(2000, y));
        switch (id) {
            case 0 -> { cfg.fpsX = x; cfg.fpsY = y; }
            case 1 -> { cfg.coordsX = x; cfg.coordsY = y; }
            case 2 -> { cfg.pingX = x; cfg.pingY = y; }
        }
    }

    private static void render(GuiGraphics graphics) {
        Minecraft client = Minecraft.getInstance();
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (client.options.hideGui) return;

        if (cfg.fpsHud) card(graphics, cfg.fpsX, cfg.fpsY, "FPS", Integer.toString(client.getFps()));
        if (cfg.coordsHud && client.player != null) {
            Vec3 pos = client.player.position();
            String coordinates = String.format("%.1f  %.1f  %.1f", pos.x, pos.y, pos.z);
            card(graphics, cfg.coordsX, cfg.coordsY, "XYZ", coordinates);
        }
        if (cfg.pingHud && client.player != null) {
            int ping = -1;
            if (client.getConnection() != null) {
                var info = client.getConnection().getPlayerInfo(client.player.getUUID());
                if (info != null) ping = info.getLatency();
            }
            card(graphics, cfg.pingX, cfg.pingY, "PING", ping < 0 ? "N/A" : ping + " ms");
        }
        if (cfg.hudEditMode) {
            graphics.drawString(client.font, "HUD EDIT: drag cards with mouse", 12, 100, 0xFFFFC56B, false);
            ViewmodelEditOverlay.render(graphics);
        }
    }

    private static void card(GuiGraphics graphics, int x, int y, String label, String value) {
        int width = Math.max(112, Minecraft.getInstance().font.width(value) + 52);
        ThemeBridge.Palette palette = ThemeBridge.palette();
        graphics.fill(x + 2, y + 2, x + width + 2, y + 25, 0x44000000);
        graphics.fill(x, y, x + width, y + 23, palette.card());
        graphics.renderOutline(x, y, width, 23, palette.outline());
        if (palette.liquidGlass()) graphics.fill(x + 8, y + 1, x + width - 8, y + 2, 0x55FFFFFF);
        graphics.drawString(Minecraft.getInstance().font, label, x + 7, y + 8, palette.muted(), false);
        graphics.drawString(Minecraft.getInstance().font, value, x + 45, y + 8, palette.text(), false);
    }

    private static void drawDynamicIsland(GuiGraphics graphics, Minecraft client) {
        String title = MusicEngine.nowPlayingTitle();
        boolean showTrack = System.currentTimeMillis() - MusicEngine.lastTrackChange() < 3000L;
        String primary = title.isBlank() ? "REDLINE MUSIC" : title;
        String secondary = showTrack ? MusicEngine.nowPlayingArtist() : "♪  •  •  ♪";
        int width = Math.min(310, Math.max(170, client.font.width(primary) + 52));
        int x = (client.getWindow().getGuiScaledWidth() - width) / 2;
        int y = 8;
        graphics.fill(x + 2, y + 3, x + width + 2, y + 37, 0x55000000);
        graphics.fill(x, y, x + width, y + 34, 0xF0090A0E);
        graphics.renderOutline(x, y, width, 34, 0xFF343843);
        graphics.fill(x + 9, y + 8, x + 28, y + 27, 0xFF343A4A);
        graphics.drawString(client.font, "R", x + 16, y + 14, 0xFFFCFCFF, false);
        graphics.drawString(client.font, primary, x + 36, y + 6, 0xFFF1F2F6, false);
        graphics.drawString(client.font, secondary, x + 36, y + 20, 0xFF9097A6, false);
        for (int i = 0; i < 4; i++) {
            int h = 3 + (int) ((Math.sin(System.currentTimeMillis() / 130.0 + i) + 1.0) * 4.0);
            graphics.fill(x + width - 18 + i * 3, y + 24 - h, x + width - 16 + i * 3, y + 24, 0xFF9A8BFF);
        }
    }
}
