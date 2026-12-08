package com.matteogelsomini.biosecurityguide.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.matteogelsomini.biosecurityguide.data.Library
import com.matteogelsomini.biosecurityguide.data.SearchResults
import com.matteogelsomini.biosecurityguide.data.UserStore

sealed interface Screen {
    data object Home : Screen
    data object Glossary : Screen
    data object Saved : Screen
    data object About : Screen
    data object Sources : Screen
    data class CategoryPage(val id: String) : Screen

    /** [blockIndex] and [terms] carry a search hit: where to scroll and what to highlight. */
    data class TopicPage(val id: String, val blockIndex: Int = -1, val terms: List<String> = emptyList()) : Screen
}

/** The four destinations of the navigation bar. */
val Tabs = listOf(Screen.Home, Screen.Glossary, Screen.Saved, Screen.About)

class StackEntry(val key: Int, val screen: Screen)

/** Hooks the host window can call for keyboard shortcuts (desktop). */
class AppController {
    internal var onSearch: (() -> Unit)? = null
    internal var onBack: (() -> Boolean)? = null

    fun focusSearch() {
        onSearch?.invoke()
    }

    /** Returns true if the app handled it. */
    fun goBack(): Boolean = onBack?.invoke() ?: false
}

class AppState(val library: Library, val store: UserStore) {
    private var nextKey = 0
    private val stack = mutableStateListOf(StackEntry(nextKey++, Screen.Home))

    val current: StackEntry get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    /** The tab the current screen belongs to. */
    val currentTab: Screen get() = stack.first().screen

    var query by mutableStateOf("")
    var results by mutableStateOf(SearchResults.None)
    var searching by mutableStateOf(false)

    /** Incremented to ask the home screen to focus the search field. */
    var searchFocusRequest by mutableIntStateOf(0)
        private set

    fun open(screen: Screen) {
        if (current.screen == screen) return
        stack += StackEntry(nextKey++, screen)
    }

    fun openTopic(id: String, blockIndex: Int = -1, terms: List<String> = emptyList()) {
        if (library.topic(id) != null) open(Screen.TopicPage(id, blockIndex, terms))
    }

    fun switchTab(tab: Screen) {
        if (stack.size == 1 && current.screen == tab) return
        stack.clear()
        stack += StackEntry(nextKey++, tab)
    }

    fun back(): Boolean {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            return true
        }
        if (current.screen == Screen.Home && query.isNotEmpty()) {
            query = ""
            return true
        }
        if (current.screen != Screen.Home) {
            switchTab(Screen.Home)
            return true
        }
        return false
    }

    /** True when the system back gesture should be intercepted by the app. */
    val handlesBack: Boolean
        get() = stack.size > 1 || current.screen != Screen.Home || query.isNotEmpty()

    fun focusSearch() {
        if (current.screen != Screen.Home) switchTab(Screen.Home)
        searchFocusRequest++
    }
}
