package com.mg.biosecurityguide.data;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Keeps the v0.2.1 JSON contract and preserves unknown fields on updates. */
public final class UserStore {
    private final Path file;
    private JsonObject data = new JsonObject();
    public final List<String> bookmarks = new ArrayList<>(), recents = new ArrayList<>();
    private final List<String> quizRecent = new ArrayList<>();
    public String theme = "System", textSize = "Default";
    public String palette = AppPalette.DEFAULT_NAME;
    public String customAccent = AppPalette.DEFAULT_ACCENT, customBackground = AppPalette.DEFAULT_BACKGROUND;
    private String error;
    private boolean writable = true;
    public UserStore(Path file) {
        this.file = file;
        if (!Files.exists(file)) return;
        try {
            data = JsonParser.parseString(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)).getAsJsonObject();
            readList("bookmarks", bookmarks); readList("recents", recents); readList("quizHistory", quizRecent);
            while (quizRecent.size() > 500) quizRecent.remove(quizRecent.size() - 1);
            while (recents.size() > 12) recents.remove(recents.size() - 1);
            String mode = readString("theme"), size = readString("textSize");
            if (Arrays.asList("System", "Light", "Dark").contains(mode)) theme = mode;
            if (Arrays.asList("Default", "Large", "Larger").contains(size)) textSize = size;
            String storedPalette = readString("palette");
            if (knownPalette(storedPalette)) palette = storedPalette;
            String accent = readString("customAccent"), background = readString("customBackground");
            if (AppPalette.isHexColour(accent)) customAccent = AppPalette.canonicalHex(accent);
            if (AppPalette.isHexColour(background)) customBackground = AppPalette.canonicalHex(background);
        } catch (IOException | RuntimeException e) {
            error = "Could not read preferences. The original file has been preserved.";
            writable = false;
        }
    }
    private String readString(String key) {
        JsonElement entry = data.get(key);
        return entry != null && entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()
                ? entry.getAsString() : null;
    }
    private static boolean knownPalette(String name) {
        return AppPalette.CUSTOM.equals(name) || AppPalette.PRESETS.contains(name);
    }
    public AppPalette colours(boolean dark) {
        return AppPalette.resolve(palette, customAccent, customBackground, dark);
    }
    public void setPalette(String value) {
        if (!knownPalette(value)) throw new IllegalArgumentException("Unknown palette");
        palette = value;
        save();
    }
    public void setCustomColours(String accent, String background) {
        String validAccent = AppPalette.canonicalHex(accent);
        String validBackground = AppPalette.canonicalHex(background);
        customAccent = validAccent;
        customBackground = validBackground;
        palette = AppPalette.CUSTOM;
        save();
    }
    private void readList(String key, List<String> into) {
        if (!data.has(key) || !data.get(key).isJsonArray()) return;
        for (JsonElement entry : data.getAsJsonArray(key)) {
            if (entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()) {
                String id = entry.getAsString(); if (!into.contains(id)) into.add(id);
            }
        }
    }
    public boolean isBookmarked(String id) { return bookmarks.contains(id); }
    public void toggleBookmark(String id) {
        if (!bookmarks.remove(id)) bookmarks.add(0, id);
        save();
    }
    public void addRecent(String id) {
        if (!recents.isEmpty() && recents.get(0).equals(id)) return;
        recents.remove(id); recents.add(0, id);
        while (recents.size() > 12) recents.remove(recents.size() - 1);
        save();
    }
    public void clearRecents() { recents.clear(); save(); }
    public void setTheme(String value) {
        if (!Arrays.asList("System", "Light", "Dark").contains(value)) throw new IllegalArgumentException("Unknown theme");
        theme = value; save();
    }
    public void setTextSize(String value) {
        if (!Arrays.asList("Default", "Large", "Larger").contains(value)) throw new IllegalArgumentException("Unknown text size");
        textSize = value; save();
    }
    /** Most recently presented first; keeping history does not store quiz answers or personal records. */
    public List<String> quizHistory() { return Collections.unmodifiableList(new ArrayList<>(quizRecent)); }
    public void rememberQuizQuestions(List<String> ids) {
        for (String id : ids) {
            if (id == null || !id.matches("[a-z0-9]+(-[a-z0-9]+)*")) throw new IllegalArgumentException("Invalid question ID");
        }
        for (String id : ids) { quizRecent.remove(id); quizRecent.add(0, id); }
        while (quizRecent.size() > 500) quizRecent.remove(quizRecent.size() - 1);
        save();
    }
    public float scale() { return textSize.equals("Larger") ? 1.3f : textSize.equals("Large") ? 1.15f : 1f; }
    public String error() { return error; }
    private void save() {
        if (!writable) return;
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        data.add("bookmarks", gson.toJsonTree(bookmarks)); data.add("recents", gson.toJsonTree(recents));
        data.add("quizHistory", gson.toJsonTree(quizRecent));
        data.addProperty("theme", theme); data.addProperty("textSize", textSize);
        data.addProperty("palette", palette);
        data.addProperty("customAccent", customAccent);
        data.addProperty("customBackground", customBackground);
        Path temporary = null;
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            temporary = Files.createTempFile(file.toAbsolutePath().getParent(), "user-", ".tmp");
            Files.write(temporary, gson.toJson(data).getBytes(StandardCharsets.UTF_8));
            try { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING); }
            error = null;
        } catch (IOException e) { error = "Preferences could not be saved. Check available storage and file permissions."; }
        finally { if (temporary != null) try { Files.deleteIfExists(temporary); } catch (IOException ignored) { } }
    }
}
