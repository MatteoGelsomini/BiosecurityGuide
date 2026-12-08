package com.matteogelsomini.biosecurityguide.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.matteogelsomini.biosecurityguide.platform.Platform
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ThemeMode(val label: String) { System("System"), Light("Light"), Dark("Dark") }

enum class TextSize(val label: String, val scale: Float) {
    Default("Default", 1f),
    Large("Large", 1.15f),
    Larger("Larger", 1.3f),
}

@Serializable
private data class UserData(
    val bookmarks: List<String> = emptyList(),
    val recents: List<String> = emptyList(),
    val theme: String = ThemeMode.System.name,
    val textSize: String = TextSize.Default.name,
)

/** Bookmarks, recently viewed topics and display settings, kept in a small local JSON file. */
class UserStore {
    private val json = Json { ignoreUnknownKeys = true }

    var bookmarks by mutableStateOf(emptyList<String>())
        private set
    var recents by mutableStateOf(emptyList<String>())
        private set
    var theme by mutableStateOf(ThemeMode.System)
        private set
    var textSize by mutableStateOf(TextSize.Default)
        private set

    init {
        val data = Platform.readUserFile(FILE)?.let { runCatching { json.decodeFromString<UserData>(it) }.getOrNull() }
        if (data != null) {
            bookmarks = data.bookmarks
            recents = data.recents
            theme = ThemeMode.entries.firstOrNull { it.name == data.theme } ?: ThemeMode.System
            textSize = TextSize.entries.firstOrNull { it.name == data.textSize } ?: TextSize.Default
        }
    }

    fun isBookmarked(id: String): Boolean = id in bookmarks

    fun toggleBookmark(id: String) {
        bookmarks = if (id in bookmarks) bookmarks - id else listOf(id) + bookmarks
        save()
    }

    fun addRecent(id: String) {
        if (recents.firstOrNull() == id) return
        recents = (listOf(id) + (recents - id)).take(MAX_RECENTS)
        save()
    }

    fun clearRecents() {
        recents = emptyList()
        save()
    }

    fun updateTheme(mode: ThemeMode) {
        theme = mode
        save()
    }

    fun updateTextSize(size: TextSize) {
        textSize = size
        save()
    }

    private fun save() {
        Platform.writeUserFile(FILE, json.encodeToString(UserData.serializer(), UserData(bookmarks, recents, theme.name, textSize.name)))
    }

    private companion object {
        const val FILE = "user.json"
        const val MAX_RECENTS = 12
    }
}
