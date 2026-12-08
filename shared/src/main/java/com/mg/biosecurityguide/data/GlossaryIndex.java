package com.mg.biosecurityguide.data;

import java.text.Normalizer;
import java.util.*;

/** Glossary navigation derived from the guides each definition references. */
public final class GlossaryIndex {
    private static final class Entry {
        final GlossaryEntry value;
        final String searchable;
        final Map<String, Set<String>> groups = new LinkedHashMap<>();

        Entry(GlossaryEntry value, Library library) {
            this.value = value;
            searchable = normalize(value.term + " " + value.abbr + " " + value.definition);
            for (String topicId : value.topics) {
                Topic topic = library.topic(topicId);
                if (topic != null && library.category(topic.category) != null) {
                    groups.computeIfAbsent(topic.category, key -> new LinkedHashSet<>()).add(topic.group);
                }
            }
        }

        boolean belongsTo(String category, String group) {
            if (!category.isEmpty()) {
                Set<String> categoryGroups = groups.get(category);
                return categoryGroups != null && (group.isEmpty() || categoryGroups.contains(group));
            }
            if (group.isEmpty()) return true;
            for (Set<String> categoryGroups : groups.values()) if (categoryGroups.contains(group)) return true;
            return false;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final List<Category> categories = new ArrayList<>();
    private final Map<String, List<String>> groups = new LinkedHashMap<>();

    public GlossaryIndex(Library library) {
        Objects.requireNonNull(library);
        for (GlossaryEntry value : new LinkedHashSet<>(library.bundle.glossary)) entries.add(new Entry(value, library));
        entries.sort(Comparator.comparing((Entry entry) -> normalize(entry.value.term)).thenComparing(entry -> entry.value.term));
        for (Category category : library.bundle.categories) {
            Set<String> linkedGroups = new LinkedHashSet<>();
            for (Entry entry : entries) {
                Set<String> matches = entry.groups.get(category.id);
                if (matches != null) linkedGroups.addAll(matches);
            }
            if (linkedGroups.isEmpty()) continue;
            categories.add(category);
            Set<String> orderedGroups = new LinkedHashSet<>();
            for (Topic topic : library.topicsIn(category.id)) {
                if (!topic.group.isEmpty() && linkedGroups.contains(topic.group)) orderedGroups.add(topic.group);
            }
            groups.put(category.id, Collections.unmodifiableList(new ArrayList<>(orderedGroups)));
        }
    }

    /** Categories with linked terms, in the guide's category order. */
    public List<Category> categories() { return Collections.unmodifiableList(categories); }

    /** Topic groups with linked terms, following guide order; blank category combines all categories. */
    public List<String> groups(String categoryId) {
        String category = selection(categoryId);
        if (!category.isEmpty()) return groups.getOrDefault(category, Collections.emptyList());
        Set<String> combined = new LinkedHashSet<>();
        for (List<String> values : groups.values()) combined.addAll(values);
        return Collections.unmodifiableList(new ArrayList<>(combined));
    }

    /** Null or blank filters select all; every query token must match a word prefix. */
    public List<GlossaryEntry> entries(String categoryId, String group, String query) {
        String category = selection(categoryId), selectedGroup = selection(group);
        String normalizedQuery = normalize(query == null ? "" : query).trim();
        String[] words = normalizedQuery.isEmpty() ? new String[0] : normalizedQuery.split(" +");
        List<GlossaryEntry> result = new ArrayList<>();
        for (Entry entry : entries) {
            if (!entry.belongsTo(category, selectedGroup)) continue;
            boolean matches = true;
            for (String word : words) {
                if (SearchIndex.findWord(entry.searchable, word, 0) < 0) { matches = false; break; }
            }
            if (matches) result.add(entry.value);
        }
        return Collections.unmodifiableList(result);
    }

    public int count(String categoryId) { return entries(categoryId, null, null).size(); }

    private static String selection(String value) { return value == null ? "" : value.trim(); }

    private static String normalize(String value) {
        return SearchIndex.normalize(Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}+", ""));
    }
}
