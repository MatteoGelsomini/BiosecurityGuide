package com.matteogelsomini.biosecurityguide.data

/**
 * Parser for the small Markdown subset used by the content (see content/CONTENT_GUIDE.md):
 * `##`/`###` headings, paragraphs, bullet and numbered lists with one nested level, pipe
 * tables and blockquote callouts. Inline formatting is handled separately by [parseInline].
 */
sealed interface Block {
    data class Heading(val level: Int, val text: String) : Block
    data class Paragraph(val text: String) : Block
    data class ListBlock(val ordered: Boolean, val items: List<ListItem>) : Block
    data class Table(val header: List<String>, val rows: List<List<String>>) : Block
    data class Callout(val kind: CalloutKind, val blocks: List<Block>) : Block
}

data class ListItem(val text: String, val children: List<ListItem> = emptyList(), val number: Int? = null)

enum class CalloutKind(val label: String) {
    Note("Note"),
    Important("Important"),
    Tip("Tip"),
    Example("Example"),
}

private val orderedItem = Regex("^(\\d+)[.)]\\s+(.*)$")
private val bulletItem = Regex("^[-*•]\\s+(.*)$")
private val tableDivider = Regex("^\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)*\\|?$")

fun parseMarkdown(source: String): List<Block> {
    val lines = source.replace("\r\n", "\n").replace('\t', ' ').split('\n')
    val blocks = mutableListOf<Block>()
    var i = 0

    fun isBlockStart(line: String): Boolean {
        val t = line.trimStart()
        return t.startsWith("#") || t.startsWith(">") || t.startsWith("|") ||
            bulletItem.matches(t) || orderedItem.matches(t)
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> i++

            trimmed.startsWith("#") -> {
                val level = trimmed.takeWhile { it == '#' }.length
                blocks += Block.Heading(level.coerceIn(2, 3), trimmed.drop(level).trim().trimEnd('#').trim())
                i++
            }

            trimmed.startsWith(">") -> {
                val quoted = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoted += lines[i].trim().removePrefix(">").removePrefix(" ")
                    i++
                }
                blocks += parseCallout(quoted.joinToString("\n"))
            }

            trimmed.startsWith("|") && i + 1 < lines.size && tableDivider.matches(lines[i + 1].trim()) -> {
                val header = splitRow(trimmed)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    val cells = splitRow(lines[i].trim())
                    rows += List(header.size) { cells.getOrElse(it) { "" } }
                    i++
                }
                blocks += Block.Table(header, rows)
            }

            bulletItem.matches(trimmed) || orderedItem.matches(trimmed) -> {
                val ordered = orderedItem.matches(trimmed)
                val items = mutableListOf<ListItem>()
                while (i < lines.size) {
                    val raw = lines[i]
                    val t = raw.trim()
                    if (t.isEmpty()) {
                        // A blank line ends the list unless the next line continues it.
                        val next = lines.getOrNull(i + 1)?.trim().orEmpty()
                        if (bulletItem.matches(next) || orderedItem.matches(next)) { i++; continue }
                        break
                    }
                    val indent = raw.length - raw.trimStart().length
                    val bullet = bulletItem.matchEntire(t)
                    val number = orderedItem.matchEntire(t)
                    when {
                        (bullet != null || number != null) && indent >= 2 && items.isNotEmpty() -> {
                            val child = ListItem(
                                text = bullet?.groupValues?.get(1) ?: number!!.groupValues[2],
                                number = number?.groupValues?.get(1)?.toIntOrNull(),
                            )
                            items[items.lastIndex] = items.last().let { it.copy(children = it.children + child) }
                        }
                        bullet != null && !ordered -> items += ListItem(bullet.groupValues[1])
                        number != null && ordered -> items += ListItem(number.groupValues[2], number = number.groupValues[1].toIntOrNull())
                        bullet != null || number != null -> break // list type changed: start a new list
                        t.startsWith("#") || t.startsWith(">") || t.startsWith("|") -> break
                        items.isNotEmpty() -> {
                            // Continuation line of the previous item (or of its last child).
                            val last = items.last()
                            items[items.lastIndex] = if (indent >= 4 && last.children.isNotEmpty()) {
                                val child = last.children.last()
                                last.copy(children = last.children.dropLast(1) + child.copy(text = child.text + " " + t))
                            } else {
                                last.copy(text = last.text + " " + t)
                            }
                        }
                        else -> break
                    }
                    i++
                }
                blocks += Block.ListBlock(ordered, items)
            }

            else -> {
                val text = StringBuilder(trimmed)
                i++
                while (i < lines.size && lines[i].isNotBlank() && !isBlockStart(lines[i])) {
                    text.append(' ').append(lines[i].trim())
                    i++
                }
                blocks += Block.Paragraph(text.toString())
            }
        }
    }
    return blocks
}

private fun parseCallout(text: String): Block.Callout {
    val match = Regex("^\\*\\*(Note|Important|Tip|Example|Warning)\\s*:?\\*\\*\\s*:?\\s*", RegexOption.IGNORE_CASE).find(text.trimStart())
    val kind = when (match?.groupValues?.get(1)?.lowercase()) {
        "important", "warning" -> CalloutKind.Important
        "tip" -> CalloutKind.Tip
        "example" -> CalloutKind.Example
        else -> CalloutKind.Note
    }
    val body = if (match != null) text.trimStart().substring(match.range.last + 1) else text
    return Block.Callout(kind, parseMarkdown(body))
}

private fun splitRow(row: String): List<String> {
    val cells = mutableListOf<String>()
    val current = StringBuilder()
    var inCode = false
    var k = 0
    val inner = row.trim().removePrefix("|").let { if (it.endsWith("|") && !it.endsWith("\\|")) it.dropLast(1) else it }
    while (k < inner.length) {
        val c = inner[k]
        when {
            c == '\\' && k + 1 < inner.length && inner[k + 1] == '|' -> { current.append('|'); k++ }
            c == '`' -> { inCode = !inCode; current.append(c) }
            c == '|' && !inCode -> { cells += current.toString().trim(); current.clear() }
            else -> current.append(c)
        }
        k++
    }
    cells += current.toString().trim()
    return cells
}

/** Inline formatting: bold, italic, code and links. */
sealed interface Inline {
    data class Text(val text: String, val bold: Boolean = false, val italic: Boolean = false, val code: Boolean = false) : Inline
    data class Link(val target: String, val content: List<Text>) : Inline
}

fun parseInline(source: String): List<Inline> {
    val out = mutableListOf<Inline>()
    parseInlineInto(source, bold = false, italic = false, out = out, allowLinks = true)
    return out
}

private fun parseInlineInto(source: String, bold: Boolean, italic: Boolean, out: MutableList<Inline>, allowLinks: Boolean) {
    val plain = StringBuilder()
    fun flush() {
        if (plain.isNotEmpty()) {
            out += Inline.Text(plain.toString(), bold, italic)
            plain.clear()
        }
    }
    var i = 0
    while (i < source.length) {
        val c = source[i]
        when {
            c == '\\' && i + 1 < source.length && source[i + 1] in "*_`[]()|\\" -> { plain.append(source[i + 1]); i += 2 }

            c == '`' -> {
                val end = source.indexOf('`', i + 1)
                if (end > i) {
                    flush(); out += Inline.Text(source.substring(i + 1, end), bold, italic, code = true); i = end + 1
                } else { plain.append(c); i++ }
            }

            c == '[' && allowLinks -> {
                val close = matchingBracket(source, i)
                if (close > 0 && close + 1 < source.length && source[close + 1] == '(') {
                    val endParen = source.indexOf(')', close + 2)
                    if (endParen > 0) {
                        flush()
                        val inner = mutableListOf<Inline>()
                        parseInlineInto(source.substring(i + 1, close), bold, italic, inner, allowLinks = false)
                        out += Inline.Link(source.substring(close + 2, endParen).trim(), inner.filterIsInstance<Inline.Text>())
                        i = endParen + 1
                        continue
                    }
                }
                plain.append(c); i++
            }

            c == '*' && source.startsWith("**", i) -> {
                val end = source.indexOf("**", i + 2)
                if (end > i + 2) {
                    flush(); parseInlineInto(source.substring(i + 2, end), true, italic, out, allowLinks); i = end + 2
                } else { plain.append(c); i++ }
            }

            (c == '*' || c == '_') && isEmphasisOpen(source, i) -> {
                val end = emphasisClose(source, i)
                if (end > i + 1) {
                    flush(); parseInlineInto(source.substring(i + 1, end), bold, true, out, allowLinks); i = end + 1
                } else { plain.append(c); i++ }
            }

            else -> { plain.append(c); i++ }
        }
    }
    flush()
}

private fun matchingBracket(source: String, open: Int): Int {
    var depth = 0
    for (k in open until source.length) {
        when (source[k]) {
            '[' -> depth++
            ']' -> { depth--; if (depth == 0) return k }
        }
    }
    return -1
}

/** `*` or `_` opens emphasis only at a word start, so "5 * 3" and "snake_case" stay literal. */
private fun isEmphasisOpen(source: String, i: Int): Boolean {
    val next = source.getOrNull(i + 1) ?: return false
    val prev = source.getOrNull(i - 1)
    return !next.isWhitespace() && next != source[i] && (prev == null || !prev.isLetterOrDigit())
}

private fun emphasisClose(source: String, open: Int): Int {
    val marker = source[open]
    var k = open + 1
    while (k < source.length) {
        if (source[k] == marker && !source[k - 1].isWhitespace() && source.getOrNull(k + 1)?.isLetterOrDigit() != true &&
            !(marker == '*' && (source.getOrNull(k + 1) == '*' || source[k - 1] == '*'))
        ) return k
        k++
    }
    return -1
}

/** Plain text of a Markdown fragment, for search and snippets. */
fun stripInline(source: String): String =
    parseInline(source).joinToString("") { part ->
        when (part) {
            is Inline.Text -> part.text
            is Inline.Link -> part.content.joinToString("") { it.text }
        }
    }

fun Block.plainText(): String = when (this) {
    is Block.Heading -> stripInline(text)
    is Block.Paragraph -> stripInline(text)
    is Block.ListBlock -> items.joinToString(" ") { item ->
        (listOf(item.text) + item.children.map { it.text }).joinToString(" ") { stripInline(it) }
    }
    is Block.Table -> (listOf(header) + rows).joinToString(" ") { row -> row.joinToString(" ") { stripInline(it) } }
    is Block.Callout -> blocks.joinToString(" ") { it.plainText() }
}
