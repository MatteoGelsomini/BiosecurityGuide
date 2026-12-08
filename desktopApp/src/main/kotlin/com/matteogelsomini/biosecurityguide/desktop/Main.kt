package com.matteogelsomini.biosecurityguide.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.runtime.remember
import com.matteogelsomini.biosecurityguide.App
import com.matteogelsomini.biosecurityguide.ui.AppController

fun main() = application {
    val controller = remember { AppController() }
    Window(
        onCloseRequest = ::exitApplication,
        title = "Biosecurity Guide",
        state = rememberWindowState(width = 1100.dp, height = 800.dp),
        onPreviewKeyEvent = { event ->
            when {
                event.type != KeyEventType.KeyDown -> false
                event.isCtrlPressed && (event.key == Key.F || event.key == Key.K) -> {
                    controller.focusSearch()
                    true
                }
                event.key == Key.Escape || (event.isAltPressed && event.key == Key.DirectionLeft) -> controller.goBack()
                else -> false
            }
        },
    ) {
        App(controller)
    }
}
