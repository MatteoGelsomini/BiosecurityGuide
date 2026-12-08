package com.mg.biosecurityguide.data;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Offline content and lookups shared by the two native interfaces. */
public final class Library {
    public final ContentBundle bundle;
    private final Map<String, Topic> byId = new LinkedHashMap<>();
    private final Map<String, Category> categories = new LinkedHashMap<>();
    public Library(ContentBundle bundle) {
        this.bundle = Objects.requireNonNull(bundle);
        for (Topic t : bundle.topics) byId.put(t.id, t);
        for (Category c : bundle.categories) categories.put(c.id, c);
    }
    public static Library load() throws IOException {
        InputStream stream = Library.class.getResourceAsStream("/biosecurity/files/content.json");
        if (stream == null) throw new IOException("Bundled guide is missing");
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Library(new Gson().fromJson(reader, ContentBundle.class));
        }
    }
    public static String notice(String file) throws IOException {
        if (!Arrays.asList("LICENSE.txt", "CONTENT-LICENSE.txt", "CC-BY-4.0.txt", "THIRD_PARTY_NOTICES.txt", "APACHE-2.0.txt", "OFL-1.1.txt").contains(file)) throw new IOException("Unknown notice");
        try (InputStream stream = Library.class.getResourceAsStream("/biosecurity/files/" + file)) {
            if (stream == null) throw new IOException("Notice is missing");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096]; int count;
            while ((count = stream.read(buffer)) != -1) out.write(buffer, 0, count);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
    public Topic topic(String id) { return byId.get(id); }
    public Category category(String id) { return categories.get(id); }
    public List<Topic> topicsIn(String id) {
        List<Topic> result = new ArrayList<>();
        for (Topic t : bundle.topics) if (t.category.equals(id)) result.add(t);
        result.sort(Comparator.comparingInt((Topic t) -> leadingNumber(t.group))
            .thenComparingInt(t -> t.order).thenComparing(t -> t.title));
        // Preserve the first group's existing position, but keep its guides together.
        Map<String, List<Topic>> groups = new LinkedHashMap<>();
        for (Topic t : result) groups.computeIfAbsent(t.group, key -> new ArrayList<>()).add(t);
        result.clear();
        for (List<Topic> topics : groups.values()) result.addAll(topics);
        return result;
    }
    private static int leadingNumber(String s) {
        int end = 0; while (end < s.length() && Character.isDigit(s.charAt(end))) end++;
        try { return Integer.parseInt(s.substring(0, end)); } catch (NumberFormatException e) { return Integer.MAX_VALUE; }
    }
    public Map<Source, List<Topic>> sources() {
        Map<String, Source> sources = new LinkedHashMap<>();
        Map<Source, List<Topic>> result = new LinkedHashMap<>();
        for (Topic t : bundle.topics) for (Source s : t.sources) {
            Source canonical = sources.computeIfAbsent(s.identity(), key -> s);
            List<Topic> topics = result.computeIfAbsent(canonical, key -> new ArrayList<>());
            if (!topics.contains(t)) topics.add(t);
        }
        List<Source> sorted = new ArrayList<>(result.keySet());
        sorted.sort(Comparator.comparing(s -> s.title.toLowerCase(Locale.ROOT)));
        Map<Source, List<Topic>> ordered = new LinkedHashMap<>();
        for (Source s : sorted) ordered.put(s, result.get(s));
        return ordered;
    }
}
