package com.redline.launcher;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

final class LauncherHttp {
    static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private LauncherHttp() {}

    static String getText(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(45)).header("User-Agent", "REDLINE-Launcher/2.2")
                .GET().build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("HTTP " + response.statusCode() + " for " + url);
        }
        return response.body();
    }

    static JsonElement getJson(String url) throws IOException, InterruptedException {
        return JsonParser.parseString(getText(url));
    }

    static void download(String url, Path destination, String expectedHash, String algorithm)
            throws IOException, InterruptedException {
        if (Files.isRegularFile(destination) && (expectedHash == null || expectedHash.isBlank()
                || expectedHash.equalsIgnoreCase(hash(destination, algorithm)))) return;

        Files.createDirectories(destination.getParent());
        Path temporary = destination.resolveSibling(destination.getFileName() + ".part");
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMinutes(5)).header("User-Agent", "REDLINE-Launcher/2.2")
                .GET().build();
        HttpResponse<InputStream> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            try (InputStream ignored = response.body()) { }
            throw new IOException("HTTP " + response.statusCode() + " downloading " + url);
        }
        try (InputStream input = response.body()) {
            Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception exception) {
            Files.deleteIfExists(temporary);
            throw exception;
        }
        if (expectedHash != null && !expectedHash.isBlank()
                && !expectedHash.equalsIgnoreCase(hash(temporary, algorithm))) {
            Files.deleteIfExists(temporary);
            throw new IOException("Checksum mismatch: " + destination.getFileName());
        }
        Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
    }

    static String hash(Path file, String algorithm) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalArgumentException("Unsupported hash: " + algorithm, exception);
        }
    }
}
