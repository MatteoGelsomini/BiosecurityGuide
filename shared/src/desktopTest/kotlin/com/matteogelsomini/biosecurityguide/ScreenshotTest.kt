package com.matteogelsomini.biosecurityguide

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.matteogelsomini.biosecurityguide.data.ThemeMode
import com.matteogelsomini.biosecurityguide.ui.AppController
import com.matteogelsomini.biosecurityguide.ui.AppState
import com.matteogelsomini.biosecurityguide.ui.Screen
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Renders the real app off-screen at phone and desktop sizes. It is a smoke test (the app
 * must start and draw every main screen with the bundled content) and it leaves PNGs in
 * `shared/build/screenshots` for visual review.
 */
class ScreenshotTest {

    private val outDir = File(System.getProperty("screenshots.dir") ?: "build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, width: Int, height: Int, density: Float, configure: (AppState) -> Unit = {}) {
        var ready = false
        var appState: AppState? = null
        val scene = ImageComposeScene(width, height, Density(density)) {
            App(AppController()) { state ->
                state.store.updateTheme(ThemeMode.Light)
                configure(state)
                appState = state
                ready = true
            }
        }
        try {
            var time = 0L
            var image = scene.render(time)
            var settled = 0
            // Loading and searching run on background threads: keep drawing frames until done.
            while (time < 8_000 && settled < 12) {
                Thread.sleep(25)
                time += 25
                image = scene.render(time * 1_000_000)
                val current = appState
                val searchReady = current != null && (current.query.isBlank() ||
                    (!current.searching && current.results.query == current.query))
                if (ready && searchReady) settled++ else settled = 0
            }
            assertTrue(ready, "content did not load for $name")
            assertTrue(settled >= 12, "screen or search did not settle for $name")
            if (appState?.query?.isNotBlank() == true) {
                assertTrue(appState!!.results.topics.isNotEmpty(), "search did not return topics for $name")
            }
            val file = File(outDir, "$name.png")
            file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            assertTrue(file.length() > 10_000, "$name looks blank")
        } finally {
            scene.close()
        }
    }

    private fun AppState.firstTopic(category: String) = library.topicsIn(category).first().id

    @Test
    fun phone() {
        shoot("phone-home", 412 * 2, 892 * 2, 2f)
        shoot("phone-search", 412 * 2, 892 * 2, 2f) { it.query = "fumig" }
        shoot("phone-category", 412 * 2, 892 * 2, 2f) { it.open(Screen.CategoryPage(it.library.categories.first().id)) }
        shoot("phone-topic", 412 * 2, 892 * 2, 2f) { it.openTopic(it.firstTopic(it.library.categories.first().id)) }
        shoot("phone-glossary", 412 * 2, 892 * 2, 2f) { it.switchTab(Screen.Glossary) }
        shoot("phone-about-dark", 412 * 2, 892 * 2, 2f) { it.switchTab(Screen.About); it.store.updateTheme(ThemeMode.Dark) }
    }

    @Test
    fun desktop() {
        shoot("desktop-home", 1280, 800, 1f)
        shoot("desktop-search", 1280, 800, 1f) { it.query = "depot licence" }
        shoot("desktop-topic", 1280, 800, 1f) { it.openTopic(it.firstTopic(it.library.categories.first().id)) }
        shoot("desktop-topic-dark", 1280, 800, 1f) {
            it.openTopic(it.firstTopic(it.library.categories.first().id)); it.store.updateTheme(ThemeMode.Dark)
        }
    }
}
