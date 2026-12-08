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
}
