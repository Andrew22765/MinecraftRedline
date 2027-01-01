package com.redline.visuals.render;

import com.redline.visuals.config.RedlineConfig;
import net.minecraft.client.Minecraft;

/** Applies and restores FullBright. Cloud status is owned only by SkyCloudModule. */
public final class VisualOptions {
    private static boolean gammaCaptured;
    private static double previousGamma = 0.5;

    private VisualOptions() {}

    public static void tick(Minecraft client) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (cfg.fullBright) {
            if (!gammaCaptured) {
                previousGamma = client.options.gamma().get();
                gammaCaptured = true;
            }
            client.options.gamma().set(1.0);
        } else if (gammaCaptured) {
            client.options.gamma().set(previousGamma);
            gammaCaptured = false;
        }
    }

    public static void restore(Minecraft client) {
        if (client != null && gammaCaptured) client.options.gamma().set(previousGamma);
        gammaCaptured = false;
    }
}
