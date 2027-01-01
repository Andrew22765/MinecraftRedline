package com.redline.visuals.modules;

import com.redline.visuals.RedlineClient;
import com.redline.visuals.config.RedlineConfig;
import com.redline.visuals.mixin.GameRendererAccessor;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Switches vanilla Fast clouds and the bundled experimental screen-space post effect. */
public final class SkyCloudModule {
    private static String activeEffect = "";
    private static boolean cloudStateCaptured;
    private static CloudStatus oldCloudState = CloudStatus.FANCY;
    private static boolean warned;

    private SkyCloudModule() {}

    public static void tick(Minecraft client) {
        if (client == null || client.gameRenderer == null) return;
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (client.level == null) {
            restoreCloudStatus(client);
            clear(client);
            return;
        }

        String cloudMode = cfg.cloudMode == null ? "OFF" : cfg.cloudMode;
        if (!"OFF".equals(cloudMode)) {
            if (!cloudStateCaptured) {
                oldCloudState = client.options.cloudStatus().get();
                cloudStateCaptured = true;
            }
            client.options.cloudStatus().set("FAST".equals(cloudMode) ? CloudStatus.FAST : CloudStatus.OFF);
        } else {
            restoreCloudStatus(client);
        }

        String effect = select(cfg);
        if (effect.equals(activeEffect)) return;
        if (effect.isEmpty()) {
            clear(client);
            return;
        }
        try {
            Identifier id = Identifier.fromNamespaceAndPath(RedlineClient.MOD_ID, effect);
            ((GameRendererAccessor) client.gameRenderer).redline$setPostEffect(id);
            activeEffect = effect;
        } catch (RuntimeException | LinkageError error) {
            clear(client);
            if (!warned) {
                warned = true;
                RedlineClient.LOGGER.error("REDLINE post-effect could not be activated; vanilla rendering remains available", error);
            }
        }
    }

    private static String select(RedlineConfig.Data cfg) {
        boolean clouds = "VOLUMETRIC".equals(cfg.cloudMode);
        boolean sky = cfg.customSky;
        if (!sky && !clouds) return "";

        String preset = CloudPreset.current().shaderId();
        if (!sky) return "clouds_" + preset;
        String state = "_state_s" + (cfg.customSun ? "1" : "0")
                + "m" + (cfg.customMoon ? "1" : "0")
                + "t" + (cfg.starfield ? "1" : "0")
                + "b" + (cfg.blackHole ? "1" : "0");
        return clouds ? "sky_clouds_" + preset + state : "sky" + state;
    }

    private static void restoreCloudStatus(Minecraft client) {
        if (cloudStateCaptured) {
            client.options.cloudStatus().set(oldCloudState);
            cloudStateCaptured = false;
        }
    }

    private static void clear(Minecraft client) {
        if (activeEffect.isEmpty()) return;
        try {
            Identifier current = client.gameRenderer.currentPostEffect();
            if (current != null && RedlineClient.MOD_ID.equals(current.getNamespace())) {
                client.gameRenderer.clearPostEffect();
            }
        } catch (RuntimeException error) {
            RedlineClient.LOGGER.debug("Could not clear REDLINE post effect", error);
        }
        activeEffect = "";
    }

    public static void restore(Minecraft client) {
        if (client != null) clear(client);
        if (client != null) restoreCloudStatus(client);
    }

    public static void setCloudMode(String mode) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        cfg.cloudMode = switch (mode == null ? "OFF" : mode.toUpperCase()) {
            case "FAST" -> "FAST";
            case "VOLUMETRIC" -> "VOLUMETRIC";
            default -> "OFF";
        };
        RedlineConfig.save();
    }

    public static void cycleCloudMode() {
        String next = switch (RedlineConfig.get().cloudMode) {
            case "OFF" -> "FAST";
            case "FAST" -> "VOLUMETRIC";
            default -> "OFF";
        };
        setCloudMode(next);
    }

    public static void setDensity(float value) {
        RedlineConfig.get().cloudDensity = clamp(value, 0.05f, 1.0f);
        RedlineConfig.save();
    }

    public static void setSpeed(float value) {
        RedlineConfig.get().cloudSpeed = clamp(value, 0.0f, 1.0f);
        RedlineConfig.save();
    }

    public static void setHeight(float value) {
        RedlineConfig.get().cloudHeight = clamp(value, 80.0f, 320.0f);
        RedlineConfig.save();
    }

    public static void setBlackHole(boolean enabled) {
        RedlineConfig.get().blackHole = enabled;
        RedlineConfig.save();
    }

    public static void setCustomSky(boolean enabled) {
        RedlineConfig.get().customSky = enabled;
        RedlineConfig.save();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
