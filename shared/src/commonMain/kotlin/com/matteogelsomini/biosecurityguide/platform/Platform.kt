package com.matteogelsomini.biosecurityguide.platform

/** The few things the shared code needs from the host platform. */
expect object Platform {
    /** Opens a web link in the user's browser. Returns false if nothing could handle it. */
    fun openUrl(url: String): Boolean

    /** Reads a small text file from the app's private data folder, or null if it does not exist. */
    fun readUserFile(name: String): String?

    fun writeUserFile(name: String, text: String)
}
