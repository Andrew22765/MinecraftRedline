package com.redline.visuals.modules;

import com.redline.visuals.config.RedlineConfig;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/** Local-only decorative accessories, drawn without changing player model or hitbox. */
public final class CosmeticRenderer {
    private CosmeticRenderer() {}

    public static void register() {
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> render());
    }

    private static void render() {
        Minecraft mc = Minecraft.getInstance();
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (mc.player == null || !cfg.cosmeticsEnabled) return;

        double px = mc.player.getX();
        double py = mc.player.getY() + mc.player.getBbHeight() + 0.35;
        double pz = mc.player.getZ();
        if (cfg.cosmeticHalo) drawRing(px, py, pz, 0.48, 0xE6A8D8FF, 0);
        if (cfg.cosmeticOrbit) {
            drawRing(px, py - 0.18, pz, 0.62, 0xC9D7A7FF, 0.72);
            drawRing(px, py - 0.18, pz, 0.62, 0xB9A8E9FF, -0.72);
        }
    }

    private static void drawRing(double x, double y, double z, double radius, int color, double tilt) {
        Vec3 previous = null;
        for (int i = 0; i <= 48; i++) {
            double angle = i * Math.PI * 2.0 / 48.0;
            double cx = Math.cos(angle) * radius;
            double cz = Math.sin(angle) * radius;
            Vec3 point = new Vec3(x + cx, y + Math.sin(angle) * tilt * 0.22, z + cz);
            if (previous != null) Gizmos.line(previous, point, color, 2.0f).persistForMillis(60);
            previous = point;
        }
    }
}
