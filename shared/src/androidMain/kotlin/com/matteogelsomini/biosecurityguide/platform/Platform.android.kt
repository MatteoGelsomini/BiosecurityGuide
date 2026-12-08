package com.matteogelsomini.biosecurityguide.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File

actual object Platform {
    private lateinit var appContext: Context

    /** Must be called once from the launcher activity before the UI starts. */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    actual fun openUrl(url: String): Boolean = try {
        require(Uri.parse(url).scheme in setOf("https", "http"))
        appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }

    actual fun readUserFile(name: String): String? =
        File(appContext.filesDir, name).takeIf { it.isFile }?.runCatching { readText() }?.getOrNull()

    actual fun writeUserFile(name: String, text: String) {
        runCatching {
            val target = File(appContext.filesDir, name)
            val temp = File(appContext.filesDir, "$name.tmp")
            temp.writeText(text)
            if (!temp.renameTo(target)) target.writeText(text)
        }
    }
}
