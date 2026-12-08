package com.matteogelsomini.biosecurityguide.platform

import java.awt.Desktop
import java.io.File
import java.net.URI

actual object Platform {
    private const val APP_DIR = "BiosecurityGuide"

    private val dataDir: File by lazy {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val home = System.getProperty("user.home")
        val base = when {
            os.contains("win") -> System.getenv("APPDATA")?.let(::File) ?: File(home, "AppData/Roaming")
            os.contains("mac") -> File(home, "Library/Application Support")
            else -> System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(home, ".local/share")
        }
        File(base, APP_DIR).apply { mkdirs() }
    }

    actual fun openUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        if (uri.scheme != "https" && uri.scheme != "http") return false
        runCatching {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri)
                return true
            }
        }
        // Some Linux desktops have no java.awt.Desktop integration.
        return runCatching { ProcessBuilder("xdg-open", uri.toString()).start() }.isSuccess
    }

    actual fun readUserFile(name: String): String? =
        File(dataDir, name).takeIf { it.isFile }?.runCatching { readText() }?.getOrNull()

    actual fun writeUserFile(name: String, text: String) {
        runCatching {
            val target = File(dataDir, name)
            val temp = File(dataDir, "$name.tmp")
            temp.writeText(text)
            if (!temp.renameTo(target)) target.writeText(text)
        }
    }
}
