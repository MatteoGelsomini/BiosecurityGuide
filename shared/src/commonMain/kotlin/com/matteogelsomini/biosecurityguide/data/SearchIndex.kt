package com.matteogelsomini.biosecurityguide.data

/** A topic matched by a search, with the section that matched best. */
data class TopicHit(
    val topic: Topic,
    /** Index of the section heading in the topic's parsed blocks, or -1 for the top of the page. */
    val blockIndex: Int,
    val sectionTitle: String?,
    val snippet: String,
    val score: Int,
)

data class SearchResults(
    val query: String,
    /** Normalised query words, for highlighting. */
    val terms: List<String>,
    val topics: List<TopicHit>,
    val glossary: List<GlossaryEntry>,
) {
    val isEmpty: Boolean get() = topics.isEmpty() && glossary.isEmpty()

    companion object {
        val None = SearchResults("", emptyList(), emptyList(), emptyList())
    }
}

/**
 * In-memory search over the bundled content. Every query word must match somewhere in a
 * topic; words match from the start of a word, so results update usefully while typing
 * ("fumig" finds "fumigation"). Titles and keywords outrank headings, which outrank body text.
 */
class SearchIndex(library: Library) {

    private class Section(val blockIndex: Int, val title: String?, val titleNorm: String, val text: String, val textNorm: String)

    private class Doc(
        val topic: Topic,
        val titleNorm: String,
        val keywordsNorm: List<String>,
        val summaryNorm: String,
        val contextNorm: String,
        val sections: List<Section>,
    )

    private class Term(val entry: GlossaryEntry, val termNorm: String, val abbrNorm: String, val definitionNorm: String)

    private val docs: List<Doc> = library.topics.map { topic ->
        val sections = mutableListOf<Section>()
        var title: String? = null
        var blockIndex = -1
        val text = StringBuilder()
        fun close() {
            if (title != null || text.isNotBlank()) {
                val body = text.toString().trim()
                sections += Section(blockIndex, title, normalize(title.orEmpty()), body, normalize(body))
            }
            text.clear()
        }
        parseMarkdown(topic.body).forEachIndexed { index, block ->
            if (block is Block.Heading) {
                close()
                title = stripInline(block.text)
                blockIndex = index
            } else {
                text.append(block.plainText()).append("  ")
            }
        }
        close()
        Doc(
            topic = topic,
            titleNorm = normalize(topic.title),
            keywordsNorm = topic.keywords.map(::normalize),
            summaryNorm = normalize(topic.summary),
            contextNorm = normalize(topic.group + " " + library.category(topic.category)?.title.orEmpty()),
            sections = sections,
        )
    }

    private val terms: List<Term> = library.glossary.map {
        Term(it, normalize(it.term), normalize(it.abbr), normalize(it.definition))
    }

    fun search(query: String, limit: Int = 40): SearchResults {
        val words = tokenize(query)
        if (words.isEmpty()) return SearchResults(query, emptyList(), emptyList(), emptyList())
        val phrase = words.joinToString(" ")

        val hits = docs.mapNotNull { doc -> score(doc, words, phrase) }
            .sortedWith(compareByDescending<TopicHit> { it.score }.thenBy { it.topic.title })
            .take(limit)

        val glossary = terms.mapNotNull { term ->
            var total = 0
            for (word in words) {
                val s = maxOf(
                    if (term.abbrNorm == word) 200 else 0,
                    matchScore(term.termNorm, word, whole = 120, prefix = 80),
                    matchScore(term.abbrNorm, word, whole = 150, prefix = 90),
                )
                if (s == 0) return@mapNotNull null
                total += s
            }
            if (term.termNorm == phrase) total += 200
            term.entry to total
        }.sortedWith(compareByDescending<Pair<GlossaryEntry, Int>> { it.second }.thenBy { it.first.term })
            .take(8)
            .map { it.first }

        return SearchResults(query, words, hits, glossary)
    }

    private fun score(doc: Doc, words: List<String>, phrase: String): TopicHit? {
        var total = 0
        val sectionScores = IntArray(doc.sections.size)
        for (word in words) {
            var best = maxOf(
                matchScore(doc.titleNorm, word, whole = 120, prefix = 80),
                matchScore(doc.summaryNorm, word, whole = 30, prefix = 20),
                matchScore(doc.contextNorm, word, whole = 20, prefix = 14),
            )
            for (keyword in doc.keywordsNorm) {
                val s = if (keyword == word) 90 else matchScore(keyword, word, whole = 60, prefix = 45)
                if (s > best) best = s
            }
            var bodyBest = 0
            doc.sections.forEachIndexed { index, section ->
                val heading = matchScore(section.titleNorm, word, whole = 40, prefix = 28)
                val count = countMatches(section.textNorm, word, max = 5)
                val s = heading + if (count > 0) 8 + count * 2 else 0
                sectionScores[index] += s
                if (s > bodyBest) bodyBest = s
            }
            best = maxOf(best, bodyBest)
            if (best == 0) return null
            total += best
        }
        if (words.size > 1) {
            if (doc.titleNorm.contains(phrase)) total += 150
            else if (doc.keywordsNorm.any { it.contains(phrase) }) total += 100
        } else if (doc.titleNorm == phrase || doc.keywordsNorm.any { it == phrase }) {
            total += 60
        }

        var sectionIndex = -1
        var sectionBest = 0
        doc.sections.forEachIndexed { index, section ->
            var s = sectionScores[index]
            if (words.size > 1 && s > 0 && section.textNorm.contains(phrase)) s += 25
            if (s > sectionBest) { sectionBest = s; sectionIndex = index }
        }
        if (words.size > 1 && sectionIndex >= 0 && doc.sections[sectionIndex].textNorm.contains(phrase)) total += 25

        val section = doc.sections.getOrNull(sectionIndex)
        val snippet = section?.let { snippet(it, words) } ?: doc.topic.summary
        return TopicHit(
            topic = doc.topic,
            blockIndex = section?.blockIndex ?: -1,
            sectionTitle = section?.title,
            snippet = snippet.ifBlank { doc.topic.summary },
            score = total,
        )
    }

    private fun snippet(section: Section, words: List<String>): String {
        val at = words.map { findWord(section.textNorm, it, 0) }.filter { it >= 0 }.minOrNull()
            ?: return section.text.take(SNIPPET_LENGTH).let { if (section.text.length > it.length) it.trimEnd() + "…" else it }
        var start = (at - SNIPPET_LENGTH / 3).coerceAtLeast(0)
        if (start > 0) {
            val space = section.text.indexOf(' ', start)
            if (space in 0 until at) start = space + 1
        }
        var end = (start + SNIPPET_LENGTH).coerceAtMost(section.text.length)
        if (end < section.text.length) {
            val space = section.text.lastIndexOf(' ', end)
            if (space > at) end = space
        }
        return (if (start > 0) "…" else "") + section.text.substring(start, end).trim() + (if (end < section.text.length) "…" else "")
    }

    companion object {
        private const val SNIPPET_LENGTH = 150

        /**
         * Lowercases and blanks out punctuation, one character for one character so that
         * offsets in the normalised text are valid in the original. Dots between digits are
         * kept so class numbers such as "2.4.1" stay searchable.
         */
        fun normalize(text: String): String {
            val out = CharArray(text.length)
            for (i in text.indices) {
                val c = text[i]
                out[i] = when {
                    c.isLetterOrDigit() -> c.lowercaseChar()
                    c == '.' && i > 0 && i + 1 < text.length && text[i - 1].isDigit() && text[i + 1].isDigit() -> '.'
                    else -> ' '
                }
            }
            return String(out)
        }

        fun tokenize(query: String): List<String> =
            normalize(query.trim()).split(' ').filter { it.isNotEmpty() }.map { word ->
                // "s77g" and "s79" are how people write section numbers: search for the number.
                Regex("^s(\\d+[a-z]{0,3})$").matchEntire(word)?.groupValues?.get(1) ?: word
            }.distinct().take(8)

        /** Position of [word] at the start of a word in [text], or -1. */
        fun findWord(text: String, word: String, from: Int): Int {
            var index = text.indexOf(word, from)
            while (index >= 0) {
                if (index == 0 || !text[index - 1].isLetterOrDigit() && !(text[index - 1] == '.' && word[0].isDigit())) return index
                index = text.indexOf(word, index + 1)
            }
            return -1
        }

        private fun isWholeWordAt(text: String, word: String, index: Int): Boolean {
            val after = text.getOrNull(index + word.length) ?: return true
            if (after.isLetterOrDigit()) return false
            return !(after == '.' && text.getOrNull(index + word.length + 1)?.isDigit() == true)
        }

        private fun matchScore(text: String, word: String, whole: Int, prefix: Int): Int {
            if (text.isEmpty()) return 0
            var index = findWord(text, word, 0)
            var best = 0
            while (index >= 0) {
                if (isWholeWordAt(text, word, index)) return whole
                // One- and two-character fragments only count as whole words ("a", "5", "mb").
                if (word.length > 1) best = prefix
                index = findWord(text, word, index + 1)
            }
            return best
        }

        private fun countMatches(text: String, word: String, max: Int): Int {
            var count = 0
            var index = findWord(text, word, 0)
            while (index >= 0 && count < max) {
                if (word.length > 2 || isWholeWordAt(text, word, index)) count++
                index = findWord(text, word, index + 1)
            }
            return count
        }
    }
}
