package com.matteogelsomini.biosecurityguide.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The app's own icon set: 24 px grid, 2 px rounded strokes. */
object GuideIcons {
    val Search = stroke("search", "M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0 M21 21l-4.6-4.6")
    val Back = stroke("back", "M19 12H5 M12 19l-7-7 7-7")
    val Close = stroke("close", "M18 6L6 18 M6 6l12 12")
    val ChevronRight = stroke("chevron-right", "M9 18l6-6-6-6")
    val Bookmark = stroke("bookmark", BOOKMARK)
    val BookmarkFilled = stroke("bookmark-filled", BOOKMARK, filled = true)
    val Guide = stroke("guide", "M2 4h6a4 4 0 0 1 4 4v13a3 3 0 0 0-3-3H2z M22 4h-6a4 4 0 0 0-4 4v13a3 3 0 0 1 3-3h7z")
    val Glossary = stroke("glossary", "M4 19V6a2 2 0 0 1 2-2h13v13H6a2 2 0 0 0-2 2a2 2 0 0 0 2 2h13 M9 9h6 M9 13h4")
    val Info = stroke("info", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0 M12 16v-4.5 M12 8h.01")
    val Contents = stroke("contents", "M9 6h11 M9 12h11 M9 18h11 M4.5 6h.01 M4.5 12h.01 M4.5 18h.01")
    val External = stroke("external", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6 M15 3h6v6 M10 14L21 3")
    val History = stroke("history", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0 M12 7v5l3 2")
    val Shield = stroke("shield", "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z M9 12l2 2 4-4")
    val Badge = stroke("badge", "M5 9a7 7 0 1 0 14 0a7 7 0 1 0-14 0 M8.5 14.5L7 22l5-3 5 3-1.5-7.5 M9.5 9l1.8 1.8L14.8 7.4")
    val Layers = stroke("layers", "M12 2L2 7l10 5 10-5-10-5z M2 12l10 5 10-5 M2 17l10 5 10-5")
    val Bug = stroke("bug", "M8 6a4 4 0 0 1 8 0 M6 10h12v4a6 6 0 0 1-12 0z M12 10v10 M3 8l3 2 M21 8l-3 2 M3 21l3.6-3 M21 21l-3.6-3 M2.5 15H6 M18 15h3.5")
    val Flask = stroke("flask", "M9 3h6 M10 3v6L4.5 18.8a1.5 1.5 0 0 0 1.3 2.2h12.4a1.5 1.5 0 0 0 1.3-2.2L14 9V3 M7.6 14.5h8.8")
    val Warehouse = stroke("warehouse", "M3 21V8l9-5 9 5v13 M7 21v-8h10v8 M7 17h10")
    val Clipboard = stroke("clipboard", "M9 3h6v4H9z M9 5H6a1 1 0 0 0-1 1v14a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V6a1 1 0 0 0-1-1h-3 M9 12h6 M9 16h4")
    val Document = stroke("document", "M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z M14 3v5h5 M9 13h6 M9 17h6")

    fun forCategory(icon: String): ImageVector = when (icon) {
        "shield" -> Shield
        "badge" -> Badge
        "layers" -> Layers
        "bug" -> Bug
        "flask" -> Flask
        "warehouse" -> Warehouse
        "clipboard" -> Clipboard
        else -> Document
    }
}

private const val BOOKMARK = "M19 21l-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"

private fun stroke(name: String, pathData: String, filled: Boolean = false): ImageVector =
    ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()
