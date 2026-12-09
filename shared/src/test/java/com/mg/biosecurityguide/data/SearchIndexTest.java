package com.mg.biosecurityguide.data;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.stream.Collectors;

public class SearchIndexTest {
    private static Topic topic(String id, String title, String body, String... keywords) {
        Topic t = new Topic(); t.id = id; t.title = title; t.category = "aa-classes"; t.group = "g";
        t.summary = "Summary of " + title; t.body = body; t.keywords = Arrays.asList(keywords); return t;
    }
    private SearchIndex index() {
        ContentBundle bundle = new ContentBundle(); Category category = new Category(); category.id = "aa-classes"; category.title = "AA classes";
        bundle.categories.add(category);
        bundle.topics = Arrays.asList(
            topic("aa-class-7-1", "Class 7.1 — Aquarium fish", "## Scope\nFish are held in tanks."),
            topic("aa-class-7-10", "Class 7.10 — Laboratory animals", "## Scope\nAnimals are held securely."),
            topic("aa-class-1-1", "Class 1.1 — Sea and air freight depot (unrestricted)", "## Scope\nReceipt and storage of cargo.\n\n## Waste\nDunnage must be fumigated or destroyed within 48 hours.", "CFS", "depot"),
            topic("customs-depot", "Depot licences (s 77G)", "## What it is\nA depot licence under section 77G of the Customs Act 1901."),
            topic("khapra", "Khapra beetle — source dates", "## Dates\nKhapra beetle urgent actions apply to timber packaging and air freight."),
            topic("monitoring", "Hygiene and monitoring", "## Insects\nA bee swarm must be reported. Seals are checked before the container is opened."),
            topic("cargo", "Cargo reporting", "## Reports\nAn outturn report is required for underbond movements of airfreight."));
        GlossaryEntry entry = new GlossaryEntry(); entry.term = "Biosecurity industry participant"; entry.abbr = "BIP"; entry.definition = "Holder of an approved arrangement.";
        bundle.glossary.add(entry); return new SearchIndex(new Library(bundle));
    }
    private List<String> ids(String query) { return index().search(query).topics.stream().map(h -> h.topic.id).collect(Collectors.toList()); }
    @Test public void classNumbersRemainDistinctAndExactRanksFirst() {
        assertEquals(Arrays.asList("aa-class-7-1", "aa-class-7-10"), ids("7.1"));
        assertEquals(Collections.singletonList("aa-class-7-10"), ids("class 7.10"));
    }
    @Test public void partialWordsMatchWhileTyping() {
        assertEquals(Collections.singletonList("aa-class-1-1"), ids("fumig"));
        assertEquals("aa-class-7-1", ids("aqua").get(0));
    }
    @Test public void matchingSectionHasStableBlockDestination() {
        SearchIndex.Hit hit = index().search("dunnage 48 hours").topics.get(0);
        assertEquals("Waste", hit.sectionTitle); assertEquals(2, hit.blockIndex); assertTrue(hit.snippet.contains("48 hours"));
    }
    @Test public void sectionShorthandAndKeywordsMatch() {
        assertEquals("aa-class-1-1", ids("cfs").get(0)); assertEquals("customs-depot", ids("s77g").get(0));
        assertEquals("customs-depot", ids("depot licence").get(0));
    }
    @Test public void everyWordMustMatchAndPunctuationIsSafe() {
        assertTrue(ids("aquarium fumigation").isEmpty()); assertTrue(index().search("   ").isEmpty());
        assertTrue(index().search("? /").isEmpty()); assertEquals("? /", index().search("? /").query);
    }
    @Test public void aCompleteWordDoesNotRankInsideAnotherWord() {
        assertEquals("monitoring", ids("bee").get(0));
        assertEquals("khapra", ids("beet").get(0));
        assertEquals("aa-class-7-1", ids("7.1").get(0));
    }
    @Test public void wordFormsFindEachOther() {
        assertEquals(Collections.singletonList("aa-class-1-1"), ids("fumigate"));
        assertEquals(Collections.singletonList("aa-class-1-1"), ids("fumigation"));
        assertEquals(Collections.singletonList("monitoring"), ids("seal"));
        assertEquals(Collections.singletonList("monitoring"), ids("containers"));
        assertEquals("customs-depot", ids("licences").get(0));
    }
    @Test public void otherSpellingsCompoundsAndTradeWordsMatch() {
        assertEquals("customs-depot", ids("depot license").get(0));
        assertEquals(Collections.singletonList("khapra"), ids("wood packaging"));
        assertEquals(Collections.singletonList("cargo"), ids("out turn"));
        assertEquals(Collections.singletonList("cargo"), ids("under bond"));
        assertEquals(Arrays.asList("aa-class-1-1", "cargo", "khapra"), ids("airfreight").stream().sorted().collect(Collectors.toList()));
        assertEquals(ids("air freight").stream().sorted().collect(Collectors.toList()), ids("airfreight").stream().sorted().collect(Collectors.toList()));
    }
    @Test public void independentCompoundsCombineWithoutDroppingOtherQueryWords() {
        assertEquals(Collections.singletonList("cargo"), ids("out turn under bond"));
        assertEquals(Collections.singletonList("cargo"), ids("under bond out turn"));
        assertTrue(ids("out turn under bond aquarium").isEmpty());
    }

    @Test public void aMisspeltQueryIsCorrectedOnlyWhenNothingMatches() {
        SearchIndex.Results corrected = index().search("containr");
        assertEquals("container", corrected.corrected); assertEquals("containr", corrected.query);
        assertEquals("monitoring", corrected.topics.get(0).topic.id); assertTrue(corrected.terms.contains("container"));
        assertEquals("khapra", index().search("kharpa beetle").topics.get(0).topic.id);
        assertNull(index().search("depot").corrected); assertNull(index().search("contain").corrected);
        SearchIndex.Results none = index().search("zzzzqq"); assertTrue(none.isEmpty()); assertNull(none.corrected);
    }
    @Test public void derivedFormsAreStable() {
        assertEquals("policy", SearchIndex.singular("policies")); assertEquals("class", SearchIndex.singular("class"));
        assertEquals("premise", SearchIndex.singular("premises")); assertEquals("7.1", SearchIndex.singular("7.1"));
        assertEquals("fumigat", SearchIndex.root("fumigation")); assertEquals("inspect", SearchIndex.root("inspected"));
        assertEquals("depot", SearchIndex.root("depot"));
        assertEquals(1, SearchIndex.distance("kharpa", "khapra", 2)); assertEquals(3, SearchIndex.distance("depot", "warehouse", 2));
    }
    @Test public void glossarySupportsAbbreviationsAndPrefixes() {
        assertEquals("Biosecurity industry participant", index().search("bip").glossary.get(0).term);
        assertEquals("Biosecurity industry participant", index().search("industry part").glossary.get(0).term);
    }
}
