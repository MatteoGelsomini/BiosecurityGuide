package com.mg.biosecurityguide.tooling;

import groovy.json.JsonOutput;
import groovy.json.JsonSlurper;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.*;
import java.io.IOException;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Stream;

/** Validates authored Markdown and emits the same offline JSON contract as v0.2.1. */
public abstract class CompileContentTask extends DefaultTask {
    @InputDirectory @PathSensitive(PathSensitivity.RELATIVE) public abstract DirectoryProperty getContentDir();
    @Input public abstract Property<String> getAppVersion();
    @Input public abstract Property<String> getReleaseCommit();
    @Input public abstract Property<String> getSnapshotDate();
    @Input public abstract Property<Boolean> getStrictLinks();
    @InputFile @PathSensitive(PathSensitivity.NONE) public abstract RegularFileProperty getCodeLicence();
    @InputFile @PathSensitive(PathSensitivity.NONE) public abstract RegularFileProperty getContentLicence();
    @InputFile @PathSensitive(PathSensitivity.NONE) public abstract RegularFileProperty getContentLegalCode();
    @InputFile @PathSensitive(PathSensitivity.NONE) public abstract RegularFileProperty getThirdPartyNotices();
    @InputFile @PathSensitive(PathSensitivity.NONE) public abstract RegularFileProperty getDependencyLicence();
    @InputFile @PathSensitive(PathSensitivity.NONE) public abstract RegularFileProperty getFontLicence();
    @OutputDirectory public abstract DirectoryProperty getOutputDir();
    private static String str(Map<String, Object> m, String key) {
        return m.get(key) instanceof String s ? s.trim() : "";
    }
    @SuppressWarnings("unchecked")
    private static <T> List<T> list(Object value) { return value instanceof List<?> ? (List<T>) value : List.of(); }
    private void missing(List<String> errors, String message) {
        if (getStrictLinks().get()) errors.add(message); else getLogger().warn(message);
    }
    @SuppressWarnings("unchecked")
    @TaskAction public void compile() throws IOException {
        Path root = getContentDir().get().getAsFile().toPath();
        JsonSlurper json = new JsonSlurper();
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> categories = (List<Map<String, Object>>) json.parse(root.resolve("categories.json").toFile());
        Map<String, Object> manifest = (Map<String, Object>) json.parse(root.resolve("source-manifest.json").toFile());
        Set<String> publicSources = new HashSet<>();
        for (Map<String, Object> source : CompileContentTask.<Map<String, Object>>list(manifest.get("sources"))) publicSources.add(str(source, "file"));
        Set<String> categoryIds = new HashSet<>();
        for (Map<String, Object> c : categories) if (!categoryIds.add(str(c, "id"))) errors.add("Duplicate category id");
        List<Map<String, Object>> topics = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        List<Path> files;
        try (Stream<Path> paths = Files.walk(root.resolve("topics"))) {
            files = paths.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".md")).sorted().toList();
        }
        for (Path file : files) {
            String rel = root.relativize(file).toString();
            String text = Files.readString(file).replace("\r\n", "\n");
            int end = text.indexOf("\n---\n", 4);
            if (!text.startsWith("---\n") || end < 0) { errors.add(rel + ": missing or unclosed front matter"); continue; }
            Map<String, Object> meta;
            try { meta = (Map<String, Object>) json.parseText(text.substring(4, end)); }
            catch (RuntimeException e) { errors.add(rel + ": invalid JSON front matter"); continue; }
            String id = str(meta, "id"), category = str(meta, "category"), body = text.substring(end + 5).trim();
            if (!id.matches("[a-z0-9]+(-[a-z0-9]+)*") || !file.getFileName().toString().equals(id + ".md")) errors.add(rel + ": invalid id or filename");
            if (!ids.add(id)) errors.add(rel + ": duplicate id");
            for (String key : List.of("title", "group", "summary")) if (str(meta, key).isEmpty()) errors.add(rel + ": " + key + " is required");
            if (!categoryIds.contains(category) || !file.getParent().getFileName().toString().equals(category)) errors.add(rel + ": invalid category or directory");
            if (!(meta.get("order") instanceof Number)) errors.add(rel + ": order must be a number");
            if (str(meta, "summary").length() > 200) errors.add(rel + ": summary exceeds 200 characters");
            List<Map<String, Object>> sources = new ArrayList<>();
            for (Map<String, Object> source : CompileContentTask.<Map<String, Object>>list(meta.get("sources"))) {
                Map<String, Object> clean = new LinkedHashMap<>();
                for (String key : List.of("title", "publisher", "version", "date", "url", "currentUrl", "licence", "file")) clean.put(key, str(source, key));
                sources.add(clean);
                for (String key : List.of("title", "publisher", "licence")) if (str(source, key).isEmpty()) errors.add(rel + ": source " + key + " required");
                String path = str(source, "file");
                boolean unsafe = Arrays.stream(path.replace('\\', '/').split("/")).anyMatch(s -> s.equals("..") || s.equalsIgnoreCase("certs") || s.equalsIgnoreCase("certificates"));
                if (!publicSources.contains(path) || path.startsWith("/") || path.contains(":") || unsafe) errors.add(rel + ": source must name a public manifest entry, never a certificate");
                for (String key : List.of("url", "currentUrl")) {
                    String url = str(source, key);
                    if (url.isEmpty()) continue;
                    try {
                        URI uri = URI.create(url);
                        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
                            throw new IllegalArgumentException();
                        }
                    } catch (IllegalArgumentException e) {
                        errors.add(rel + ": invalid HTTPS source " + key);
                    }
                }
            }
            if (sources.isEmpty()) errors.add(rel + ": at least one source required");
            if (body.isEmpty() || Pattern.compile("(?m)^(# |#{4,} )").matcher(body).find()) errors.add(rel + ": empty body or unsupported heading depth");
            if (Pattern.compile("<[a-zA-Z/][^>]*>").matcher(body.replaceAll("`[^`]*`", "")).find()) getLogger().warn("{}: HTML is rendered literally", rel);
            Map<String, Object> topic = new LinkedHashMap<>();
            for (String key : List.of("id", "title", "category", "group", "summary")) topic.put(key, str(meta, key));
            topic.put("order", meta.get("order") instanceof Number n ? n.intValue() : 0);
            topic.put("keywords", list(meta.get("keywords"))); topic.put("related", list(meta.get("related")));
            topic.put("sources", sources); topic.put("body", body); topics.add(topic);
        }
        Pattern link = Pattern.compile("\\]\\(topic:([^)#\\s]+)(#[^)\\s]*)?\\)");
        for (Map<String, Object> t : topics) {
            List<String> related = list(t.get("related"));
            for (String id : related) if (!ids.contains(id)) missing(errors, t.get("id") + ": missing related " + id);
            t.put("related", related.stream().filter(id -> ids.contains(id) && !id.equals(t.get("id"))).distinct().toList());
            Matcher m = link.matcher(str(t, "body"));
            while (m.find()) if (!ids.contains(m.group(1))) missing(errors, t.get("id") + ": missing topic link " + m.group(1));
        }
        Map<String, Map<String, Object>> merged = new LinkedHashMap<>();
        try (Stream<Path> paths = Files.list(root.resolve("glossary"))) {
            for (Path file : paths.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                List<Map<String, Object>> entries = (List<Map<String, Object>>) json.parse(file.toFile());
                for (Map<String, Object> entry : entries) {
                    String term = str(entry, "term"), definition = str(entry, "definition");
                    if (term.isEmpty() || definition.isEmpty()) { errors.add(file + ": term and definition required"); continue; }
                    List<String> links = list(entry.get("topics"));
                    for (String id : links) if (!ids.contains(id)) missing(errors, term + ": missing topic " + id);
                    String key = term.toLowerCase(Locale.ROOT) + "\n" + definition.toLowerCase(Locale.ROOT);
                    Map<String, Object> item = merged.computeIfAbsent(key, k -> {
                        Map<String, Object> value = new LinkedHashMap<>();
                        for (String field : List.of("term", "abbr", "definition")) value.put(field, str(entry, field));
                        value.put("topics", new LinkedHashSet<String>()); value.put("source", new LinkedHashSet<String>()); return value;
                    });
                    for (String id : links) if (ids.contains(id)) ((Set<String>) item.get("topics")).add(id);
                    if (!str(entry, "source").isEmpty()) ((Set<String>) item.get("source")).add(str(entry, "source"));
                }
            }
        }
        List<Map<String, Object>> glossary = new ArrayList<>(merged.values());
        for (Map<String, Object> entry : glossary) entry.put("source", String.join("; ", (Set<String>) entry.get("source")));
        glossary.sort(Comparator.comparing(e -> str(e, "term").toLowerCase(Locale.ROOT)));
        List<Map<String, Object>> quiz = compileQuiz(root, json, topics, categoryIds, errors);
        if (!errors.isEmpty()) throw new GradleException("Content validation failed:\n - " + String.join("\n - ", errors));
        topics.sort(Comparator.<Map<String, Object>, String>comparing(t -> str(t, "category")).thenComparingInt(t -> (int) t.get("order")).thenComparing(t -> str(t, "title")));
        Set<String> used = new HashSet<>(); topics.forEach(t -> used.add(str(t, "category")));
        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("version", getAppVersion().get()); bundle.put("commit", getReleaseCommit().get()); bundle.put("snapshotDate", getSnapshotDate().get());
        bundle.put("categories", categories.stream().filter(c -> used.contains(str(c, "id"))).toList());
        bundle.put("topics", topics); bundle.put("glossary", glossary);
        Path out = getOutputDir().get().getAsFile().toPath().resolve("files"); Files.createDirectories(out);
        Files.writeString(out.resolve("content.json"), JsonOutput.toJson(bundle));
        Files.writeString(out.resolve("quiz.json"), JsonOutput.toJson(quiz));
        Files.copy(getCodeLicence().get().getAsFile().toPath(), out.resolve("LICENSE.txt"), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(getContentLicence().get().getAsFile().toPath(), out.resolve("CONTENT-LICENSE.txt"), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(getContentLegalCode().get().getAsFile().toPath(), out.resolve("CC-BY-4.0.txt"), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(getThirdPartyNotices().get().getAsFile().toPath(), out.resolve("THIRD_PARTY_NOTICES.txt"), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(getDependencyLicence().get().getAsFile().toPath(), out.resolve("APACHE-2.0.txt"), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(getFontLicence().get().getAsFile().toPath(), out.resolve("OFL-1.1.txt"), StandardCopyOption.REPLACE_EXISTING);
        getLogger().lifecycle("Content: {} topics, {} glossary terms, {} practice questions", topics.size(), glossary.size(), quiz.size());
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> compileQuiz(Path root, JsonSlurper json,
            List<Map<String, Object>> topics, Set<String> categoryIds, List<String> errors) throws IOException {
        Map<String, Map<String, Object>> topicById = new HashMap<>();
        topics.forEach(topic -> topicById.put(str(topic, "id"), topic));
        List<Map<String, Object>> bank = new ArrayList<>();
        Set<String> quizCategories = Set.of("basics", "pests", "aa-program", "aa-classes", "treatments", "records", "customs");
        Set<String> ids = new HashSet<>(), prompts = new HashSet<>();
        Path directory = root.resolve("quiz");
        if (!Files.isDirectory(directory)) { errors.add("quiz: question bank is missing"); return bank; }
        try (Stream<Path> paths = Files.list(directory)) {
            for (Path file : paths.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                Object document;
                try { document = json.parse(file.toFile()); }
                catch (RuntimeException exception) { errors.add(file.getFileName() + ": invalid quiz JSON"); continue; }
                if (!(document instanceof List<?> entries)) { errors.add(file.getFileName() + ": quiz must be an array"); continue; }
                for (Object entry : entries) {
                    if (!(entry instanceof Map<?, ?>)) { errors.add(file.getFileName() + ": question must be an object"); continue; }
                    Map<String, Object> q = (Map<String, Object>) entry;
                    String id = str(q, "id"), category = str(q, "category"), prefix = "quiz/" + id + ": ";
                    if (!id.matches("[a-z0-9]+(-[a-z0-9]+)*") || !ids.add(id)) errors.add(prefix + "invalid or duplicate id");
                    if (!categoryIds.contains(category) || !quizCategories.contains(category)) errors.add(prefix + "category has no quiz module");
                    for (String key : List.of("prompt", "explanation", "reference"))
                        if (str(q, key).isEmpty()) errors.add(prefix + key + " is required");
                    String prompt = str(q, "prompt").toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
                    if (!prompts.add(prompt)) errors.add(prefix + "duplicate prompt");
                    List<?> choices = list(q.get("choices"));
                    if (choices.size() < 3 || choices.size() > 6) errors.add(prefix + "requires 3 to 6 choices");
                    Set<String> choiceIds = new HashSet<>(), labels = new HashSet<>();
                    for (Object choice : choices) {
                        if (!(choice instanceof Map<?, ?>)) { errors.add(prefix + "invalid choice"); continue; }
                        Map<String, Object> c = (Map<String, Object>) choice;
                        String choiceId = str(c, "id"), label = str(c, "text");
                        if (!choiceId.matches("[a-z0-9]+(-[a-z0-9]+)*") || !choiceIds.add(choiceId)
                                || label.isEmpty() || !labels.add(label.toLowerCase(Locale.ROOT)))
                            errors.add(prefix + "invalid or duplicate choice");
                    }
                    List<?> answers = list(q.get("answers"));
                    Set<?> answerIds = new HashSet<>(answers);
                    if (answers.isEmpty() || answerIds.size() != answers.size() || !choiceIds.containsAll(answerIds)
                            || answers.size() >= choiceIds.size()) errors.add(prefix + "invalid correct answer set");
                    if (!(q.get("multiple") instanceof Boolean multiple) || multiple != (answers.size() > 1))
                        errors.add(prefix + "multiple must match the answer count");
                    List<?> links = list(q.get("topics"));
                    boolean categoryMatches = false;
                    if (links.isEmpty() || new HashSet<>(links).size() != links.size()) errors.add(prefix + "requires distinct source topic links");
                    for (Object link : links) {
                        Map<String, Object> topic = topicById.get(link);
                        if (topic == null || list(topic.get("sources")).isEmpty()) errors.add(prefix + "missing source topic " + link);
                        else if (category.equals(str(topic, "category"))) categoryMatches = true;
                    }
                    if (!categoryMatches) errors.add(prefix + "category does not match any source topic");
                    bank.add(q);
                }
            }
        }
        if (bank.isEmpty()) errors.add("quiz: question bank is empty");
        return bank;
    }
}
