package com.mg.biosecurityguide.data;

import com.google.gson.Gson;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Only manifest-listed PNG resources can be displayed; never fetches external images. */
public final class GuideMedia {
    private final Map<String, MediaAsset> assets = new LinkedHashMap<>();
    private GuideMedia(MediaAsset[] values) throws IOException {
        if (values == null) throw new IOException("Illustration manifest is missing");
        for (MediaAsset asset : values) {
            if (asset == null || asset.id == null || !asset.id.matches("[a-z0-9]+(?:-[a-z0-9]+)*")
                || asset.file == null || !asset.file.matches("[a-z0-9]+(?:-[a-z0-9]+)*\\.png")
                || asset.width < 1 || asset.height < 1 || asset.width > 4096 || asset.height > 4096
                || assets.put(asset.id, asset) != null) throw new IOException("Invalid illustration manifest");
        }
    }
    public static GuideMedia load() throws IOException {
        try (InputStream stream = GuideMedia.class.getResourceAsStream("/biosecurity/media/manifest.json")) {
            if (stream == null) throw new IOException("Illustrations are missing");
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return new GuideMedia(new Gson().fromJson(reader, MediaAsset[].class));
            } catch (RuntimeException e) { throw new IOException("Illustrations could not be loaded", e); }
        }
    }
    public Collection<MediaAsset> all() { return Collections.unmodifiableCollection(assets.values()); }
    public MediaAsset find(String id) { return assets.get(id); }
    public URL url(String id) throws IOException {
        MediaAsset asset = assets.get(id);
        if (asset == null) throw new IOException("Unknown illustration");
        URL resource = GuideMedia.class.getResource("/biosecurity/media/" + asset.file);
        if (resource == null) throw new IOException("Illustration is missing");
        return resource;
    }
    public InputStream open(String id) throws IOException { return url(id).openStream(); }
}
