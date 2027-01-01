package com.redline.visuals.music;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/** Optional sidecar-cover loader. Files are decoded off-thread and uploaded on the render thread. */
final class MusicArtwork {
    private static final ExecutorService DECODER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "REDLINE-Cover-Decoder");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicLong GENERATION = new AtomicLong();
    private static volatile Path requested;
    private static volatile Identifier textureId;
    private static volatile boolean loading;

    private MusicArtwork() {}

    static void request(Path path) {
        if (path == null) {
            if (requested == null && textureId == null) return;
            requested = null;
            long generation = GENERATION.incrementAndGet();
            Minecraft.getInstance().execute(() -> {
                if (GENERATION.get() != generation) return;
                Identifier old = textureId;
                textureId = null;
                if (old != null) Minecraft.getInstance().getTextureManager().release(old);
            });
            return;
        }
        if (path.equals(requested) || loading) return;
        requested = path;
        loading = true;
        long generation = GENERATION.incrementAndGet();
        DECODER.execute(() -> {
            NativeImage image = null;
            try {
                if (!Files.isRegularFile(path) || Files.size(path) > 2L * 1024L * 1024L) {
                    loading = false;
                    return;
                }
                try (InputStream input = Files.newInputStream(path)) {
                    image = NativeImage.read(input);
                }
                NativeImage decoded = image;
                image = null;
                Minecraft.getInstance().execute(() -> {
                    try {
                        if (GENERATION.get() != generation || !path.equals(requested)) {
                            decoded.close();
                            return;
                        }
                        Minecraft client = Minecraft.getInstance();
                        String textureName = "redline_music_cover_" + generation;
                        DynamicTexture texture = new DynamicTexture(() -> textureName, decoded);
                        Identifier newId = client.getTextureManager().register(textureName, texture);
                        Identifier old = textureId;
                        textureId = newId;
                        if (old != null && !old.equals(newId)) client.getTextureManager().release(old);
                    } catch (RuntimeException error) {
                        decoded.close();
                    } finally {
                        loading = false;
                    }
                });
            } catch (Exception ignored) {
                if (image != null) image.close();
                loading = false;
            }
        });
    }

    static void draw(net.minecraft.client.gui.GuiGraphics graphics, int x, int y, int size) {
        Identifier id = textureId;
        if (id == null) return;
        graphics.blit(RenderPipelines.GUI_TEXTURED, id, x, y,
                0.0f, 0.0f, size, size, size, size, 0xFFFFFFFF);
    }
}
