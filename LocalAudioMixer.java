package com.redline.visuals.music;

import com.redline.visuals.RedlineClient;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-client Java Sound player. MP3/OGG/FLAC providers are shaded into the mod by Loom.
 * Decoding and crossfade scheduling run off the Minecraft render thread.
 */
public final class LocalAudioMixer {
    private static final Object LOCK = new Object();
    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor(r -> daemon(r, "REDLINE-Audio-Decoder"));
    private static final ScheduledExecutorService FADER = Executors.newSingleThreadScheduledExecutor(r -> daemon(r, "REDLINE-Audio-Crossfade"));
    private static final AtomicLong PLAY_TOKEN = new AtomicLong();

    private static volatile Clip active;
    private static volatile Clip fadingOut;
    private static volatile float volume = 0.75f;
    private static volatile String status = "Audio idle";
    private static ScheduledFuture<?> fadeTask;

    private LocalAudioMixer() {}

    private static Thread daemon(Runnable runnable, String name) {
        Thread thread = new Thread(runnable, name);
        thread.setDaemon(true);
        return thread;
    }

    public static void play(Path file, float requestedVolume, int crossfadeMillis) {
        if (file == null || !Files.isRegularFile(file)) {
            status = "Track file not found";
            return;
        }
        volume = clamp(requestedVolume, 0.0f, 1.0f);
        long token = PLAY_TOKEN.incrementAndGet();
        status = "Decoding " + file.getFileName();
        LOADER.execute(() -> {
            Clip next = null;
            try {
                next = decode(file);
                if (token != PLAY_TOKEN.get()) {
                    close(next);
                    return;
                }
                transitionTo(next, Math.max(0, Math.min(8000, crossfadeMillis)));
                status = "Playing locally";
            } catch (Exception exception) {
                close(next);
                status = "Audio decode failed: " + exception.getClass().getSimpleName();
                RedlineClient.LOGGER.warn("Could not decode local audio file {}", file, exception);
            }
        });
    }

    private static Clip decode(Path file) throws Exception {
        if (Files.size(file) > 96L * 1024L * 1024L) {
            throw new IOException("Track file exceeds the 96 MiB safety limit");
        }
        try (AudioInputStream source = AudioSystem.getAudioInputStream(file.toFile())) {
            AudioFormat original = source.getFormat();
            float sampleRate = original.getSampleRate() > 0 ? original.getSampleRate() : 44100.0f;
            int channels = Math.max(1, Math.min(2, original.getChannels()));
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                    sampleRate, 16, channels, channels * 2, sampleRate, false);
            AudioInputStream decoded;
            if (AudioSystem.isConversionSupported(pcm, original)) {
                decoded = AudioSystem.getAudioInputStream(pcm, source);
            } else if (original.getEncoding().equals(AudioFormat.Encoding.PCM_SIGNED)
                    && original.getSampleSizeInBits() == 16 && !original.isBigEndian()) {
                decoded = source;
            } else {
                throw new UnsupportedAudioFileException("No PCM conversion provider for " + original);
            }
            try (decoded) {
                long frameLength = decoded.getFrameLength();
                if (frameLength > 0) {
                    long decodedBytes = frameLength * Math.max(1, decoded.getFormat().getFrameSize());
                    if (decodedBytes > 256L * 1024L * 1024L) {
                        throw new IOException("Decoded audio exceeds the 256 MiB memory limit");
                    }
                }
                Clip clip = AudioSystem.getClip();
                clip.open(decoded);
                return clip;
            }
        }
    }

    private static void transitionTo(Clip next, int fadeMillis) {
        synchronized (LOCK) {
            cancelFade();
            Clip previous = active;
            Clip olderFade = fadingOut;
            if (olderFade != null && olderFade != previous) close(olderFade);
            fadingOut = null;
            active = next;
            fadingOut = previous;
            next.setFramePosition(0);
            if (previous == null || !previous.isOpen() || fadeMillis <= 0) {
                close(previous);
                fadingOut = null;
                setGain(next, volume);
                next.start();
                return;
            }

            setGain(previous, volume);
            setGain(next, 0.001f);
            next.start();
            final long started = System.nanoTime();
            fadeTask = FADER.scheduleAtFixedRate(() -> {
                double seconds = (System.nanoTime() - started) / 1_000_000_000.0;
                float amount = (float) Math.max(0.0, Math.min(1.0, seconds / (fadeMillis / 1000.0)));
                synchronized (LOCK) {
                    if (active != next || !next.isOpen()) {
                        close(previous);
                        if (fadingOut == previous) fadingOut = null;
                        cancelFade();
                        return;
                    }
                    setGain(previous, volume * (1.0f - amount));
                    setGain(next, volume * amount);
                    if (amount >= 1.0f) {
                        close(previous);
                        if (fadingOut == previous) fadingOut = null;
                        cancelFade();
                    }
                }
            }, 0, 20, TimeUnit.MILLISECONDS);
        }
    }

    private static void cancelFade() {
        if (fadeTask != null) {
            fadeTask.cancel(false);
            fadeTask = null;
        }
    }

    public static boolean toggle() {
        Clip clip = active;
        if (clip == null || !clip.isOpen()) return false;
        if (clip.isRunning()) clip.stop(); else clip.start();
        return true;
    }

    public static boolean isActive() {
        Clip clip = active;
        return clip != null && clip.isOpen();
    }

    public static boolean isPlaying() {
        Clip clip = active;
        return clip != null && clip.isOpen() && clip.isRunning();
    }

    public static void setVolume(float value) {
        volume = clamp(value, 0.0f, 1.0f);
        synchronized (LOCK) {
            setGain(active, volume);
            if (fadingOut != null && fadingOut.isOpen()) setGain(fadingOut, volume);
        }
    }

    public static float volume() { return volume; }
    public static String status() { return status; }

    public static double progress() {
        Clip clip = active;
        if (clip == null || !clip.isOpen() || clip.getMicrosecondLength() <= 0) return 0.0;
        return Math.max(0.0, Math.min(1.0, (double) clip.getMicrosecondPosition() / clip.getMicrosecondLength()));
    }

    public static long positionMicros() {
        Clip clip = active;
        return clip == null || !clip.isOpen() ? 0L : clip.getMicrosecondPosition();
    }

    public static long durationMicros() {
        Clip clip = active;
        return clip == null || !clip.isOpen() ? 0L : clip.getMicrosecondLength();
    }

    public static void seek(double fraction) {
        Clip clip = active;
        if (clip == null || !clip.isOpen()) return;
        double p = Math.max(0.0, Math.min(1.0, fraction));
        clip.setMicrosecondPosition((long) (clip.getMicrosecondLength() * p));
    }

    public static void close() {
        PLAY_TOKEN.incrementAndGet();
        synchronized (LOCK) {
            cancelFade();
            close(fadingOut);
            close(active);
            fadingOut = null;
            active = null;
        }
        status = "Audio stopped";
    }

    private static void close(Clip clip) {
        if (clip == null) return;
        try {
            clip.stop();
            clip.close();
        } catch (RuntimeException ignored) {
        }
    }

    private static void setGain(Clip clip, float linear) {
        if (clip == null || !clip.isOpen()) return;
        try {
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float db = linear <= 0.001f ? gain.getMinimum() : (float) (20.0 * Math.log10(linear));
                gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
            }
        } catch (IllegalArgumentException ignored) {
            // Some Java Sound devices expose no writable output gain control.
        }
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
