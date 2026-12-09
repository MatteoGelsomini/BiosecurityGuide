package com.mg.biosecurityguide.data;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class UserStoreTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    @Test public void readsKotlinProfileAndKeepsUnknownFieldsThroughSave() throws Exception {
        Path file = folder.getRoot().toPath().resolve("user.json");
        Files.writeString(file, "{\"bookmarks\":[\"aa-class-1-1\"],\"recents\":[\"customs-depot-licence-s77g\"],\"theme\":\"Dark\",\"textSize\":\"Larger\",\"futureField\":42}");
        UserStore store = new UserStore(file); assertEquals("Dark", store.theme); assertEquals("Larger", store.textSize);
        assertTrue(store.isBookmarked("aa-class-1-1")); store.toggleBookmark("aa-class-7-10");
        UserStore restarted = new UserStore(file); assertEquals(Arrays.asList("aa-class-7-10", "aa-class-1-1"), restarted.bookmarks);
        assertEquals(Collections.singletonList("customs-depot-licence-s77g"), restarted.recents);
        assertTrue(Files.readString(file).contains("futureField")); assertNull(restarted.error());
    }
    @Test public void paletteSurvivesRestartSwitchingAndUpgradeFromAnOlderProfile() throws Exception {
        Path file = folder.getRoot().toPath().resolve("user.json");
        Files.writeString(file, "{\"theme\":\"Dark\",\"textSize\":\"Large\",\"bookmarks\":[\"a\"],"
                + "\"recents\":[\"b\"],\"quizHistory\":[\"c\"],\"extra\":42}");
        UserStore store = new UserStore(file);
        assertEquals("Eucalyptus", store.palette);
        store.setCustomColours(" ab00ef ", "#f0F0f0");
        assertEquals("Custom", new UserStore(file).palette);
        store.setPalette("Ocean");
        UserStore reopened = new UserStore(file);
        assertEquals("Ocean", reopened.palette);
        reopened.setPalette("Custom");
        assertEquals("#AB00EF", reopened.customAccent);
        assertEquals("#F0F0F0", reopened.customBackground);
        assertEquals("Dark", reopened.theme);
        assertEquals("Large", reopened.textSize);
        assertEquals(List.of("a"), reopened.bookmarks);
        assertEquals(List.of("b"), reopened.recents);
        assertEquals(List.of("c"), reopened.quizHistory());
        assertTrue(Files.readString(file).contains("extra"));
    }
    @Test public void invalidCustomColourOrPaletteLeavesTheSavedPairIntact() throws Exception {
        Path file = folder.getRoot().toPath().resolve("user.json");
        UserStore store = new UserStore(file);
        store.setCustomColours("113355", "eeeeff");
        store.setPalette("Plum");
        byte[] original = Files.readAllBytes(file);
        assertThrows(IllegalArgumentException.class, () -> store.setCustomColours("123456", "broken"));
        assertThrows(IllegalArgumentException.class, () -> store.setPalette("missing"));
        assertArrayEquals(original, Files.readAllBytes(file));
        assertEquals("Plum", store.palette);
        assertEquals("#113355", store.customAccent);
        assertEquals("#EEEEFF", store.customBackground);
    }
    @Test public void invalidOptionalPaletteFieldsDoNotPreventSavingOtherPreferences() throws Exception {
        Path file = folder.getRoot().toPath().resolve("user.json");
        Files.writeString(file, "{\"palette\":{},\"customAccent\":[],\"customBackground\":null,\"theme\":\"Dark\"}");
        UserStore store = new UserStore(file);
        assertNull(store.error());
        assertEquals("Dark", store.theme);
        assertEquals("Eucalyptus", store.palette);
        assertEquals(AppPalette.DEFAULT_ACCENT, store.customAccent);
        assertEquals(AppPalette.DEFAULT_BACKGROUND, store.customBackground);
        store.toggleBookmark("a");
        assertTrue(new UserStore(file).isBookmarked("a"));
    }
    @Test public void recentsAreDistinctAndLimitedAcrossRestarts() {
        Path file = folder.getRoot().toPath().resolve("new/profile/user.json"); UserStore store = new UserStore(file);
        for (int i = 0; i < 15; i++) store.addRecent("topic-" + i);
        store.addRecent("topic-10"); UserStore loaded = new UserStore(file);
        assertEquals(12, loaded.recents.size()); assertEquals("topic-10", loaded.recents.get(0));
        assertEquals(12, new HashSet<>(loaded.recents).size()); loaded.clearRecents(); assertTrue(new UserStore(file).recents.isEmpty());
    }
    @Test public void malformedProfileIsNeverOverwritten() throws Exception {
        Path file = folder.getRoot().toPath().resolve("user.json"); byte[] original = "{broken profile".getBytes(StandardCharsets.UTF_8); Files.write(file, original);
        UserStore store = new UserStore(file); store.toggleBookmark("example");
        assertNotNull(store.error()); assertArrayEquals(original, Files.readAllBytes(file));
    }
    @Test public void failedSaveIsVisibleAndDoesNotDamageOriginal() throws Exception {
        Path parent = folder.getRoot().toPath().resolve("not-a-directory"); Files.writeString(parent, "keep me");
        UserStore store = new UserStore(parent.resolve("user.json")); store.setTheme("Dark");
        assertNotNull(store.error()); assertEquals("keep me", Files.readString(parent));
    }
    @Test public void quizHistorySurvivesRestartWithoutReplacingOtherPreferences() throws Exception {
        Path file = folder.getRoot().toPath().resolve("quiz-profile.json");
        Files.writeString(file, "{\"bookmarks\":[\"aa-class-1-1\"],\"recents\":[\"biosecurity-basics\"],\"theme\":\"Dark\",\"textSize\":\"Large\",\"futureField\":{\"keep\":true}}");
        UserStore store = new UserStore(file);
        store.rememberQuizQuestions(List.of("first-question", "second-question", "first-question"));
        UserStore loaded = new UserStore(file);
        assertEquals(List.of("first-question", "second-question"), loaded.quizHistory());
        assertEquals(List.of("aa-class-1-1"), loaded.bookmarks);
        assertEquals(List.of("biosecurity-basics"), loaded.recents);
        assertEquals("Dark", loaded.theme); assertEquals("Large", loaded.textSize);
        assertTrue(Files.readString(file).contains("futureField"));
        assertThrows(UnsupportedOperationException.class, () -> loaded.quizHistory().clear());
    }
    @Test public void quizHistoryIsBoundedAndRejectsInvalidIdsBeforeSaving() throws Exception {
        Path file = folder.getRoot().toPath().resolve("quiz-profile.json"); UserStore store = new UserStore(file);
        List<String> ids = new ArrayList<>(); for (int i = 0; i < 550; i++) ids.add("question-" + i);
        store.rememberQuizQuestions(ids); store.rememberQuizQuestions(List.of("question-100"));
        List<String> history = new UserStore(file).quizHistory();
        assertEquals(500, history.size()); assertEquals(500, new HashSet<>(history).size());
        assertEquals("question-100", history.get(0)); assertFalse(history.contains("question-49"));
        byte[] original = Files.readAllBytes(file);
        assertThrows(IllegalArgumentException.class, () -> store.rememberQuizQuestions(List.of("valid-id", "bad/id")));
        assertArrayEquals(original, Files.readAllBytes(file)); assertEquals(history, store.quizHistory());
    }
    @Test public void rememberingQuizDoesNotOverwriteAnUnreadableProfile() throws Exception {
        Path file = folder.getRoot().toPath().resolve("quiz-profile.json"); Files.writeString(file, "{broken profile");
        UserStore store = new UserStore(file); store.rememberQuizQuestions(List.of("question-1"));
        assertNotNull(store.error()); assertEquals("{broken profile", Files.readString(file));
    }
}
