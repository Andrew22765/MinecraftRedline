package com.redline.launcher;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Launcher settings. Microsoft refresh/access tokens are deliberately never persisted. */
public final class LauncherConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Path.of(System.getenv().getOrDefault("APPDATA", System.getProperty("user.home")),
            ".redline", "launcher.json");

    public String username = "Player";
    public String gameDirectory = defaultGameDirectory().toString();
    public int memoryGiB = 4;
    public String manifestUrl = "";
    public String microsoftClientId = "";
    public String minecraftVersion = "1.21.11";
    public String fabricLoaderVersion = "0.18.1";

    public static LauncherConfig load() {
        try {
            if (Files.isRegularFile(FILE)) {
                LauncherConfig config = GSON.fromJson(Files.readString(FILE), LauncherConfig.class);
                if (config != null) {
                    config.sanitize();
                    return config;
                }
            }
        } catch (Exception ignored) {
            // Corrupt local config is replaced by defaults, not treated as a fatal launch error.
        }
        LauncherConfig config = new LauncherConfig();
        config.save();
        return config;
    }

    public void save() {
        sanitize();
        Path temporary = FILE.resolveSibling(FILE.getFileName() + ".tmp");
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(temporary, GSON.toJson(this));
            try {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ignored) {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot save launcher config: " + FILE, exception);
        }
    }

    public Path gamePath() { return Path.of(gameDirectory).toAbsolutePath().normalize(); }

    private void sanitize() {
        if (username == null || username.isBlank()) username = "Player";
        username = username.replaceAll("[^A-Za-z0-9_]{1,}", "");
        if (username.length() > 16) username = username.substring(0, 16);
        if (username.isBlank()) username = "Player";
        if (gameDirectory == null || gameDirectory.isBlank()) gameDirectory = defaultGameDirectory().toString();
        memoryGiB = Math.max(2, Math.min(16, memoryGiB));
        if (manifestUrl == null) manifestUrl = "";
        if (microsoftClientId == null) microsoftClientId = "";
        if (minecraftVersion == null || minecraftVersion.isBlank()) minecraftVersion = "1.21.11";
        if (fabricLoaderVersion == null || fabricLoaderVersion.isBlank()) fabricLoaderVersion = "0.18.1";
    }

    public static Path defaultGameDirectory() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            String roaming = System.getenv("APPDATA");
            if (roaming != null && !roaming.isBlank()) return Path.of(roaming, ".minecraft");
        }
        return Path.of(System.getProperty("user.home"), ".minecraft");
    }
}
