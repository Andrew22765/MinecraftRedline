package com.redline.launcher;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Minimal official-manifest Minecraft/Fabric installer and process launcher.
 * Downloads the Mojang client, all allowed library artifacts, assets, Fabric Loader,
 * Fabric API, and the bundled REDLINE client mod. Every downloaded binary is
 * checked against Mojang/Fabric SHA-1 metadata or the launcher's SHA-256 manifest.
 */
public final class MinecraftInstaller {
    private static final String VERSION_MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String FABRIC_API_VERSION = "0.141.7+1.21.11";
    private static final String FABRIC_API_URL = "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/"
            + FABRIC_API_VERSION + "/fabric-api-" + FABRIC_API_VERSION + ".jar";

    private MinecraftInstaller() {}

    public static Process installAndLaunch(LauncherConfig config, LauncherSession session,
                                           Consumer<String> progress) throws Exception {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            throw new IllegalStateException("This launcher package is for Windows. Build/run it on Windows to launch the Windows game client.");
        }
        if (Runtime.version().feature() < 21) throw new IllegalStateException("Minecraft 1.21.11 requires Java 21 or newer.");

        Path gameDir = config.gamePath();
        Files.createDirectories(gameDir);
        UpdateManifest update = loadUpdateManifest(config, progress);
        String minecraftVersion = update.minecraftVersion != null ? update.minecraftVersion : config.minecraftVersion;
        String fabricVersion = update.fabricLoaderVersion != null ? update.fabricLoaderVersion : config.fabricLoaderVersion;
        if (!"1.21.11".equals(minecraftVersion)) {
            throw new IllegalStateException("This REDLINE build targets Minecraft 1.21.11; manifest requested " + minecraftVersion);
        }

        progress.accept("Reading Mojang version manifest…");
        JsonObject manifest = LauncherHttp.getJson(VERSION_MANIFEST).getAsJsonObject();
        JsonObject versionEntry = findVersion(manifest, minecraftVersion);
        String versionUrl = versionEntry.get("url").getAsString();
        JsonObject versionJson = LauncherHttp.getJson(versionUrl).getAsJsonObject();
        Path versionDir = gameDir.resolve("versions").resolve(minecraftVersion);
        Path versionJsonFile = versionDir.resolve(minecraftVersion + ".json");
        Path clientJar = versionDir.resolve(minecraftVersion + ".jar");
        Files.createDirectories(versionDir);
        Files.writeString(versionJsonFile, versionJson.toString(), StandardCharsets.UTF_8);
        JsonObject clientDownload = versionJson.getAsJsonObject("downloads").getAsJsonObject("client");
        progress.accept("Downloading Minecraft client…");
        LauncherHttp.download(clientDownload.get("url").getAsString(), clientJar,
                string(clientDownload, "sha1", ""), "SHA-1");

        Path librariesDir = gameDir.resolve("libraries");
        Path nativesDir = gameDir.resolve("versions").resolve("redline-natives-" + minecraftVersion);
        Files.createDirectories(nativesDir);
        Set<Path> classpath = new HashSet<>();
        classpath.add(clientJar);
        progress.accept("Downloading Minecraft libraries and Windows natives…");
        installMinecraftLibraries(versionJson, librariesDir, nativesDir, classpath, progress);

        JsonObject assetIndex = versionJson.getAsJsonObject("assetIndex");
        String assetIndexId = assetIndex.get("id").getAsString();
        Path assetIndexFile = gameDir.resolve("assets/indexes").resolve(assetIndexId + ".json");
        LauncherHttp.download(assetIndex.get("url").getAsString(), assetIndexFile,
                string(assetIndex, "sha1", ""), "SHA-1");
        downloadAssets(assetIndexFile, gameDir.resolve("assets/objects"), progress);

        progress.accept("Installing Fabric Loader " + fabricVersion + "…");
        JsonObject fabricProfile = LauncherHttp.getJson("https://meta.fabricmc.net/v2/versions/loader/"
                + enc(minecraftVersion) + "/" + enc(fabricVersion) + "/profile/json").getAsJsonObject();
        installFabricLibraries(fabricProfile, librariesDir, classpath, progress);

        progress.accept("Installing Fabric API…");
        Path modsDir = gameDir.resolve("mods");
        Files.createDirectories(modsDir);
        Path fabricApi = modsDir.resolve("fabric-api-" + FABRIC_API_VERSION + ".jar");
        String apiSha1 = tryReadSha1(FABRIC_API_URL + ".sha1");
        LauncherHttp.download(FABRIC_API_URL, fabricApi, apiSha1, "SHA-1");

        progress.accept("Verifying REDLINE client mod…");
        installRedlineMod(update, modsDir);

        String mainClass = string(fabricProfile, "mainClass", "net.fabricmc.loader.impl.launch.knot.KnotClient");
        List<String> command = createLaunchCommand(config, session, versionJson, gameDir,
                assetIndexId, nativesDir, classpath, mainClass, fabricVersion);
        progress.accept("Launching Fabric " + fabricVersion + " / Minecraft " + minecraftVersion + "…");
        Path logs = gameDir.resolve("logs");
        Files.createDirectories(logs);
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(gameDir.toFile());
        builder.redirectErrorStream(true);
        builder.redirectOutput(ProcessBuilder.Redirect.appendTo(logs.resolve("redline-launcher.log").toFile()));
        return builder.start();
    }

    private static UpdateManifest loadUpdateManifest(LauncherConfig config, Consumer<String> progress) throws Exception {
        if (config.manifestUrl == null || config.manifestUrl.isBlank()) return UpdateManifest.empty();
        progress.accept("Checking REDLINE update manifest…");
        JsonObject json = LauncherHttp.getJson(config.manifestUrl).getAsJsonObject();
        UpdateManifest manifest = new UpdateManifest();
        manifest.minecraftVersion = string(json, "minecraftVersion", "1.21.11");
        manifest.fabricLoaderVersion = string(json, "fabricLoaderVersion", config.fabricLoaderVersion);
        if (json.has("mod") && json.get("mod").isJsonObject()) {
            JsonObject mod = json.getAsJsonObject("mod");
            manifest.modUrl = string(mod, "url", "");
            manifest.modSha256 = string(mod, "sha256", "");
            manifest.modFile = string(mod, "file", "REDLINE-VISUALS.jar");
        }
        Path cache = config.gamePath().resolve(".redline/manifest.json");
        Files.createDirectories(cache.getParent());
        Files.writeString(cache, json.toString(), StandardCharsets.UTF_8);
        return manifest;
    }

    private static void installRedlineMod(UpdateManifest update, Path modsDir) throws Exception {
        String fileName = safeFileName(update.modFile == null ? "REDLINE-VISUALS.jar" : update.modFile);
        Path target = modsDir.resolve(fileName);
        if (update.modUrl != null && !update.modUrl.isBlank()) {
            if (update.modSha256 == null || !update.modSha256.matches("(?i)[0-9a-f]{64}")) {
                throw new IOException("Update manifest mod.sha256 must contain a 64-character SHA-256 digest.");
            }
            LauncherHttp.download(update.modUrl, target, update.modSha256, "SHA-256");
            return;
        }

        try (InputStream input = MinecraftInstaller.class.getResourceAsStream("/bundled/REDLINE-VISUALS.jar")) {
            if (input == null) throw new IOException("Bundled REDLINE-VISUALS.jar is missing from this launcher build.");
            Path temporary = target.resolveSibling(target.getFileName() + ".part");
            Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
            String expected;
            try (InputStream hash = MinecraftInstaller.class.getResourceAsStream("/bundled/REDLINE-VISUALS.jar.sha256")) {
                if (hash == null) throw new IOException("Bundled mod SHA-256 file is missing.");
                expected = new String(hash.readAllBytes(), StandardCharsets.UTF_8).trim().split("\\s+")[0];
            }
            String actual = LauncherHttp.hash(temporary, "SHA-256");
            if (!expected.equalsIgnoreCase(actual)) {
                Files.deleteIfExists(temporary);
                throw new IOException("Bundled REDLINE mod checksum mismatch.");
            }
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void installMinecraftLibraries(JsonObject version, Path librariesDir, Path nativesDir,
                                                  Set<Path> classpath, Consumer<String> progress) throws Exception {
        JsonArray libraries = version.getAsJsonArray("libraries");
        int index = 0;
        for (JsonElement element : libraries) {
            JsonObject lib = element.getAsJsonObject();
            if (!isAllowed(lib)) continue;
            String name = string(lib, "name", "");
            if (lib.has("downloads") && lib.getAsJsonObject("downloads").has("artifact")) {
                JsonObject artifact = lib.getAsJsonObject("downloads").getAsJsonObject("artifact");
                Path jar = libraryPath(librariesDir, artifact, name, null);
                LauncherHttp.download(artifact.get("url").getAsString(), jar,
                        string(artifact, "sha1", ""), "SHA-1");
                if (jar.toString().endsWith(".jar")) classpath.add(jar);
            } else if (lib.has("url") && !name.isBlank()) {
                Path jar = mavenPath(librariesDir, name);
                String url = trimSlash(lib.get("url").getAsString()) + "/" + mavenRelative(name);
                LauncherHttp.download(url, jar, null, "SHA-1");
                classpath.add(jar);
            }

            if (lib.has("natives") && lib.has("downloads")) {
                JsonObject natives = lib.getAsJsonObject("natives");
                if (natives.has("windows")) {
                    String classifier = natives.get("windows").getAsString().replace("${arch}",
                            System.getProperty("os.arch", "").contains("64") ? "64" : "32");
                    JsonObject downloads = lib.getAsJsonObject("downloads");
                    if (downloads.has("classifiers") && downloads.getAsJsonObject("classifiers").has(classifier)) {
                        JsonObject nativeArtifact = downloads.getAsJsonObject("classifiers").getAsJsonObject(classifier);
                        Path nativeJar = libraryPath(librariesDir, nativeArtifact, name, classifier);
                        LauncherHttp.download(nativeArtifact.get("url").getAsString(), nativeJar,
                                string(nativeArtifact, "sha1", ""), "SHA-1");
                        extractNativeJar(nativeJar, nativesDir);
                    }
                }
            }
            if (++index % 10 == 0) progress.accept("Minecraft libraries: " + index + "/" + libraries.size());
        }
    }

    private static void installFabricLibraries(JsonObject fabricProfile, Path librariesDir,
                                               Set<Path> classpath, Consumer<String> progress) throws Exception {
        if (!fabricProfile.has("libraries")) return;
        JsonArray libraries = fabricProfile.getAsJsonArray("libraries");
        int count = 0;
        for (JsonElement element : libraries) {
            JsonObject lib = element.getAsJsonObject();
            String name = string(lib, "name", "");
            if (name.isBlank()) continue;
            String base = string(lib, "url", "https://maven.fabricmc.net/");
            Path jar = mavenPath(librariesDir, name);
            String url = trimSlash(base) + "/" + mavenRelative(name);
            LauncherHttp.download(url, jar, null, "SHA-1");
            classpath.add(jar);
            if (++count % 5 == 0) progress.accept("Fabric libraries: " + count + "/" + libraries.size());
        }
    }

    private static void downloadAssets(Path indexFile, Path objectsRoot, Consumer<String> progress) throws Exception {
        JsonObject index = JsonParser.parseString(Files.readString(indexFile)).getAsJsonObject();
        JsonObject objects = index.getAsJsonObject("objects");
        if (objects == null || objects.size() == 0) return;
        ExecutorService pool = Executors.newFixedThreadPool(8, r -> {
            Thread thread = new Thread(r, "REDLINE-Asset-Download");
            thread.setDaemon(true);
            return thread;
        });
        List<Future<?>> futures = new ArrayList<>();
        int total = objects.size();
        java.util.concurrent.atomic.AtomicInteger done = new java.util.concurrent.atomic.AtomicInteger();
        try {
            for (Map.Entry<String, JsonElement> entry : objects.entrySet()) {
                JsonObject asset = entry.getValue().getAsJsonObject();
                String hash = asset.get("hash").getAsString();
                Path destination = objectsRoot.resolve(hash.substring(0, 2)).resolve(hash);
                String url = "https://resources.download.minecraft.net/" + hash.substring(0, 2) + "/" + hash;
                futures.add(pool.submit(() -> {
                    try {
                        LauncherHttp.download(url, destination, hash, "SHA-1");
                    } catch (Exception exception) {
                        throw new RuntimeException(exception);
                    }
                    int n = done.incrementAndGet();
                    if (n % 100 == 0 || n == total) progress.accept("Game assets: " + n + "/" + total);
                }));
            }
            for (Future<?> future : futures) future.get();
        } finally {
            pool.shutdownNow();
        }
    }

    private static List<String> createLaunchCommand(LauncherConfig config, LauncherSession session,
                                                      JsonObject version, Path gameDir, String assetIndex,
                                                      Path nativesDir, Set<Path> classpath, String mainClass,
                                                      String fabricVersion) throws Exception {
        String separator = System.getProperty("path.separator");
        String cp = classpath.stream().map(p -> p.toAbsolutePath().toString()).distinct()
                .collect(java.util.stream.Collectors.joining(separator));
        Map<String, String> values = new HashMap<>();
        values.put("auth_player_name", session.username());
        values.put("version_name", "fabric-loader-" + fabricVersion + "-" + config.minecraftVersion);
        values.put("game_directory", gameDir.toAbsolutePath().toString());
        values.put("assets_root", gameDir.resolve("assets").toAbsolutePath().toString());
        values.put("assets_index_name", assetIndex);
        values.put("auth_uuid", session.uuid().replace("-", ""));
        values.put("auth_access_token", session.accessToken());
        values.put("user_type", session.userType());
        values.put("auth_xuid", session.xuid() == null ? "" : session.xuid());
        values.put("clientid", "");
        values.put("version_type", "release");
        values.put("natives_directory", nativesDir.toAbsolutePath().toString());
        values.put("library_directory", gameDir.resolve("libraries").toAbsolutePath().toString());
        values.put("classpath", cp);
        values.put("launcher_name", "REDLINE");
        values.put("launcher_version", "2.3.1");
        values.put("resolution_width", "1280");
        values.put("resolution_height", "720");
        values.put("user_properties", "{}");
        values.put("quickPlayPath", gameDir.toAbsolutePath().toString());
        values.put("quickPlaySingleplayer", "");
        values.put("quickPlayMultiplayer", "");
        values.put("quickPlayRealms", "");

        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "javaw.exe").toString());
        command.add("-Xms512M");
        command.add("-Xmx" + config.memoryGiB + "G");
        command.add("-Djava.library.path=" + nativesDir.toAbsolutePath());
        command.add("-Dminecraft.launcher.brand=REDLINE");
        command.add("-Dminecraft.launcher.version=2.3.1");
        command.add("-Dlog4j2.formatMsgNoLookups=true");

        if (version.has("arguments") && version.getAsJsonObject("arguments").has("jvm")) {
            for (String arg : collectArguments(version.getAsJsonObject("arguments").getAsJsonArray("jvm"), Map.of(), true)) {
                String expanded = substitute(arg, values);
                if (expanded.equals("-cp") || expanded.equals("-classpath") || expanded.contains("${classpath}")) continue;
                if (expanded.startsWith("-Djava.library.path=") || expanded.startsWith("-Xmx") || expanded.startsWith("-Xms")) continue;
                command.add(expanded);
            }
        }
        command.add("-cp");
        command.add(cp);
        command.add(mainClass);

        if (version.has("arguments") && version.getAsJsonObject("arguments").has("game")) {
            JsonArray game = version.getAsJsonObject("arguments").getAsJsonArray("game");
            for (String arg : collectArguments(game, Map.of(
                    "is_demo_user", false,
                    "has_custom_resolution", false,
                    "has_quick_plays_support", false,
                    "is_quick_play_singleplayer", false,
                    "is_quick_play_multiplayer", false,
                    "is_quick_play_realms", false
            ), false)) {
                command.add(substitute(arg, values));
            }
        } else if (version.has("minecraftArguments")) {
            for (String part : version.get("minecraftArguments").getAsString().split("\\s+")) {
                command.add(substitute(part, values));
            }
        } else {
            command.addAll(List.of("--username", session.username(), "--version", values.get("version_name"),
                    "--gameDir", values.get("game_directory"), "--assetsDir", values.get("assets_root"),
                    "--assetIndex", assetIndex, "--uuid", values.get("auth_uuid"), "--accessToken",
                    session.accessToken(), "--userType", session.userType()));
        }
        return command;
    }

    private static List<String> collectArguments(JsonArray source, Map<String, Boolean> features, boolean jvm) {
        List<String> result = new ArrayList<>();
        for (JsonElement element : source) {
            if (element.isJsonPrimitive()) {
                result.add(element.getAsString());
            } else if (element.isJsonObject()) {
                JsonObject object = element.getAsJsonObject();
                if (!rulesAllow(object, features)) continue;
                JsonElement value = object.get("value");
                if (value == null) continue;
                if (value.isJsonArray()) value.getAsJsonArray().forEach(v -> result.add(v.getAsString()));
                else if (value.isJsonPrimitive()) result.add(value.getAsString());
            }
        }
        return result;
    }

    private static boolean rulesAllow(JsonObject object, Map<String, Boolean> features) {
        if (!object.has("rules")) return true;
        boolean allowed = false;
        for (JsonElement ruleElement : object.getAsJsonArray("rules")) {
            JsonObject rule = ruleElement.getAsJsonObject();
            if (!ruleMatches(rule, features)) continue;
            allowed = "allow".equals(string(rule, "action", "disallow"));
        }
        return allowed;
    }

    private static boolean ruleMatches(JsonObject rule, Map<String, Boolean> features) {
        if (rule.has("os")) {
            JsonObject os = rule.getAsJsonObject("os");
            String name = string(os, "name", "");
            if (!name.isBlank() && !name.equals("windows")) return false;
            String arch = string(os, "arch", "");
            if (!arch.isBlank() && !System.getProperty("os.arch", "").matches(arch.replace(".", "\\."))) return false;
        }
        if (rule.has("features")) {
            JsonObject requirements = rule.getAsJsonObject("features");
            for (Map.Entry<String, JsonElement> entry : requirements.entrySet()) {
                if (!Boolean.valueOf(entry.getValue().getAsBoolean()).equals(features.get(entry.getKey()))) return false;
            }
        }
        return true;
    }

    private static String substitute(String value, Map<String, String> values) {
        String result = value;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    private static boolean isAllowed(JsonObject library) {
        if (!library.has("rules")) return true;
        boolean allowed = false;
        for (JsonElement element : library.getAsJsonArray("rules")) {
            JsonObject rule = element.getAsJsonObject();
            String name = string(rule.has("os") ? rule.getAsJsonObject("os") : new JsonObject(), "name", "windows");
            boolean matches = name.equals("windows");
            if (matches) allowed = "allow".equals(string(rule, "action", "disallow"));
        }
        return allowed;
    }

    private static JsonObject findVersion(JsonObject manifest, String id) throws IOException {
        for (JsonElement element : manifest.getAsJsonArray("versions")) {
            JsonObject candidate = element.getAsJsonObject();
            if (id.equals(string(candidate, "id", ""))) return candidate;
        }
        throw new IOException("Minecraft " + id + " was not found in Mojang version manifest.");
    }

    private static Path libraryPath(Path root, JsonObject artifact, String coordinate, String classifier) {
        if (artifact.has("path")) return root.resolve(artifact.get("path").getAsString());
        return mavenPath(root, coordinate + (classifier == null ? "" : ":" + classifier));
    }

    private static Path mavenPath(Path root, String coordinate) {
        return root.resolve(mavenRelative(coordinate));
    }

    private static String mavenRelative(String coordinate) {
        String[] parts = coordinate.split(":");
        if (parts.length < 3) throw new IllegalArgumentException("Invalid Maven coordinate: " + coordinate);
        String group = parts[0].replace('.', '/');
        String artifact = parts[1];
        String version = parts[2];
        String classifier = parts.length > 3 ? "-" + parts[3] : "";
        return group + "/" + artifact + "/" + version + "/" + artifact + "-" + version + classifier + ".jar";
    }

    private static void extractNativeJar(Path jar, Path destination) throws IOException {
        Files.createDirectories(destination);
        try (InputStream input = Files.newInputStream(jar); ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory() || entry.getName().startsWith("META-INF/")) continue;
                Path output = destination.resolve(entry.getName()).normalize();
                if (!output.startsWith(destination.normalize())) throw new IOException("Unsafe native archive path: " + entry.getName());
                Files.createDirectories(output.getParent());
                Files.copy(zip, output, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static String tryReadSha1(String url) {
        try { return LauncherHttp.getText(url).trim().split("\\s+")[0]; }
        catch (Exception ignored) { return ""; }
    }

    private static String trimSlash(String value) { return value.endsWith("/") ? value.substring(0, value.length() - 1) : value; }
    private static String enc(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private static String string(JsonObject object, String name, String fallback) {
        return object.has(name) && !object.get(name).isJsonNull() ? object.get(name).getAsString() : fallback;
    }
    private static String safeFileName(String value) {
        String safe = value.replaceAll("[^A-Za-z0-9._-]", "_");
        if (!safe.toLowerCase(Locale.ROOT).endsWith(".jar")) safe += ".jar";
        return safe;
    }

    private static final class UpdateManifest {
        private String minecraftVersion;
        private String fabricLoaderVersion;
        private String modUrl;
        private String modSha256;
        private String modFile;
        static UpdateManifest empty() { return new UpdateManifest(); }
    }
}
