package com.redline.visuals.render;

import com.redline.visuals.config.RedlineConfig;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;

/** Client-only render helpers. No packets or gameplay state are modified. */
public final class VisualRenderer {
    private static final Deque<Vec3> TRAIL = new ArrayDeque<>();
    private static int tickCounter;

    private VisualRenderer() {}

    public static void register() {
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> renderWorld());
    }

    public static void tick(Minecraft client) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (!cfg.trails || client.player == null || client.level == null) {
            TRAIL.clear();
            return;
        }
        if (++tickCounter % 2 != 0) return;
        Player player = client.player;
        TRAIL.addLast(new Vec3(player.getX(), player.getY() + 0.08, player.getZ()));
        while (TRAIL.size() > 40) TRAIL.removeFirst();
    }

    private static void renderWorld() {
        Minecraft client = Minecraft.getInstance();
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (client.level == null || client.player == null) return;

        if (cfg.hitboxes) {
            int drawn = 0;
            int stroke = cfg.hitboxColor;
            int fill = (stroke & 0x00FFFFFF) | 0x26000000;
            GizmoStyle style = cfg.hitboxFill
                    ? GizmoStyle.strokeAndFill(stroke, 1.35f, fill)
                    : GizmoStyle.stroke(stroke, 1.35f);
            for (Entity entity : client.level.entitiesForRendering()) {
                if (entity == client.player || entity.isRemoved() || !entity.isAlive()) continue;
                if (client.player.distanceToSqr(entity) > 24.0 * 24.0) continue;
                Gizmos.cuboid(entity.getBoundingBox().inflate(0.012), style).persistForMillis(55);
                if (++drawn >= 100) break;
            }
        }

        if (cfg.trails && TRAIL.size() > 1) {
            Vec3 previous = null;
            int index = 0;
            int count = TRAIL.size();
            for (Vec3 point : TRAIL) {
                if (previous != null) {
                    float fade = Math.max(0.08f, (float) index / count);
                    int color = withAlpha(cfg.trailColor, fade);
                    Gizmos.line(previous, point, color, 2.2f).persistForMillis(55);
                }
                previous = point;
                index++;
            }
        }

        if (cfg.cosmeticsEnabled && cfg.hatEnabled && cfg.chinaHat && client.player != null) {
            drawChinaHat(client.player, 0xD9FF5E86);
        }
    }

    private static void drawChinaHat(Player player, int color) {
        double yTop = player.getY() + player.getBbHeight() + 0.16;
        double yRim = yTop - 0.28;
        double radius = 0.62;
        Vec3 apex = new Vec3(player.getX(), yTop, player.getZ());
        Vec3 last = null;
        final int segments = 28;
        for (int i = 0; i <= segments; i++) {
            double angle = (Math.PI * 2.0 * i) / segments;
            Vec3 rim = new Vec3(player.getX() + Math.cos(angle) * radius,
                    yRim, player.getZ() + Math.sin(angle) * radius);
            if (last != null) Gizmos.line(last, rim, color, 2.0f).persistForMillis(55);
            Gizmos.line(apex, rim, (color & 0x00FFFFFF) | 0x8A000000, 1.0f).persistForMillis(55);
            last = rim;
        }
    }

    private static int withAlpha(int argb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(((argb >>> 24) & 255) * alpha)));
        return (argb & 0x00FFFFFF) | (a << 24);
    }
}
