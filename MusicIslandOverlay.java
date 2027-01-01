package com.redline.visuals.music;

import com.redline.visuals.RedlineClient;
import com.redline.visuals.config.RedlineConfig;
import com.redline.visuals.theme.ThemeBridge;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/** Top-centre Dynamic Island, styled using the active REDLINE theme. */
public final class MusicIslandOverlay {
    private static boolean wasMouseDown;
    private static boolean hovered;
    private static boolean seeking;
    private static boolean adjustingVolume;
    private static float expand;
    private static double mouseX;
    private static double mouseY;
    private static long lastSeekAt;

    private MusicIslandOverlay() {}

    public static void register() {
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(RedlineClient.MOD_ID, "dynamic_island"),
                (graphics, deltaTracker) -> render(graphics)
        );
    }

    public static void tick(Minecraft client) {
        if (client == null || client.getWindow() == null || !RedlineConfig.get().musicIsland) {
            hovered = false;
            wasMouseDown = false;
            seeking = false;
            adjustingVolume = false;
            return;
        }
        MusicArtwork.request(MusicEngine.currentCover());
        long handle = client.getWindow().handle();
        double[] x = new double[1], y = new double[1];
        GLFW.glfwGetCursorPos(handle, x, y);
        mouseX = x[0] * client.getWindow().getGuiScaledWidth() / Math.max(1, client.getWindow().getScreenWidth());
        mouseY = y[0] * client.getWindow().getGuiScaledHeight() / Math.max(1, client.getWindow().getScreenHeight());

        int width = client.getWindow().getGuiScaledWidth();
        int expandedX = (width - 374) / 2;
        boolean down = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_1) == GLFW.GLFW_PRESS;
        boolean inCollapsed = inside(mouseX, mouseY, (width - 220) / 2, 6, 220, 37);
        boolean inExpanded = inside(mouseX, mouseY, expandedX, 6, 374, 94);
        hovered = inCollapsed || (expand > 0.25f && inExpanded);
        float target = hovered ? 1.0f : 0.0f;
        expand += (target - expand) * 0.20f;
        if (Math.abs(target - expand) < 0.008f) expand = target;

        if (down && hovered && expand > 0.55f) {
            if (inside(mouseX, mouseY, expandedX + 16, 48, 246, 7)) {
                seeking = true;
                long now = System.currentTimeMillis();
                if (now - lastSeekAt > 35 && LocalAudioMixer.isActive()) {
                    LocalAudioMixer.seek((mouseX - (expandedX + 16)) / 246.0);
                    lastSeekAt = now;
                }
            } else if (inside(mouseX, mouseY, expandedX + 290, 82, 66, 5)) {
                adjustingVolume = true;
                MusicEngine.setVolume((float) ((mouseX - (expandedX + 290)) / 66.0));
            } else if (!wasMouseDown) {
                handleClick(client, expandedX, mouseX, mouseY);
            }
        } else if (!down) {
            seeking = false;
            adjustingVolume = false;
        }
        if (down && adjustingVolume && expand > 0.4f) {
            MusicEngine.setVolume((float) ((mouseX - (expandedX + 290)) / 66.0));
        }
        wasMouseDown = down;
    }

    private static void handleClick(Minecraft client, int left, double x, double y) {
        if (y >= 56 && y <= 80) {
            if (x >= left + 14 && x <= left + 64) {
                if (LocalAudioMixer.isActive()) MusicEngine.previous(); else MusicEngine.mediaPrevious();
            } else if (x >= left + 72 && x <= left + 120) {
                if (!LocalAudioMixer.toggle()) MusicEngine.mediaPlayPause();
            } else if (x >= left + 128 && x <= left + 176) {
                if (LocalAudioMixer.isActive()) MusicEngine.next(); else MusicEngine.mediaNext();
            } else if (x >= left + 278 && x <= left + 356) {
                client.setScreen(new MusicPromptScreen());
            }
        }
    }

    private static void render(GuiGraphics g) {
        Minecraft client = Minecraft.getInstance();
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (!cfg.musicIsland || client.options.hideGui) return;
        int width = client.getWindow().getGuiScaledWidth();
        int w = Math.round(220 + 154 * expand);
        int h = Math.round(37 + 57 * expand);
        int x = (width - w) / 2;
        int y = 6;
        ThemeBridge.Palette p = ThemeBridge.palette();
        int panel = p.liquidGlass() ? 0xEF111820 : 0xF40A0C12;

        rounded(g, x + 2, y + 3, w, h, 18, 0x44000000);
        rounded(g, x, y, w, h, 17, panel);
        g.renderOutline(x, y, w, h, p.outline());
        if (p.liquidGlass()) {
            g.fill(x + 16, y + 1, x + w - 16, y + 2, 0x77FFFFFF);
            g.fill(x + 2, y + 4, x + w - 2, y + 5, 0x22CDEAFF);
        }

        rounded(g, x + 9, y + 8, 22, 22, 6, p.card());
        MusicArtwork.draw(g, x + 9, y + 8, 22);
        if (MusicEngine.currentCover() == null) g.drawString(client.font, "R", x + 17, y + 15, p.text(), false);
        String title = MusicEngine.nowPlayingTitle();
        boolean reveal = !title.isBlank() && System.currentTimeMillis() - MusicEngine.lastTrackChange() < 3000L;
        g.drawString(client.font, title.isBlank() ? "REDLINE MUSIC" : trim(client, title, 145),
                x + 39, y + 8, p.text(), false);
        String subtitle = reveal ? MusicEngine.nowPlayingArtist() : (LocalAudioMixer.isPlaying() ? "LOCAL  •  PLAYING" : "♪  •  •  ♪");
        g.drawString(client.font, trim(client, subtitle, 138), x + 39, y + 21, p.muted(), false);
        drawEqualizer(g, x + w - 29, y + 15, p.accent());

        if (expand > 0.05f) {
            int alpha = Math.min(255, Math.round(expand * 255));
            int trackY = y + 42;
            g.fill(x + 16, trackY, x + 262, trackY + 4, (alpha << 24) | 0x00515C70);
            int progress = LocalAudioMixer.isActive() ? (int) (246 * LocalAudioMixer.progress()) : 0;
            if (progress > 0) g.fill(x + 16, trackY, x + 16 + progress, trackY + 4, p.accent());
            drawButton(g, x + 16, y + 57, 48, "PREV", p);
            drawButton(g, x + 72, y + 57, 48, LocalAudioMixer.isPlaying() ? "PAUSE" : "PLAY", p);
            drawButton(g, x + 128, y + 57, 48, "NEXT", p);
            drawButton(g, x + 278, y + 57, 78, "AI VIBE", p);
            g.drawString(client.font, "VOL", x + 264, y + 79, p.muted(), false);
            g.fill(x + 290, y + 82, x + 356, y + 85, 0x66515C70);
            g.fill(x + 290, y + 82, x + 290 + Math.round(66 * cfg.musicVolume), y + 85, p.accent());
        }
    }

    private static void drawButton(GuiGraphics g, int x, int y, int w, String label, ThemeBridge.Palette p) {
        rounded(g, x, y, w, 22, 7, p.card());
        g.drawString(Minecraft.getInstance().font, label,
                x + (w - Minecraft.getInstance().font.width(label)) / 2, y + 7, p.text(), false);
    }

    private static void drawEqualizer(GuiGraphics g, int x, int y, int color) {
        long time = System.currentTimeMillis();
        for (int i = 0; i < 5; i++) {
            int bar = 3 + (int) ((Math.sin(time / 115.0 + i * 0.9) + 1.0) * 5.0);
            g.fill(x + i * 3, y + 10 - bar, x + i * 3 + 2, y + 10, color);
        }
    }

    private static void rounded(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        for (int row = 0; row < h; row++) {
            int inset = 0;
            if (row < r) { int d = r - row; inset = r - (int) Math.sqrt(Math.max(0, r * r - d * d)); }
            else if (row >= h - r) { int d = row - (h - r - 1); inset = r - (int) Math.sqrt(Math.max(0, r * r - d * d)); }
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }

    private static String trim(Minecraft client, String value, int maxWidth) {
        if (value == null) return "";
        if (client.font.width(value) <= maxWidth) return value;
        String ellipsis = "…";
        String text = value;
        while (!text.isEmpty() && client.font.width(text + ellipsis) > maxWidth) {
            text = text.substring(0, text.length() - 1);
        }
        return text + ellipsis;
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && x <= left + width && y >= top && y <= top + height;
    }
}
