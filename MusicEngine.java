package com.redline.visuals.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.redline.visuals.RedlineClient;
import com.redline.visuals.config.RedlineConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

/**
 * Local music catalogue, asynchronous AI mood selection, local Java Sound playback,
 * and best-effort OS media-key control for external player sessions.
 */
public final class MusicEngine {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8)).build();
    private static final List<Track> CATALOG = new ArrayList<>();
    private static final List<Track> QUEUE = new ArrayList<>();
    private static final AtomicBoolean REQUEST_BUSY = new AtomicBoolean(false);
    private static volatile String currentTitle = "";
    private static volatile String currentArtist = "";
    private static volatile String status = "Ready";
    private static volatile long trackChangedAt;
    private static volatile Path currentCover;
    private static int queueIndex = -1;

    private MusicEngine() {}

    public static void initialize() {
        CompletableFuture.runAsync(MusicEngine::scanLocalLibrary);
    }

    public static String nowPlayingTitle() { return currentTitle; }
    public static String nowPlayingArtist() { return currentArtist; }
    public static long lastTrackChange() { return trackChangedAt; }
    public static Path currentCover() { return currentCover; }
    public static String status() { return status; }
    public static synchronized List<Track> catalogueSnapshot() { return List.copyOf(CATALOG); }

    public static Path musicDirectory() {
        String folder = RedlineConfig.get().musicDirectory;
        return FabricLoader.getInstance().getConfigDir().resolve(folder).normalize();
    }

    public static void scanLocalLibrary() {
        Path directory = musicDirectory();
        List<Track> found = new ArrayList<>();
        try {
            Files.createDirectories(directory);
            try (Stream<Path> paths = Files.walk(directory, 4)) {
                paths.filter(Files::isRegularFile)
                        .filter(MusicEngine::isSupportedAudio)
                        .forEach(path -> found.add(Track.fromPath(path)));
            }
            found.sort(Comparator.comparing(Track::title, String.CASE_INSENSITIVE_ORDER));
            synchronized (CATALOG) {
                CATALOG.clear();
                CATALOG.addAll(found);
            }
            status = "Library: " + found.size() + " tracks";
            writeCatalogueCache(found);
        } catch (IOException exception) {
            status = "Music folder unavailable";
            RedlineClient.LOGGER.warn("Could not scan local music folder", exception);
        }
    }

    private static boolean isSupportedAudio(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".mp3") || name.endsWith(".ogg") || name.endsWith(".flac")
                || name.endsWith(".wav") || name.endsWith(".m4a");
    }

    private static void writeCatalogueCache(List<Track> tracks) {
        Path cache = FabricLoader.getInstance().getConfigDir().resolve("redline-music-catalog.json");
        try {
            StringBuilder json = new StringBuilder("[\n");
            for (int i = 0; i < tracks.size(); i++) {
                Track track = tracks.get(i);
                json.append("  {\"path\":\"").append(escape(track.path.toString()))
                        .append("\",\"title\":\"").append(escape(track.title))
                        .append("\",\"artist\":\"").append(escape(track.artist))
                        .append("\",\"tags\":\"").append(escape(track.tags))
                        .append("\",\"mood\":\"").append(escape(track.mood))
                        .append("\",\"bpm\":").append(track.bpm).append("}");
                if (i + 1 < tracks.size()) json.append(',');
                json.append('\n');
            }
            json.append("]\n");
            Files.writeString(cache, json, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            RedlineClient.LOGGER.warn("Could not cache local music catalogue", exception);
        }
    }

    public static void requestMood(String description) {
        String clean = description == null ? "" : description.trim();
        if (clean.isBlank()) {
            status = "Enter a music vibe first";
            return;
        }
        RedlineConfig.get().lastQuery = clean;
        RedlineConfig.save();
        if (!REQUEST_BUSY.compareAndSet(false, true)) {
            status = "AI request already running";
            return;
        }

        String endpoint = RedlineConfig.get().aiEndpoint.trim();
        String key = RedlineConfig.get().aiApiKey;
        if (endpoint.isBlank()) {
            REQUEST_BUSY.set(false);
            SearchPlan localPlan = new SearchPlan(clean, "", RedlineConfig.get().musicPlatform, 0, clean);
            CompletableFuture.runAsync(() -> applyPlan(localPlan));
            return;
        }

        status = "AI is analysing the vibe…";
        JsonObject payload = new JsonObject();
        payload.addProperty("task", "music_recommendation");
        payload.addProperty("description", clean);
        payload.addProperty("response_format", "json");

        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(18))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toString()));
            if (key != null && !key.isBlank()) request.header("Authorization", "Bearer " + key);

            HTTP.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString())
                    .orTimeout(20, TimeUnit.SECONDS)
                    .whenComplete((response, error) -> {
                        REQUEST_BUSY.set(false);
                        if (error != null) {
                            status = "AI request failed: " + error.getClass().getSimpleName();
                            return;
                        }
                        if (response.statusCode() < 200 || response.statusCode() >= 300) {
                            status = "AI endpoint returned HTTP " + response.statusCode();
                            return;
                        }
                        try {
                            SearchPlan plan = parsePlan(response.body(), clean);
                            Minecraft.getInstance().execute(() -> applyPlan(plan));
                        } catch (Exception exception) {
                            status = "AI response must contain JSON genre/mood/query";
                            RedlineClient.LOGGER.warn("Could not parse AI music response", exception);
                        }
                    });
        } catch (IllegalArgumentException exception) {
            REQUEST_BUSY.set(false);
            status = "Invalid AI endpoint URL in config";
        }
    }

    private static SearchPlan parsePlan(String body, String original) {
        JsonElement element = JsonParser.parseString(body);
        JsonObject object = element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();

        // OpenAI-compatible endpoints may wrap the JSON in choices[0].message.content.
        if (object.has("choices") && object.get("choices").isJsonArray()) {
            JsonArray choices = object.getAsJsonArray("choices");
            if (!choices.isEmpty()) {
                JsonObject choice = choices.get(0).getAsJsonObject();
                if (choice.has("message")) {
                    JsonObject message = choice.getAsJsonObject("message");
                    if (message.has("content")) {
                        String content = message.get("content").getAsString();
                        int start = content.indexOf('{');
                        int end = content.lastIndexOf('}');
                        if (start >= 0 && end > start) object = JsonParser.parseString(content.substring(start, end + 1)).getAsJsonObject();
                    }
                }
            }
        }
        return new SearchPlan(
                text(object, "genre", ""),
                text(object, "mood", ""),
                text(object, "platform", RedlineConfig.get().musicPlatform),
                integer(object, "tempoBpm", 0),
                text(object, "searchQuery", original)
        );
    }

    private static String text(JsonObject object, String key, String fallback) {
        return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsString() : fallback;
    }

    private static int integer(JsonObject object, String key, int fallback) {
        try { return object.has(key) ? object.get(key).getAsInt() : fallback; }
        catch (RuntimeException ignored) { return fallback; }
    }

    private static void applyPlan(SearchPlan plan) {
        String terms = (plan.genre + " " + plan.mood + " " + plan.query).toLowerCase(Locale.ROOT);
        List<TrackMatch> matches = new ArrayList<>();
        synchronized (CATALOG) {
            for (Track track : CATALOG) {
                String haystack = (track.title + " " + track.artist + " " + track.tags + " " + track.mood
                        + " " + track.path.getFileName()).toLowerCase(Locale.ROOT);
                int score = 0;
                for (String token : terms.split("[^\\p{L}\\p{N}]+")) {
                    if (token.length() > 2 && haystack.contains(token)) score += token.length();
                }
                if (plan.bpm > 0 && track.bpm > 0) score += Math.max(0, 20 - Math.abs(plan.bpm - track.bpm) / 2);
                if (score > 0) matches.add(new TrackMatch(track, score));
            }
        }
        matches.sort(Comparator.comparingInt(TrackMatch::score).reversed());
        if (!matches.isEmpty()) {
            Track best = matches.get(0).track();
            synchronized (QUEUE) {
                QUEUE.clear();
                matches.stream().limit(30).map(TrackMatch::track).forEach(QUEUE::add);
                queueIndex = 0;
                savePlaylist();
            }
            play(best);
            status = "Matched " + matches.size() + " local tracks; queue saved";
        } else {
            String query = plan.query.isBlank() ? terms : plan.query;
            String url = platformSearch(plan.platform, query);
            try {
                if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI.create(url));
                status = "No local match; opened " + plan.platform + " search";
            } catch (Exception exception) {
                status = "Search link: " + url;
            }
        }
        RedlineConfig.get().lastQuery = plan.query;
        RedlineConfig.save();
    }

    private static String platformSearch(String platform, String query) {
        String encoded = java.net.URLEncoder.encode(query, StandardCharsets.UTF_8);
        return switch (platform.toLowerCase(Locale.ROOT)) {
            case "spotify" -> "https://open.spotify.com/search/" + encoded;
            case "apple music" -> "https://music.apple.com/search?term=" + encoded;
            case "яндекс музыка", "yandex music" -> "https://music.yandex.com/search?text=" + encoded;
            case "soundcloud" -> "https://soundcloud.com/search?q=" + encoded;
            default -> "https://music.youtube.com/search?q=" + encoded;
        };
    }

    public static void play(Track track) {
        try {
            currentTitle = track.title;
            currentArtist = track.artist;
            currentCover = track.cover;
            trackChangedAt = System.currentTimeMillis();
            RedlineConfig.get().lastTrack = track.title;
            RedlineConfig.get().lastArtist = track.artist;
            RedlineConfig.save();
            if (RedlineConfig.get().localAudioEnabled) {
                LocalAudioMixer.play(track.path, RedlineConfig.get().musicVolume,
                        RedlineConfig.get().musicCrossfadeMillis);
                status = "Loading local audio";
            } else {
                if (!Desktop.isDesktopSupported()) throw new IOException("Desktop integration unavailable");
                Desktop.getDesktop().open(track.path.toFile());
                status = "Opened in system audio player";
            }
        } catch (Exception exception) {
            status = "Could not start local track";
            RedlineClient.LOGGER.warn("Could not play local track {}", track.path, exception);
        }
    }

    public static void setVolume(float volume) {
        float safe = Math.max(0.0f, Math.min(1.0f, volume));
        RedlineConfig.get().musicVolume = safe;
        LocalAudioMixer.setVolume(safe);
        RedlineConfig.save();
    }

    public static void seek(double fraction) { LocalAudioMixer.seek(fraction); }

    public static void next() {
        synchronized (QUEUE) {
            if (QUEUE.isEmpty()) return;
            queueIndex = (queueIndex + 1) % QUEUE.size();
            play(QUEUE.get(queueIndex));
        }
    }

    public static void previous() {
        synchronized (QUEUE) {
            if (QUEUE.isEmpty()) return;
            queueIndex = (queueIndex - 1 + QUEUE.size()) % QUEUE.size();
            play(QUEUE.get(queueIndex));
        }
    }

    private static void savePlaylist() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("redline-playlist.json");
        try {
            StringBuilder json = new StringBuilder("{\"index\":").append(queueIndex).append(",\"tracks\":[");
            synchronized (QUEUE) {
                for (int i = 0; i < QUEUE.size(); i++) {
                    if (i > 0) json.append(',');
                    json.append('\"').append(escape(QUEUE.get(i).path.toString())).append('\"');
                }
            }
            json.append("]}\n");
            Files.writeString(file, json, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            RedlineClient.LOGGER.warn("Could not save local playlist", exception);
        }
    }

    public static void mediaPlayPause() { sendMediaCommand("play-pause"); }
    public static void mediaNext() { sendMediaCommand("next"); }
    public static void mediaPrevious() { sendMediaCommand("previous"); }

    private static void sendMediaCommand(String action) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("linux")) {
                new ProcessBuilder("playerctl", action).start();
            } else if (os.contains("mac")) {
                String verb = switch (action) { case "next" -> "next track"; case "previous" -> "previous track"; default -> "playpause"; };
                new ProcessBuilder("osascript", "-e", "tell application \"Music\" to " + verb).start();
            } else if (os.contains("win")) {
                int vk = switch (action) { case "next" -> 0xB0; case "previous" -> 0xB1; default -> 0xB3; };
                String script = "Add-Type -Name Native -Namespace Redline -MemberDefinition '[System.Runtime.InteropServices.DllImport(\"user32.dll\")] public static extern void keybd_event(byte bVk, byte bScan, int dwFlags, int dwExtraInfo);';"
                        + "[Redline.Native]::keybd_event(" + vk + ",0,0,0); Start-Sleep -Milliseconds 40; [Redline.Native]::keybd_event(" + vk + ",0,2,0);";
                new ProcessBuilder("powershell", "-NoProfile", "-Command", script).start();
            }
        } catch (IOException exception) {
            status = "Media controls unavailable (playerctl/system player required)";
        }
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }

    public record Track(Path path, String title, String artist, String tags, String mood, int bpm, Path cover) {
        static Track fromPath(Path path) {
            String name = path.getFileName().toString();
            int dot = name.lastIndexOf('.');
            String base = dot > 0 ? name.substring(0, dot) : name;
            String[] parts = base.split("\\s+-\\s+", 2);
            String artist = parts.length == 2 ? parts[0] : "Unknown artist";
            String title = parts.length == 2 ? parts[1] : base;
            String tags = "";
            String mood = "";
            int bpm = 0;
            Path sidecar = path.resolveSibling(base + ".json");
            Path cover = null;
            for (String extension : List.of(".png", ".jpg", ".jpeg")) {
                Path candidate = path.resolveSibling(base + extension);
                if (Files.isRegularFile(candidate)) { cover = candidate; break; }
            }
            if (Files.isRegularFile(sidecar)) {
                try {
                    JsonObject metadata = JsonParser.parseString(Files.readString(sidecar)).getAsJsonObject();
                    artist = text(metadata, "artist", artist);
                    title = text(metadata, "title", title);
                    mood = text(metadata, "mood", "");
                    bpm = integer(metadata, "bpm", 0);
                    if (metadata.has("tags")) {
                        JsonElement tagElement = metadata.get("tags");
                        if (tagElement.isJsonArray()) {
                            List<String> tagList = new ArrayList<>();
                            tagElement.getAsJsonArray().forEach(e -> tagList.add(e.getAsString()));
                            tags = String.join(" ", tagList);
                        } else tags = tagElement.getAsString();
                    }
                } catch (Exception ignored) {
                    // A broken optional sidecar must not break library scanning.
                }
            }
            return new Track(path, title, artist, tags, mood, bpm, cover);
        }
    }

    private record SearchPlan(String genre, String mood, String platform, int bpm, String query) {}
    private record TrackMatch(Track track, int score) {}
}
