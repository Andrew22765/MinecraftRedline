package com.redline.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import com.redline.visuals.config.RedlineConfig;
import com.redline.visuals.gui.ClickGui;
import com.redline.visuals.hud.HudOverlay;
import com.redline.visuals.music.MusicEngine;
import com.redline.visuals.music.LocalAudioMixer;
import com.redline.visuals.music.MusicIslandOverlay;
import com.redline.visuals.performance.AutoProfile;
import com.redline.visuals.render.VisualOptions;
import com.redline.visuals.render.VisualRenderer;
import com.redline.visuals.theme.ThemeBridge;
import com.redline.visuals.modules.SkyCloudModule;
import com.redline.visuals.modules.CosmeticRenderer;
import com.redline.visuals.modules.ViewmodelModule;
import com.redline.visuals.modules.ViewmodelEditOverlay;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RedlineClient implements ClientModInitializer {
    public static final String MOD_ID = "redline_visuals";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static KeyMapping clickGuiKey;
    private static KeyMapping hudEditKey;

    @Override
    public void onInitializeClient() {
        RedlineConfig.load();
        ThemeBridge.bind(() -> RedlineConfig.get().themeId);

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main")
        );
        clickGuiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.redline_visuals.clickgui", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_GRAVE_ACCENT, category
        ));
        hudEditKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.redline_visuals.hud_edit", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_H, category
        ));

        VisualRenderer.register();
        CosmeticRenderer.register();
        HudOverlay.register();
        MusicIslandOverlay.register();
        MusicEngine.initialize();

        ClientTickEvents.END_CLIENT_TICK.register(RedlineClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            VisualOptions.restore(client);
            AutoProfile.restore(client);
            SkyCloudModule.restore(client);
            ViewmodelModule.restore(client);
            LocalAudioMixer.close();
            RedlineConfig.save();
        });
    }

    private static void tick(Minecraft client) {
        while (clickGuiKey.consumeClick()) {
            if (client.screen instanceof ClickGui gui) {
                gui.requestClose();
            } else if (client.screen == null) {
                client.setScreen(new ClickGui());
            }
        }
        while (hudEditKey.consumeClick()) {
            RedlineConfig.get().hudEditMode = !RedlineConfig.get().hudEditMode;
            RedlineConfig.save();
        }

        VisualRenderer.tick(client);
        VisualOptions.tick(client);
        AutoProfile.tick(client);
        SkyCloudModule.tick(client);
        HudOverlay.tick(client);
        ViewmodelModule.tick(client);
        ViewmodelEditOverlay.tick(client);
        MusicIslandOverlay.tick(client);
    }
}
