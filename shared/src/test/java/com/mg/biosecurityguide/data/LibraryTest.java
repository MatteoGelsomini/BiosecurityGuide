package com.mg.biosecurityguide.data;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.stream.Collectors;

public class LibraryTest {
    @Test public void bundledGuideRetainsContentAndCoordinatorQueries() throws Exception {
        Library library = Library.load(); SearchIndex index = new SearchIndex(library);
        assertEquals(121, library.bundle.topics.size()); assertEquals(186, library.bundle.glossary.size());
        assertEquals(new HashSet<>(Arrays.asList("basics", "aa-program", "aa-classes", "customs", "pests", "treatments", "records")), library.bundle.categories.stream().map(c -> c.id).collect(Collectors.toSet()));
        String[][] queries = {{"s77g", "customs-depot-licence-s77g"}, {"s79", "customs-warehouse-licence-s79"}, {"class 2.41", "aa-class-2-4-1"}, {"class 2.4.1", "aa-class-2-4-1"}, {"class 7.10", "aa-class-7-10"}};
        for (String[] pair : queries) assertTrue(pair[0], index.search(pair[0]).topics.stream().limit(5).anyMatch(h -> h.topic.id.equals(pair[1])));
        for (Topic t : library.bundle.topics) {
            assertFalse(t.sources.isEmpty());
            for (String id : t.related) assertNotNull(library.topic(id));
            for (Source s : t.sources) { assertFalse(s.file.isEmpty()); assertFalse(s.file.startsWith("/")); assertFalse(s.file.toLowerCase(Locale.ROOT).contains("certs/")); }
        }
        assertEquals(library.sources().size(), library.sources().keySet().stream().map(Source::identity).distinct().count());
    }
    @Test public void licenceNoticesAreBundled() throws Exception {
        assertTrue(Library.notice("LICENSE.txt").contains("MIT"));
        assertTrue(Library.notice("CONTENT-LICENSE.txt").contains("4.0"));
        assertTrue(Library.notice("THIRD_PARTY_NOTICES.txt").contains("MatteoGelsomini"));
    }
}
