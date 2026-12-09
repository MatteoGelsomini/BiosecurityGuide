package com.mg.biosecurityguide.data;

import org.junit.Test;
import java.util.*;
import java.util.stream.Collectors;
import static org.junit.Assert.*;

public class GlossaryIndexTest {
    @Test public void categoriesAndGroupsFollowTheGuidesAndExcludeEmptySections() {
        GlossaryIndex index = new GlossaryIndex(fixture());
        assertEquals(Arrays.asList("customs", "aa"), index.categories().stream().map(c -> c.id).collect(Collectors.toList()));
        assertEquals(Arrays.asList("1 — Depots", "2 — Warehouses"), index.groups("customs"));
        assertEquals(Collections.singletonList("Audits"), index.groups("aa"));
        assertEquals(Arrays.asList("1 — Depots", "2 — Warehouses", "Audits"), index.groups(null));
        assertTrue(index.groups("missing").isEmpty());
    }

    @Test public void linkedTermsAreDeduplicatedAndCategoryAndGroupMustMatchTheSameGuide() {
        GlossaryIndex index = new GlossaryIndex(fixture());
        assertEquals(Arrays.asList("Accredited person", "Café goods", "Warehouse"), terms(index.entries(null, null, null)));
        assertEquals(2, index.count("customs"));
        assertEquals(1, index.count("aa"));
        assertEquals(Collections.singletonList("Accredited person"), terms(index.entries("customs", "1 — Depots", "")));
        assertEquals(Collections.singletonList("Accredited person"), terms(index.entries("aa", "Audits", "")));
        assertTrue(index.entries("customs", "Audits", "").isEmpty());
        assertEquals(Collections.singletonList("Accredited person"), terms(index.entries("", "Audits", "")));
        assertEquals(3, index.count("  "));
        assertTrue(index.entries("missing", null, null).isEmpty());
    }

    @Test public void queryMatchesAllPrefixesAcrossTermAbbreviationAndDefinition() {
        GlossaryIndex index = new GlossaryIndex(fixture());
        assertEquals(Collections.singletonList("Accredited person"), terms(index.entries(null, null, " AP\ttrained\n ")));
        assertEquals(Collections.singletonList("Café goods"), terms(index.entries(null, null, "CAFE good")));
        assertEquals(Collections.singletonList("Café goods"), terms(index.entries(null, null, "cafe\u0301")));
        assertEquals(Collections.singletonList("Warehouse"), terms(index.entries("customs", "2 — Warehouses", "79 STORAGE")));
        assertTrue(index.entries(null, null, "AP unrelated").isEmpty());
        assertTrue(index.entries(null, null, "redited").isEmpty());
        assertTrue(index.entries("aa", null, "storage").isEmpty());
    }

    @Test public void realGlossaryRetainsEveryDefinitionAndAllItsCategoryLinks() throws Exception {
        Library library = Library.load();
        GlossaryIndex index = new GlossaryIndex(library);
        assertEquals(194, index.count(null));
        assertEquals(new HashSet<>(library.bundle.glossary), new HashSet<>(index.entries("", "", "")));
        assertEquals(Arrays.asList("aa-program", "aa-classes", "pests", "treatments", "customs", "records"), index.categories().stream().map(c -> c.id).collect(Collectors.toList()));
        assertEquals(59, index.count("aa-program"));
        assertEquals(83, index.count("aa-classes"));
        assertEquals(2, index.count("pests"));
        assertEquals(2, index.count("treatments"));
        assertEquals(58, index.count("customs"));
        assertEquals(3, index.count("records"));
        for (GlossaryEntry entry : library.bundle.glossary) {
            for (String topicId : entry.topics) {
                Topic topic = library.topic(topicId);
                assertTrue(entry.term, index.entries(topic.category, topic.group, "").contains(entry));
            }
        }
    }

    @Test public void cargoHandlingTermsCanBeFoundByTheWordsUsedOnTheFloor() throws Exception {
        GlossaryIndex index = new GlossaryIndex(Library.load());
        assertFindsTerm(index, "BMSB", "pests", "Brown marmorated stink bug");
        assertFindsTerm(index, "khapra", "pests", "Khapra beetle");
        assertFindsTerm(index, "fumigation", "treatments", "Fumigation");
        assertFindsTerm(index, "methyl bromide", "records", "Methyl bromide");
        assertFindsTerm(index, "ISPM 15", "aa-classes", "International Standard for Phytosanitary Measures No. 15");
        assertFindsTerm(index, "dunnage", "aa-classes", "Dunnage");
        assertFindsTerm(index, "outturn", "customs", "Outturn");
        assertFindsTerm(index, "seal", "aa-classes", "Container seal");
    }

    private static void assertFindsTerm(GlossaryIndex index, String query, String category, String term) {
        assertTrue(query, terms(index.entries(null, null, query)).contains(term));
        assertTrue(category + " / " + query, terms(index.entries(category, null, query)).contains(term));
    }

    private static List<String> terms(List<GlossaryEntry> entries) {
        return entries.stream().map(e -> e.term).collect(Collectors.toList());
    }

    private static Library fixture() {
        ContentBundle bundle = new ContentBundle();
        bundle.categories.add(category("customs"));
        bundle.categories.add(category("empty"));
        bundle.categories.add(category("aa"));
        bundle.topics.add(topic("warehouse", "customs", "2 — Warehouses"));
        bundle.topics.add(topic("depot", "customs", "1 — Depots"));
        bundle.topics.add(topic("depot-two", "customs", "1 — Depots"));
        bundle.topics.add(topic("audit", "aa", "Audits"));
        bundle.topics.add(topic("unused", "aa", "Unused group"));
        bundle.glossary.add(entry("Warehouse", "", "Section 79 storage", "warehouse"));
        GlossaryEntry accredited = entry("Accredited person", "AP", "A trained person", "depot", "depot-two", "audit");
        bundle.glossary.add(accredited);
        bundle.glossary.add(accredited);
        // A broken reference must not make an otherwise readable definition disappear from All terms.
        bundle.glossary.add(entry("Café goods", "", "Food", "missing-topic"));
        return new Library(bundle);
    }

    private static Category category(String id) {
        Category result = new Category(); result.id = id; result.title = id; return result;
    }

    private static Topic topic(String id, String category, String group) {
        Topic result = new Topic(); result.id = id; result.category = category; result.group = group; return result;
    }

    private static GlossaryEntry entry(String term, String abbreviation, String definition, String... topics) {
        GlossaryEntry result = new GlossaryEntry(); result.term = term; result.abbr = abbreviation;
        result.definition = definition; result.topics.addAll(Arrays.asList(topics)); return result;
    }
}
