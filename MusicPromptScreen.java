package com.redline.visuals.music;

import com.redline.visuals.config.RedlineConfig;
import com.redline.visuals.theme.ThemeBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class MusicPromptScreen extends Screen {
    private EditBox prompt;

    public MusicPromptScreen() { super(Component.literal("REDLINE AI MUSIC")); }

    @Override
    protected void init() {
        int width = 392;
        int x = (this.width - width) / 2;
        int y = this.height / 2 - 54;
        prompt = new EditBox(font, x + 14, y + 40, width - 28, 24,
                Component.literal("Describe a mood, genre or energy"));
        prompt.setMaxLength(200);
        prompt.setValue(RedlineConfig.get().lastQuery == null ? "" : RedlineConfig.get().lastQuery);
        addRenderableWidget(prompt);
        addRenderableWidget(Button.builder(Component.literal("ANALYSE & QUEUE"), button -> submit())
                .bounds(x + 14, y + 77, 208, 25).build());
        addRenderableWidget(Button.builder(Component.literal("CLOSE"), button -> onClose())
                .bounds(x + 232, y + 77, width - 246, 25).build());
        setInitialFocus(prompt);
    }

    private void submit() {
        if (prompt != null) MusicEngine.requestMood(prompt.getValue());
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        ThemeBridge.Palette palette = ThemeBridge.palette();
        int x = (width - 392) / 2;
        int y = height / 2 - 54;
        graphics.fill(0, 0, width, height, 0x99000000);
        graphics.fill(x, y, x + 392, y + 120, palette.panel());
        graphics.renderOutline(x, y, 392, 120, palette.outline());
        if (palette.liquidGlass()) graphics.fill(x + 12, y + 2, x + 380, y + 3, 0x66FFFFFF);
        graphics.drawString(font, "REDLINE AI MUSIC", x + 14, y + 13, palette.text(), false);
        graphics.drawString(font, "Genre  /  BPM  /  mood  /  local library  /  platform search",
                x + 14, y + 27, palette.muted(), false);
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ENTER) {
            submit();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
