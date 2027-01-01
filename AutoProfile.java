package com.redline.visuals.performance;

import com.redline.visuals.RedlineClient;
import com.redline.visuals.config.RedlineConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ParticleStatus;

/** Conservative, reversible client-side quality profile. */
public final class AutoProfile {
    private static boolean captured;
    private static double originalEntityDistance = 1.0;
    private static ParticleStatus originalParticles = ParticleStatus.ALL;
    private static String originalCloudMode = "OFF";
    private static boolean originalCustomSky;
    private static int originalVolumetricSteps = 48;
    private static int originalCloudBufferScale = 1;
    private static long lastUpdate;
    private static int lowSamples;
    private static int highSamples;
    private static boolean profileChangedVisuals;

    private AutoProfile() {}

    public static void tick(Minecraft client) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (!cfg.performanceOptimizer || !cfg.autoProfile) {
            restore(client);
            return;
        }
        if (!captured) capture(client);
        if (client.player == null || System.currentTimeMillis() - lastUpdate < 2500) return;
        lastUpdate = System.currentTimeMillis();

        int fps = client.getFps();
        if (fps < 45) {
            lowSamples++;
            highSamples = 0;
        } else if (fps > 100) {
            highSamples++;
            lowSamples = 0;
        } else {
            lowSamples = Math.max(0, lowSamples - 1);
            highSamples = Math.max(0, highSamples - 1);
        }

        if (lowSamples >= 2) {
            if (cfg.optimizedParticles) client.options.particles().set(ParticleStatus.MINIMAL);
            client.options.entityDistanceScaling().set(Math.min(originalEntityDistance, cfg.smartEntityDistance));
            cfg.volumetricSteps = Math.max(12, cfg.volumetricSteps - 8);
            cfg.cloudBufferScale = Math.min(4, cfg.cloudBufferScale + 1);
            if ("VOLUMETRIC".equals(cfg.cloudMode)) cfg.cloudMode = "FAST";
            if (cfg.autoProfileSky) cfg.customSky = false;
            profileChangedVisuals = true;
            lowSamples = 0;
            RedlineConfig.save();
        } else if (highSamples >= 3) {
            if (cfg.optimizedParticles) client.options.particles().set(originalParticles);
            client.options.entityDistanceScaling().set(originalEntityDistance);
            cfg.volumetricSteps = Math.min(96, cfg.volumetricSteps + 4);
            cfg.cloudBufferScale = Math.max(1, cfg.cloudBufferScale - 1);
            if (cfg.autoProfileSky) cfg.customSky = true;
            cfg.cloudMode = "VOLUMETRIC";
            profileChangedVisuals = true;
            highSamples = 0;
            RedlineConfig.save();
        }
    }

    private static void capture(Minecraft client) {
        originalEntityDistance = client.options.entityDistanceScaling().get();
        originalParticles = client.options.particles().get();
        originalCloudMode = RedlineConfig.get().cloudMode;
        originalCustomSky = RedlineConfig.get().customSky;
        originalVolumetricSteps = RedlineConfig.get().volumetricSteps;
        originalCloudBufferScale = RedlineConfig.get().cloudBufferScale;
        captured = true;
    }

    public static void restore(Minecraft client) {
        if (!captured) return;
        try {
            client.options.entityDistanceScaling().set(originalEntityDistance);
            client.options.particles().set(originalParticles);
        } catch (Exception exception) {
            RedlineClient.LOGGER.warn("Could not restore performance settings", exception);
        }
        if (profileChangedVisuals) {
            RedlineConfig.get().cloudMode = originalCloudMode;
            RedlineConfig.get().customSky = originalCustomSky;
            RedlineConfig.get().volumetricSteps = originalVolumetricSteps;
            RedlineConfig.get().cloudBufferScale = originalCloudBufferScale;
            RedlineConfig.save();
        }
        captured = false;
        profileChangedVisuals = false;
        lowSamples = 0;
        highSamples = 0;
    }
}
