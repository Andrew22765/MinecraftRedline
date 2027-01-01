package com.redline.launcher;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public record LauncherSession(String username, String uuid, String accessToken,
                              String userType, String xuid, boolean microsoft) {
    public static LauncherSession offline(String username) {
        String id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8)).toString();
        return new LauncherSession(username, id, "0", "legacy", "", false);
    }
}
