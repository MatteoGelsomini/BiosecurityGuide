package com.matteogelsomini.biosecurityguide

import com.matteogelsomini.biosecurityguide.data.ThemeMode
import com.matteogelsomini.biosecurityguide.data.TextSize
import com.matteogelsomini.biosecurityguide.data.UserStore
import com.matteogelsomini.biosecurityguide.platform.Platform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class UserStoreTest {
    @Test
    fun preferencesSurviveRestartAndUnknownFields() {
        Platform.writeUserFile("user.json", """{"bookmarks":["aa-class-1-1"],"futureField":true}""")
        val first = UserStore()
        first.toggleBookmark("customs-depot-licence-s77g")
        first.addRecent("aa-class-1-1")
        first.addRecent("customs-depot-licence-s77g")
        first.updateTheme(ThemeMode.Dark)
        first.updateTextSize(TextSize.Larger)

        val restarted = UserStore()
        assertEquals(listOf("customs-depot-licence-s77g", "aa-class-1-1"), restarted.bookmarks)
        assertEquals(first.recents, restarted.recents)
        assertEquals(ThemeMode.Dark, restarted.theme)
        assertEquals(TextSize.Larger, restarted.textSize)
        restarted.toggleBookmark("aa-class-1-1")
        assertFalse(UserStore().isBookmarked("aa-class-1-1"))
        restarted.clearRecents()
        assertEquals(emptyList(), UserStore().recents)
    }
}
