package com.mg.biosecurityguide.data;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.stream.Collectors;

public class LibraryTest {
    @Test public void bundledGuideRetainsContentAndCoordinatorQueries() throws Exception {
        Library library = Library.load(); SearchIndex index = new SearchIndex(library);
        assertEquals(129, library.bundle.topics.size()); assertEquals(194, library.bundle.glossary.size());
        assertEquals(new HashSet<>(Arrays.asList("basics", "aa-program", "aa-classes", "customs", "pests", "treatments", "records")), library.bundle.categories.stream().map(c -> c.id).collect(Collectors.toSet()));
        String[][] queries = {{"s77g", "customs-depot-licence-s77g"}, {"s79", "customs-warehouse-licence-s79"}, {"class 2.41", "aa-class-2-4-1"}, {"class 2.4.1", "aa-class-2-4-1"}, {"class 7.10", "aa-class-7-10"}};
        for (String[] pair : queries) assertTrue(pair[0], index.search(pair[0]).topics.stream().limit(5).anyMatch(h -> h.topic.id.equals(pair[1])));
        assertEquals(43, library.bundle.topics.stream().filter(Topic::isScopeOverview).count());
        assertTrue(library.bundle.topics.stream().filter(Topic::isScopeOverview).allMatch(t -> t.category.equals("aa-classes") && t.body.contains("not a complete checklist")));
        assertFalse(library.topic("aa-class-1-1").isScopeOverview());
        for (Topic t : library.bundle.topics) {
            assertFalse(t.sources.isEmpty());
            for (String id : t.related) assertNotNull(library.topic(id));
            for (Source s : t.sources) { assertFalse(s.file.isEmpty()); assertFalse(s.file.startsWith("/")); assertFalse(s.file.toLowerCase(Locale.ROOT).contains("certs/")); }
        }
        assertEquals(library.sources().size(), library.sources().keySet().stream().map(Source::identity).distinct().count());
    }
    @Test public void citedSourcesIdentifyTheDocumentAndDisplayMissingEditionDates() throws Exception {
        for (Source source : Library.load().sources().keySet()) {
            if (!source.url.isEmpty()) {
                java.net.URI link = java.net.URI.create(source.url);
                assertTrue(source.file, link.getPath().length() > 1 || link.getQuery() != null);
                assertNotEquals(source.file, source.url, source.currentUrl);
            }
            if (source.date.isEmpty()) assertTrue(source.file, source.edition().contains("Edition date unavailable"));
            else assertTrue(source.file, source.edition().contains(source.date));
        }
    }

    @Test public void licenceNoticesAreBundled() throws Exception {
        assertTrue(Library.notice("LICENSE.txt").contains("MIT"));
        assertTrue(Library.notice("CONTENT-LICENSE.txt").contains("4.0"));
        assertTrue(Library.notice("THIRD_PARTY_NOTICES.txt").contains("Matteo Gelsomini"));
    }
    @Test public void topicGroupsStayTogetherWithoutChangingTheirFirstAppearanceOrder() {
        ContentBundle bundle = new ContentBundle();
        bundle.topics.add(topic("Later introduction", "Start here", 2));
        bundle.topics.add(topic("Introduction", "Start here", 0));
        bundle.topics.add(topic("Audit B", "Audits", 1));
        bundle.topics.add(topic("Audit A", "Audits", 1));
        List<Topic> topics = new Library(bundle).topicsIn("category");
        assertEquals(Arrays.asList("Introduction", "Later introduction", "Audit A", "Audit B"),
            topics.stream().map(t -> t.title).collect(Collectors.toList()));
    }
    @Test public void everyBundledCategoryHasContiguousGroupsAndOrderedGuides() throws Exception {
        Library library = Library.load();
        Comparator<Topic> withinGroup = Comparator.comparingInt((Topic t) -> t.order).thenComparing(t -> t.title);
        for (Category category : library.bundle.categories) {
            Set<String> groups = new HashSet<>(); Topic previous = null;
            for (Topic topic : library.topicsIn(category.id)) {
                if (previous == null || !previous.group.equals(topic.group)) {
                    assertTrue(category.id + " repeats group " + topic.group, groups.add(topic.group));
                } else assertTrue(category.id + " / " + topic.group, withinGroup.compare(previous, topic) <= 0);
                previous = topic;
            }
        }
    }
    private static Topic topic(String title, String group, int order) {
        Topic topic = new Topic(); topic.id = title; topic.title = title;
        topic.category = "category"; topic.group = group; topic.order = order; return topic;
    }
}
