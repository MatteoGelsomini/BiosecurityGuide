package com.matteogelsomini.biosecurityguide

import com.matteogelsomini.biosecurityguide.data.ContentBundle
import com.matteogelsomini.biosecurityguide.data.Library
import com.matteogelsomini.biosecurityguide.data.SearchIndex
import com.matteogelsomini.biosecurityguide.resources.Res
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BundledContentTest {
    @Test
    fun actualBundleSupportsCoordinatorQueriesAndAllCategories() = runBlocking {
        val bundle = Json.decodeFromString<ContentBundle>(Res.readBytes("files/content.json").decodeToString())
        val library = Library(bundle)
        val index = SearchIndex(library)
        assertEquals(setOf("basics", "aa-program", "aa-classes", "customs", "pests", "treatments", "records"),
            library.categories.map { it.id }.toSet())
        for ((query, id) in listOf(
            "s77g" to "customs-depot-licence-s77g",
            "s79" to "customs-warehouse-licence-s79",
            "class 2.41" to "aa-class-2-4-1",
            "class 2.4.1" to "aa-class-2-4-1",
            "class 7.10" to "aa-class-7-10",
        )) {
            assertTrue(index.search(query).topics.take(5).any { it.topic.id == id }, "$query must find $id")
        }
        assertTrue(index.search("fumig").topics.isNotEmpty())
        val ids = library.topics.map { it.id }.toSet()
        library.topics.forEach { topic ->
            assertTrue(topic.related.all { it in ids }, topic.id)
            assertTrue(topic.sources.isNotEmpty(), topic.id)
            topic.sources.forEach { source ->
                assertTrue(source.file.isNotBlank() && !source.file.startsWith('/'), topic.id)
                assertTrue(source.file.split('/').none { it.lowercase() in setOf("certs", "certificates", "..") }, topic.id)
            }
        }
        assertEquals(library.sources.size, library.sources.map { it.first.identity }.distinct().size)
    }
}
