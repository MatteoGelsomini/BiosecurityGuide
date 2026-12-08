package com.matteogelsomini.biosecurityguide.data

import kotlinx.serialization.Serializable

@Serializable
data class ContentBundle(
    val version: String = "",
    val commit: String = "development",
    val snapshotDate: String = "",
    val categories: List<Category> = emptyList(),
    val topics: List<Topic> = emptyList(),
    val glossary: List<GlossaryEntry> = emptyList(),
)

@Serializable
data class Category(
    val id: String,
    val title: String,
    val description: String = "",
    val icon: String = "",
)

@Serializable
data class Topic(
    val id: String,
    val title: String,
    val category: String,
    val group: String = "",
    val order: Int = 0,
    val summary: String = "",
    val keywords: List<String> = emptyList(),
    val sources: List<Source> = emptyList(),
    val related: List<String> = emptyList(),
    val body: String = "",
)

@Serializable
data class Source(
    val title: String,
    val publisher: String = "",
    val version: String = "",
    val date: String = "",
    val url: String = "",
    val licence: String = "",
    val file: String = "",
) {
    val identity: String
        get() = listOf(file.ifBlank { "$publisher|$title" }.trim().lowercase(), version, date).joinToString("|")

    /** "Version 6.0 · December 2025", leaving out whatever the document does not print. */
    val edition: String
        get() = listOfNotNull(
            version.takeIf { it.isNotBlank() }?.let { if (it.first().isDigit()) "Version $it" else it },
            date.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
}

@Serializable
data class GlossaryEntry(
    val term: String,
    val abbr: String = "",
    val definition: String,
    val source: String = "",
    val topics: List<String> = emptyList(),
)

/** Read-only view of the bundled content with the lookups the UI needs. */
class Library(val bundle: ContentBundle) {
    val categories: List<Category> get() = bundle.categories
    val topics: List<Topic> get() = bundle.topics
    val glossary: List<GlossaryEntry> get() = bundle.glossary

    private val byId = bundle.topics.associateBy { it.id }
    private val byCategory = bundle.topics.groupBy { it.category }
    private val categoryById = bundle.categories.associateBy { it.id }

    fun topic(id: String): Topic? = byId[id]

    fun category(id: String): Category? = categoryById[id]

    fun topicsIn(categoryId: String): List<Topic> = byCategory[categoryId].orEmpty()

    /** Topics of a category split by group, groups in natural order ("2 — Storage" before "10 — …"). */
    fun groupsIn(categoryId: String): List<Pair<String, List<Topic>>> =
        topicsIn(categoryId)
            .groupBy { it.group }
            .map { (group, items) -> group to items.sortedWith(compareBy({ it.order }, { it.title })) }
            .sortedWith(compareBy({ leadingNumber(it.first) ?: Int.MAX_VALUE }, { it.second.minOf { t -> t.order } }))

    /** Every distinct source document cited by at least one topic. */
    val sources: List<Pair<Source, List<Topic>>> by lazy {
        bundle.topics
            .flatMap { topic -> topic.sources.map { it to topic } }
            .groupBy({ it.first.identity }, { it })
            .map { (_, pairs) -> pairs.first().first to pairs.map { it.second }.distinctBy { it.id } }
            .sortedBy { it.first.title.lowercase() }
    }

    private fun leadingNumber(text: String): Int? =
        text.takeWhile { it.isDigit() }.takeIf { it.isNotEmpty() }?.toIntOrNull()
}
