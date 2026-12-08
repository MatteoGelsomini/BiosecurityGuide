package com.mg.biosecurityguide.desktop;

import java.net.URISyntaxException;
import java.nio.file.*;
import java.util.Map;

/** Installed profiles retain their old location; portable images carry an explicit marker. */
public final class DesktopPaths {
    private DesktopPaths() { }
    public static Path preferences() {
        try {
            Path code = Paths.get(DesktopPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path portable = portableRoot(code);
            if (portable != null) return portable.resolve("data/user.json");
        } catch (URISyntaxException e) { throw new IllegalStateException("Invalid application location", e); }
        return installedProfile(System.getProperty("os.name"), System.getenv(), Paths.get(System.getProperty("user.home")));
    }
    static Path portableRoot(Path code) {
        Path dir = code.toAbsolutePath().getParent();
        // Windows: app/*.jar. Linux: lib/app/*.jar. Never search beyond an image root.
        for (int i = 0; i < 3 && dir != null; i++, dir = dir.getParent()) {
            if (Files.isRegularFile(dir.resolve(".biosecurity-portable"))) return dir;
        }
        return null;
    }
    static Path installedProfile(String os, Map<String, String> environment, Path home) {
        String variable = os.toLowerCase(java.util.Locale.ROOT).contains("windows") ? "APPDATA" : "XDG_DATA_HOME";
        String value = environment.get(variable);
        Path root = value != null && !value.trim().isEmpty() ? Paths.get(value)
            : home.resolve(variable.equals("APPDATA") ? "AppData/Roaming" : ".local/share");
        return root.resolve("BiosecurityGuide/user.json");
    }
}
