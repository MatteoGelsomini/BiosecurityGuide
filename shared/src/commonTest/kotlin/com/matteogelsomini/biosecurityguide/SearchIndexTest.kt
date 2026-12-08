package com.matteogelsomini.biosecurityguide

import com.matteogelsomini.biosecurityguide.data.Category
import com.matteogelsomini.biosecurityguide.data.ContentBundle
import com.matteogelsomini.biosecurityguide.data.GlossaryEntry
import com.matteogelsomini.biosecurityguide.data.Library
import com.matteogelsomini.biosecurityguide.data.SearchIndex
import com.matteogelsomini.biosecurityguide.data.Topic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchIndexTest {

    private fun topic(id: String, title: String, body: String, keywords: List<String> = emptyList()) =
        Topic(id = id, title = title, category = "aa-classes", group = "g", summary = "Summary of $title", keywords = keywords, body = body)

    private val index = SearchIndex(
        Library(
            ContentBundle(
                categories = listOf(Category("aa-classes", "AA classes")),
                topics = listOf(
                    topic("aa-class-7-1", "Class 7.1 — Aquarium fish", "## Scope\nFish are held in tanks."),
                    topic("aa-class-7-10", "Class 7.10 — Laboratory animals", "## Scope\nAnimals are held securely."),
                    topic(
                        "aa-class-1-1", "Class 1.1 — Sea and air freight depot (unrestricted)",
                        "## Scope\nReceipt and storage of cargo.\n\n## Waste\nDunnage must be fumigated or destroyed within 48 hours.",
                        keywords = listOf("CFS", "depot"),
                    ),
                    topic("customs-depot", "Depot licences (s 77G)", "## What it is\nA depot licence under section 77G of the Customs Act 1901."),
                ),
                glossary = listOf(GlossaryEntry(term = "Biosecurity industry participant", abbr = "BIP", definition = "Holder of an approved arrangement.")),
            )
        )
    )

    @Test
    fun exactClassNumberBeatsLongerNumber() {
        assertEquals(listOf("aa-class-7-1", "aa-class-7-10"), index.search("7.1").topics.map { it.topic.id })
        assertEquals(listOf("aa-class-7-10"), index.search("class 7.10").topics.map { it.topic.id })
    }

    @Test
    fun matchesWhileTyping() {
        assertEquals("aa-class-1-1", index.search("fumig").topics.single().topic.id)
        assertEquals("aa-class-7-1", index.search("aqua").topics.first().topic.id)
    }

    @Test
    fun pointsAtTheMatchingSection() {
        val hit = index.search("dunnage 48 hours").topics.single()
        assertEquals("Waste", hit.sectionTitle)
        assertTrue(hit.snippet.contains("48 hours"))
    }

    @Test
    fun keywordsAndSectionNumbers() {
        assertEquals("aa-class-1-1", index.search("cfs").topics.first().topic.id)
        assertEquals("customs-depot", index.search("s77g").topics.first().topic.id)
        assertEquals("customs-depot", index.search("depot licence").topics.first().topic.id)
    }

    @Test
    fun everyWordMustMatch() {
        assertTrue(index.search("aquarium fumigation").topics.isEmpty())
        assertTrue(index.search("   ").isEmpty)
        assertEquals("? /", index.search("? /").query)
        assertTrue(index.search("? /").isEmpty)
    }

    @Test
    fun findsGlossaryByAbbreviation() {
        assertEquals("Biosecurity industry participant", index.search("bip").glossary.single().term)
        assertEquals("Biosecurity industry participant", index.search("industry part").glossary.single().term)
    }
}
