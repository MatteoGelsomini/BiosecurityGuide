package com.matteogelsomini.biosecurityguide

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.matteogelsomini.biosecurityguide.data.ContentBundle
import com.matteogelsomini.biosecurityguide.data.Library
import com.matteogelsomini.biosecurityguide.data.SearchIndex
import com.matteogelsomini.biosecurityguide.data.SearchResults
import com.matteogelsomini.biosecurityguide.data.UserStore
import com.matteogelsomini.biosecurityguide.resources.Res
import com.matteogelsomini.biosecurityguide.ui.AboutScreen
import com.matteogelsomini.biosecurityguide.ui.AppController
import com.matteogelsomini.biosecurityguide.ui.AppState
import com.matteogelsomini.biosecurityguide.ui.CategoryScreen
import com.matteogelsomini.biosecurityguide.ui.GlossaryScreen
import com.matteogelsomini.biosecurityguide.ui.HomeScreen
import com.matteogelsomini.biosecurityguide.ui.SavedScreen
import com.matteogelsomini.biosecurityguide.ui.Screen
import com.matteogelsomini.biosecurityguide.ui.SourcesScreen
import com.matteogelsomini.biosecurityguide.ui.Tabs
import com.matteogelsomini.biosecurityguide.ui.TopicScreen
import com.matteogelsomini.biosecurityguide.ui.theme.GuideIcons
import com.matteogelsomini.biosecurityguide.ui.theme.GuideTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private val contentJson = Json { ignoreUnknownKeys = true }

@Composable
fun App(controller: AppController = remember { AppController() }) = App(controller, onReady = {})

/** [onReady] lets tests put the app in a known state once the content has loaded. */
@Composable
internal fun App(controller: AppController, onReady: (AppState) -> Unit) {
    val store = remember { UserStore() }
    var state by remember { mutableStateOf<AppState?>(null) }
    var index by remember { mutableStateOf<SearchIndex?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var loadAttempt by remember { mutableStateOf(0) }

    LaunchedEffect(loadAttempt) {
        loadFailed = false
        try {
            val bytes = Res.readBytes("files/content.json")
            val library = withContext(Dispatchers.Default) {
                Library(contentJson.decodeFromString<ContentBundle>(bytes.decodeToString()))
            }
            index = withContext(Dispatchers.Default) { SearchIndex(library) }
            state = AppState(library, store).also(onReady)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadFailed = true
        }
    }

    GuideTheme(store.theme, store.textSize) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            val current = state
            if (loadFailed) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("The offline guide could not be loaded.")
                    Text("Try again, or reinstall this version without clearing app data.")
                    Button(onClick = { loadAttempt++ }, modifier = Modifier.padding(top = 16.dp)) { Text("Try again") }
                }
            } else if (current == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(32.dp)) }
            } else {
                GuideApp(current, index, controller)
            }
        }
    }
}

@Composable
private fun GuideApp(state: AppState, index: SearchIndex?, controller: AppController) {
    // Live search: runs off the main thread a moment after the last keystroke.
    LaunchedEffect(state.query, index) {
        val query = state.query
        if (query.isBlank() || index == null) {
            state.results = SearchResults.None
            state.searching = query.isNotBlank()
            return@LaunchedEffect
        }
        state.searching = true
        delay(70)
        state.results = withContext(Dispatchers.Default) { index.search(query) }
        state.searching = false
    }

    DisposableEffect(controller, state) {
        controller.onSearch = state::focusSearch
        controller.onBack = state::back
        onDispose {
            controller.onSearch = null
            controller.onBack = null
        }
    }
    BackHandler(enabled = state.handlesBack) { state.back() }

    val holder = rememberSaveableStateHolder()
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val wide = maxWidth >= 840.dp
        val columns = when {
            maxWidth >= 1180.dp -> 3
            maxWidth >= 620.dp -> 2
            else -> 1
        }
        val screens: @Composable (Modifier) -> Unit = { modifier ->
            AnimatedContent(
                targetState = state.current,
                modifier = modifier,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(90)) },
                contentKey = { it.key },
                label = "screen",
            ) { entry ->
                holder.SaveableStateProvider(entry.key) {
                    when (val screen = entry.screen) {
                        Screen.Home -> HomeScreen(state, columns)
                        Screen.Glossary -> GlossaryScreen(state)
                        Screen.Saved -> SavedScreen(state)
                        Screen.About -> AboutScreen(state, state.library.bundle.version)
                        Screen.Sources -> SourcesScreen(state)
                        is Screen.CategoryPage -> CategoryScreen(state, screen.id)
                        is Screen.TopicPage -> TopicScreen(state, screen)
                    }
                }
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Tabs.forEach { tab ->
                        NavigationRailItem(
                            selected = state.currentTab == tab,
                            onClick = { state.switchTab(tab) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
                screens(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                screens(Modifier.weight(1f))
                // Reading pages get the full height; the tabs are one "back" away.
                if (state.current.screen in Tabs) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, windowInsets = WindowInsets(0, 0, 0, 0)) {
                        Tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = state.currentTab == tab,
                                onClick = { state.switchTab(tab) },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

private val Screen.label: String
    get() = when (this) {
        Screen.Home -> "Guide"
        Screen.Glossary -> "Glossary"
        Screen.Saved -> "Saved"
        else -> "About"
    }

private val Screen.icon: ImageVector
    get() = when (this) {
        Screen.Home -> GuideIcons.Guide
        Screen.Glossary -> GuideIcons.Glossary
        Screen.Saved -> GuideIcons.Bookmark
        else -> GuideIcons.Info
    }
