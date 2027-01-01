package com.redline.visuals.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.redline.visuals.RedlineClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** JSON-backed client settings. The API key is stored locally in this file. */
public final class RedlineConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("redline-visuals.json");
    private static Data data = new Data();

    private RedlineConfig() {}

    public static Data get() {
        return data;
    }

    public static void load() {
        if (!Files.isRegularFile(FILE)) {
            save();
            return;
        }
        try (Reader reader = Files.newBufferedReader(FILE)) {
            Data loaded = GSON.fromJson(reader, Data.class);
            data = loaded == null ? new Data() : loaded;
            data.sanitize();
        } catch (Exception exception) {
            RedlineClient.LOGGER.error("Could not read REDLINE config; defaults will be used", exception);
            data = new Data();
        }
    }

    public static synchronized void save() {
        Path temp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(temp)) {
                GSON.toJson(data, writer);
            }
            try {
                Files.move(temp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception ignored) {
                Files.move(temp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception exception) {
            RedlineClient.LOGGER.error("Could not save REDLINE config", exception);
        }
    }

    /** Save the current configuration as a named local profile. */
    public static synchronized boolean saveProfile(String name) {
        Path profile = profilePath(name);
        if (profile == null) return false;
        try {
            Files.createDirectories(profile.getParent());
            Path temp = profile.resolveSibling(profile.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp)) {
                GSON.toJson(data, writer);
            }
            try {
                Files.move(temp, profile, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception ignored) {
                Files.move(temp, profile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (Exception exception) {
            RedlineClient.LOGGER.error("Could not save REDLINE profile {}", name, exception);
            return false;
        }
    }

    /** Load a named local profile and atomically replace the active settings. */
    public static synchronized boolean loadProfile(String name) {
        Path profile = profilePath(name);
        if (profile == null || !Files.isRegularFile(profile)) return false;
        try (Reader reader = Files.newBufferedReader(profile)) {
            Data loaded = GSON.fromJson(reader, Data.class);
            if (loaded == null) return false;
            loaded.sanitize();
            data = loaded;
            save();
            return true;
        } catch (Exception exception) {
            RedlineClient.LOGGER.error("Could not load REDLINE profile {}", name, exception);
            return false;
        }
    }

    private static Path profilePath(String name) {
        if (name == null) return null;
        String safe = name.trim();
        if (!safe.matches("[A-Za-z0-9_-]{1,32}")) return null;
        return FILE.getParent().resolve("profiles").resolve(safe + ".json").normalize();
    }

    public static final class Data {
        // Visuals
        public boolean hitboxes = false;
        public boolean hitboxFill = true;
        public int hitboxColor = 0xFFFF5656;
        public boolean trails = false;
        public int trailColor = 0xFF8A72FF;
        public boolean fullBright = false;
        public boolean chinaHat = false;
        public String cloudMode = "OFF"; // OFF, FAST, VOLUMETRIC (shader asset is experimental)
        public float cloudDensity = 0.55f;
        public float cloudSpeed = 0.18f;
        public float cloudHeight = 180.0f;
        public String cloudPreset = "CREAM_DAY";
        public int cloudCustomColor = 0xFFF3E9D1;
        public boolean customSky = false;
        public boolean customSun = true;
        public boolean customMoon = true;
        public boolean starfield = true;
        public boolean blackHole = false;
        public float blackHoleStrength = 0.65f;
        public float moonPhase = 0.35f;

        // HUD
        public boolean fpsHud = true;
        public boolean coordsHud = true;
        public boolean pingHud = true;
        public int fpsX = 12, fpsY = 12;
        public int coordsX = 12, coordsY = 40;
        public int pingX = 12, pingY = 68;
        public boolean hudEditMode = false;

        // Cosmetics
        public boolean cosmeticsEnabled = true;
        public boolean hatEnabled = true;
        public boolean cosmeticHalo = false;
        public boolean cosmeticOrbit = false;
        public String accessoryStyle = "LUNAR";

        // Viewmodel: client-side first-person hand transforms and swing styles.
        public boolean viewmodelEnabled = false;
        public String leadingHand = "RIGHT";
        public String viewmodelSelectedHand = "MAIN";
        public float mainHandX = 0.0f, mainHandY = 0.0f, mainHandZ = 0.0f;
        public float mainHandRotX = 0.0f, mainHandRotY = 0.0f, mainHandRotZ = 0.0f;
        public float mainHandScale = 1.0f;
        public float offHandX = 0.0f, offHandY = 0.0f, offHandZ = 0.0f;
        public float offHandRotX = 0.0f, offHandRotY = 0.0f, offHandRotZ = 0.0f;
        public float offHandScale = 1.0f;
        public String swingSwordStyle = "VANILLA";
        public String swingAxeStyle = "VANILLA";
        public String swingPickaxeStyle = "VANILLA";
        public String swingBowStyle = "VANILLA";
        public String swingEmptyStyle = "VANILLA";
        public float handSwingSpeed = 1.0f;
        public float handSwingPower = 1.0f;

        // Theme bridge (bound to the existing theme selector; supports liquid-glass)
        public String themeId = "macos-dark";

        // Performance
        public boolean performanceOptimizer = false;
        public boolean autoProfile = true;
        public int volumetricSteps = 48;
        public int cloudBufferScale = 1;
        public boolean autoProfileSky = true;
        public boolean optimizedParticles = true;
        public float smartEntityDistance = 0.72f;

        // Music
        public String aiEndpoint = "";
        public String aiApiKey = "";
        public String musicPlatform = "YouTube Music";
        public boolean aiMoodEnabled = true;
        public String musicDirectory = "redline-music";
        public float musicVolume = 0.75f;
        public int musicCrossfadeMillis = 1800;
        public boolean localAudioEnabled = true;
        public String lastTrack = "";
        public String lastArtist = "";
        public String lastQuery = "";
        public boolean musicIsland = true;

        public void sanitize() {
            cloudDensity = clamp(cloudDensity, 0.05f, 1.0f);
            cloudSpeed = clamp(cloudSpeed, 0.0f, 1.0f);
            cloudHeight = clamp(cloudHeight, 80.0f, 320.0f);
            blackHoleStrength = clamp(blackHoleStrength, 0.0f, 1.0f);
            moonPhase = clamp(moonPhase, 0.0f, 1.0f);
            if (cloudPreset == null) cloudPreset = "CREAM_DAY";
            if (cloudCustomColor == 0) cloudCustomColor = 0xFFF3E9D1;
            if (accessoryStyle == null) accessoryStyle = "LUNAR";
            if (themeId == null || themeId.isBlank()) themeId = "macos-dark";
            smartEntityDistance = clamp(smartEntityDistance, 0.25f, 1.0f);
            leadingHand = "LEFT".equalsIgnoreCase(leadingHand) ? "LEFT" : "RIGHT";
            viewmodelSelectedHand = "OFF".equalsIgnoreCase(viewmodelSelectedHand) ? "OFF" : "MAIN";
            mainHandX = clamp(mainHandX, -1.0f, 1.0f);
            mainHandY = clamp(mainHandY, -1.0f, 1.0f);
            mainHandZ = clamp(mainHandZ, -1.0f, 1.0f);
            offHandX = clamp(offHandX, -1.0f, 1.0f);
            offHandY = clamp(offHandY, -1.0f, 1.0f);
            offHandZ = clamp(offHandZ, -1.0f, 1.0f);
            mainHandRotX = clamp(mainHandRotX, -180.0f, 180.0f);
            mainHandRotY = clamp(mainHandRotY, -180.0f, 180.0f);
            mainHandRotZ = clamp(mainHandRotZ, -180.0f, 180.0f);
            offHandRotX = clamp(offHandRotX, -180.0f, 180.0f);
            offHandRotY = clamp(offHandRotY, -180.0f, 180.0f);
            offHandRotZ = clamp(offHandRotZ, -180.0f, 180.0f);
            mainHandScale = clamp(mainHandScale, 0.3f, 2.0f);
            offHandScale = clamp(offHandScale, 0.3f, 2.0f);
            handSwingSpeed = clamp(handSwingSpeed, 0.1f, 3.0f);
            handSwingPower = clamp(handSwingPower, 0.0f, 3.0f);
            swingSwordStyle = cleanSwing(swingSwordStyle);
            swingAxeStyle = cleanSwing(swingAxeStyle);
            swingPickaxeStyle = cleanSwing(swingPickaxeStyle);
            swingBowStyle = cleanSwing(swingBowStyle);
            swingEmptyStyle = cleanSwing(swingEmptyStyle);
            musicCrossfadeMillis = Math.max(0, Math.min(8000, musicCrossfadeMillis));
            volumetricSteps = Math.max(8, Math.min(128, volumetricSteps));
            cloudBufferScale = Math.max(1, Math.min(4, cloudBufferScale));
            musicVolume = clamp(musicVolume, 0.0f, 1.0f);
            if (cloudMode == null || (!cloudMode.equals("OFF") && !cloudMode.equals("FAST") && !cloudMode.equals("VOLUMETRIC"))) cloudMode = "OFF";
            if (aiEndpoint == null) aiEndpoint = "";
            if (aiApiKey == null) aiApiKey = "";
            if (musicPlatform == null) musicPlatform = "YouTube Music";
            if (musicDirectory == null || musicDirectory.isBlank()) musicDirectory = "redline-music";
        }

        private static String cleanSwing(String style) {
            if (style == null) return "VANILLA";
            return switch (style.toUpperCase(java.util.Locale.ROOT).replace('-', '_').replace(' ', '_')) {
                case "SMOOTH", "SLIDE", "SPIN", "OLD_1_7", "PUNCH" -> style.toUpperCase(java.util.Locale.ROOT).replace('-', '_').replace(' ', '_');
                default -> "VANILLA";
            };
        }

        private static float clamp(float value, float min, float max) {
            return Math.max(min, Math.min(max, value));
        }
    }
}
