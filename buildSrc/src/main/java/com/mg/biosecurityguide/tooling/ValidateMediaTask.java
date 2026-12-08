package com.mg.biosecurityguide.tooling;

import groovy.json.JsonSlurper;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.tasks.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Stream;

/** Checks packaged illustrations, references and attribution before either native build. */
public abstract class ValidateMediaTask extends DefaultTask {
    @InputDirectory @PathSensitive(PathSensitivity.RELATIVE) public abstract DirectoryProperty getContentDir();
    @SuppressWarnings("unchecked")
    @TaskAction public void validate() throws Exception {
        Path content = getContentDir().get().getAsFile().toPath();
        Path media = content.resolve("media");
        JsonSlurper json = new JsonSlurper();
        List<Map<String,Object>> assets = (List<Map<String,Object>>) json.parse(media.resolve("manifest.json").toFile());
        Map<String,Object> sources = (Map<String,Object>) json.parse(content.resolve("source-manifest.json").toFile());
        Set<String> publicSources = new HashSet<>();
        for (Map<String,Object> source : (List<Map<String,Object>>) sources.get("sources")) publicSources.add((String) source.get("file"));
        Set<String> ids = new HashSet<>(), files = new HashSet<>();
        for (Map<String,Object> asset : assets) {
            String id = String.valueOf(asset.get("id")), file = String.valueOf(asset.get("file"));
            if (!id.matches("[a-z0-9]+(-[a-z0-9]+)*") || !ids.add(id)
                || !file.matches("[a-z0-9]+(-[a-z0-9]+)*\\.png") || !files.add(file)) fail("Invalid or duplicate illustration: " + id);
            for (String key : List.of("title", "caption", "credit", "licence", "sourcePage"))
                if (!(asset.get(key) instanceof String text) || text.isBlank()) fail("Missing " + key + " for " + id);
            if (!publicSources.contains(asset.get("sourceFile"))) fail("Unreviewed source for " + id);
            if (!List.of("generated-illustration", "original-diagram", "official-extract").contains(asset.get("kind"))) fail("Unknown illustration kind: " + id);
            Path path = media.resolve(file);
            if (Files.isSymbolicLink(path) || !Files.isRegularFile(path) || Files.size(path) > 12_000_000) fail("Unsafe or oversized illustration: " + id);
            byte[] data = Files.readAllBytes(path);
            byte[] png = {(byte)137,80,78,71,13,10,26,10};
            if (data.length < 24 || !Arrays.equals(png, Arrays.copyOf(data,8))) fail("Illustration must be PNG: " + id);
            ByteBuffer header = ByteBuffer.wrap(data);
            int width = header.getInt(16), height = header.getInt(20);
            if (!(asset.get("width") instanceof Number w) || !(asset.get("height") instanceof Number h)
                || w.intValue() != width || h.intValue() != height || width < 1 || height < 1 || width > 4096 || height > 4096) fail("Invalid dimensions: " + id);
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
            if (!digest.equals(asset.get("sha256"))) fail("Illustration changed without review: " + id);
        }
        try (Stream<Path> paths = Files.list(media)) {
            for (Path path : paths.toList()) if (!path.getFileName().toString().equals("manifest.json") && !files.contains(path.getFileName().toString())) fail("Unlisted media file: " + path.getFileName());
        }
        Pattern reference = Pattern.compile("!\\[[^\\]\\r\\n]+\\]\\(media:([a-z0-9-]+)\\)");
        try (Stream<Path> paths = Files.walk(content.resolve("topics"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".md")).toList()) {
                Matcher matcher = reference.matcher(Files.readString(path));
                while (matcher.find()) if (!ids.contains(matcher.group(1))) fail("Unknown illustration in " + path.getFileName());
            }
        }
        getLogger().lifecycle("Illustrations: {} reviewed offline assets", assets.size());
    }
    private static void fail(String reason) { throw new GradleException(reason); }
}
