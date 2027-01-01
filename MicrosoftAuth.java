package com.redline.launcher;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/** Microsoft device-code OAuth -> Xbox Live -> XSTS -> Minecraft Java profile. */
public final class MicrosoftAuth {
    private static final String TENANT = "consumers";
    private static final String DEVICE_CODE = "https://login.microsoftonline.com/" + TENANT + "/oauth2/v2.0/devicecode";
    private static final String TOKEN = "https://login.microsoftonline.com/" + TENANT + "/oauth2/v2.0/token";

    private MicrosoftAuth() {}

    public static LauncherSession authenticate(String clientId, Consumer<String> progress) throws Exception {
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalArgumentException("Enter your Microsoft Entra application Client ID first.");
        }
        progress.accept("Requesting Microsoft device code…");
        JsonObject device = postForm(DEVICE_CODE, "client_id=" + enc(clientId)
                + "&scope=" + enc("XboxLive.signin offline_access"));
        String deviceCode = required(device, "device_code");
        String userCode = required(device, "user_code");
        String verifyUrl = device.has("verification_uri")
                ? device.get("verification_uri").getAsString() : "https://microsoft.com/devicelogin";
        int expires = device.has("expires_in") ? device.get("expires_in").getAsInt() : 900;
        int interval = device.has("interval") ? Math.max(2, device.get("interval").getAsInt()) : 5;
        progress.accept("Microsoft sign-in: open " + verifyUrl + " and enter code " + userCode);
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI.create(verifyUrl));
        } catch (Exception ignored) {
            // Manual code and URL are already shown in the launcher status.
        }

        String oauthAccessToken = pollToken(clientId, deviceCode, expires, interval, progress);
        progress.accept("Authorizing Xbox Live…");
        JsonObject xboxPayload = new JsonObject();
        JsonObject xboxProps = new JsonObject();
        xboxProps.addProperty("AuthMethod", "RPS");
        xboxProps.addProperty("SiteName", "user.auth.xboxlive.com");
        xboxProps.addProperty("RpsTicket", "d=" + oauthAccessToken);
        xboxPayload.add("Properties", xboxProps);
        xboxPayload.addProperty("RelyingParty", "http://auth.xboxlive.com");
        xboxPayload.addProperty("TokenType", "JWT");
        JsonObject xbox = postJson("https://user.auth.xboxlive.com/user/authenticate", xboxPayload);
        String xboxToken = required(xbox, "Token");

        progress.accept("Authorizing Xbox security token…");
        JsonObject xstsPayload = new JsonObject();
        JsonObject xstsProps = new JsonObject();
        xstsProps.addProperty("SandboxId", "RETAIL");
        xstsProps.add("UserTokens", new com.google.gson.Gson().toJsonTree(List.of(xboxToken)));
        xstsPayload.add("Properties", xstsProps);
        xstsPayload.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        xstsPayload.addProperty("TokenType", "JWT");
        JsonObject xsts = postJson("https://xsts.auth.xboxlive.com/xsts/authorize", xstsPayload);
        String xstsToken = required(xsts, "Token");
        String userHash = xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui")
                .get(0).getAsJsonObject().get("uhs").getAsString();
        String xuid = xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui")
                .get(0).getAsJsonObject().has("xid")
                ? xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("xid").getAsString()
                : "";

        progress.accept("Creating Minecraft session…");
        JsonObject loginPayload = new JsonObject();
        loginPayload.addProperty("identityToken", "XBL3.0 x=" + userHash + ";" + xstsToken);
        JsonObject login = postJson("https://api.minecraftservices.com/authentication/login_with_xbox", loginPayload);
        String minecraftToken = required(login, "access_token");

        HttpRequest profileRequest = HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/minecraft/profile"))
                .timeout(Duration.ofSeconds(25)).header("Authorization", "Bearer " + minecraftToken).GET().build();
        HttpResponse<String> profileResponse = LauncherHttp.CLIENT.send(profileRequest, HttpResponse.BodyHandlers.ofString());
        if (profileResponse.statusCode() < 200 || profileResponse.statusCode() >= 300) {
            throw new IOException("Minecraft profile unavailable (HTTP " + profileResponse.statusCode()
                    + "). This Microsoft account may not own Minecraft Java Edition.");
        }
        JsonObject profile = JsonParser.parseString(profileResponse.body()).getAsJsonObject();
        String name = required(profile, "name");
        String uuidRaw = required(profile, "id");
        String uuid = uuidRaw.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
        progress.accept("Microsoft account authenticated: " + name);
        return new LauncherSession(name, uuid, minecraftToken, "msa", xuid, true);
    }

    private static String pollToken(String clientId, String deviceCode, int expires, int interval,
                                    Consumer<String> progress) throws Exception {
        long deadline = System.currentTimeMillis() + expires * 1000L;
        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(interval * 1000L);
            String body = "grant_type=" + enc("urn:ietf:params:oauth:grant-type:device_code")
                    + "&client_id=" + enc(clientId) + "&device_code=" + enc(deviceCode);
            HttpRequest request = HttpRequest.newBuilder(URI.create(TOKEN)).timeout(Duration.ofSeconds(25))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = LauncherHttp.CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            if (response.statusCode() >= 200 && response.statusCode() < 300 && json.has("access_token")) {
                return json.get("access_token").getAsString();
            }
            String error = json.has("error") ? json.get("error").getAsString() : "unknown_error";
            if ("authorization_pending".equals(error)) {
                progress.accept("Waiting for Microsoft sign-in confirmation…");
            } else if ("slow_down".equals(error)) {
                interval += 5;
            } else if ("authorization_declined".equals(error) || "expired_token".equals(error)) {
                throw new IOException("Microsoft device sign-in: " + error);
            } else {
                throw new IOException("Microsoft OAuth failed: " + json);
            }
        }
        throw new IOException("Microsoft device code expired. Start sign-in again.");
    }

    private static JsonObject postJson(String url, JsonObject payload) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString())).build();
        HttpResponse<String> response = LauncherHttp.CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Authentication request failed (HTTP " + response.statusCode() + "): " + response.body());
        }
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private static JsonObject postForm(String url, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = LauncherHttp.CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Microsoft OAuth error (HTTP " + response.statusCode() + "): " + response.body());
        }
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private static String required(JsonObject object, String field) throws IOException {
        if (object == null || !object.has(field) || object.get(field).isJsonNull()) {
            throw new IOException("Authentication response did not contain " + field + ": " + object);
        }
        return object.get(field).getAsString();
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
