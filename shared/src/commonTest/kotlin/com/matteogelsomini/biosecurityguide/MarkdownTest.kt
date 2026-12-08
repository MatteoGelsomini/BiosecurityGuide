package com.matteogelsomini.biosecurityguide

import com.matteogelsomini.biosecurityguide.data.Block
import com.matteogelsomini.biosecurityguide.data.CalloutKind
import com.matteogelsomini.biosecurityguide.data.Inline
import com.matteogelsomini.biosecurityguide.data.parseInline
import com.matteogelsomini.biosecurityguide.data.parseMarkdown
import com.matteogelsomini.biosecurityguide.data.stripInline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MarkdownTest {

    @Test
    fun parsesHeadingsParagraphsAndLists() {
        val blocks = parseMarkdown(
            """
            ## At a glance
            First line
            continues here.

            - one
              - nested a
              - nested b
            - two
              wrapped

            1. step
            2. next
            """.trimIndent()
        )
        assertEquals(4, blocks.size)
        assertEquals(Block.Heading(2, "At a glance"), blocks[0])
        assertEquals(Block.Paragraph("First line continues here."), blocks[1])
        val bullets = assertIs<Block.ListBlock>(blocks[2])
        assertEquals(false, bullets.ordered)
        assertEquals(listOf("one", "two wrapped"), bullets.items.map { it.text })
        assertEquals(listOf("nested a", "nested b"), bullets.items[0].children.map { it.text })
        val steps = assertIs<Block.ListBlock>(blocks[3])
        assertTrue(steps.ordered)
        assertEquals(listOf(1, 2), steps.items.map { it.number })
    }

    @Test
    fun parsesTablesAndCallouts() {
        val blocks = parseMarkdown(
            """
            | Record | How long |
            | --- | --- |
            | Site map | 18 months |
            | Only one cell |

            > **Important:** Seals must stay intact
            > until directed.
            """.trimIndent()
        )
        val table = assertIs<Block.Table>(blocks[0])
        assertEquals(listOf("Record", "How long"), table.header)
        assertEquals(listOf(listOf("Site map", "18 months"), listOf("Only one cell", "")), table.rows)
        val callout = assertIs<Block.Callout>(blocks[1])
        assertEquals(CalloutKind.Important, callout.kind)
        assertEquals(Block.Paragraph("Seals must stay intact until directed."), callout.blocks.single())
    }

    @Test
    fun parsesInlineFormatting() {
        val parts = parseInline("You **must** keep *all* records, see [audits](topic:aa-audits) and `s 77G`.")
        assertEquals(Inline.Text("must", bold = true), parts[1])
        assertEquals(Inline.Text("all", italic = true), parts[3])
        val link = assertIs<Inline.Link>(parts[5])
        assertEquals("topic:aa-audits", link.target)
        assertEquals("audits", link.content.single().text)
        assertEquals(Inline.Text("s 77G", code = true), parts[7])
    }

    @Test
    fun leavesLoneMarkersAlone() {
        assertEquals("5 * 3 = 15 and snake_case stay", stripInline("5 * 3 = 15 and snake_case stay"))
        assertEquals("a [b] c", stripInline("a [b] c"))
    }
}
