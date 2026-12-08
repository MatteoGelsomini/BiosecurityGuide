package com.mg.biosecurityguide.data;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class MarkdownTest {
    @Test public void headingsWrappedParagraphsAndNestedLists() {
        List<Markdown.Block> blocks = Markdown.parse("## At a glance\nFirst line\ncontinues here.\n\n- one\n  - nested a\n  - nested b\n- two\n  wrapped\n\n1. step\n2. next");
        assertEquals(4, blocks.size()); assertEquals("At a glance", blocks.get(0).text);
        assertEquals("First line continues here.", blocks.get(1).text);
        assertFalse(blocks.get(2).ordered); assertEquals("nested b", blocks.get(2).items.get(0).children.get(1).text);
        assertEquals("two wrapped", blocks.get(2).items.get(1).text);
        assertTrue(blocks.get(3).ordered); assertEquals(Integer.valueOf(2), blocks.get(3).items.get(1).number);
    }
    @Test public void tablesCalloutsEscapedAndCodePipes() {
        List<Markdown.Block> blocks = Markdown.parse("| Record | How long |\n| --- | --- |\n| A\\|B | `x|y` |\n| Only one cell |\n\n> **Important:** Seals must stay intact\n> until directed.");
        assertEquals(Arrays.asList("A|B", "`x|y`"), blocks.get(0).rows.get(1));
        assertEquals(Arrays.asList("Only one cell", ""), blocks.get(0).rows.get(2));
        assertEquals("Important", blocks.get(1).label); assertEquals("Seals must stay intact until directed.", blocks.get(1).children.get(0).text);
    }
    @Test public void inlineFormattingAndLinkTargets() {
        List<Markdown.Inline> parts = Markdown.inline("You **must** keep *all* records, see [audits](topic:aa-audits) and `s 77G`.");
        assertTrue(parts.get(1).bold); assertEquals("must", parts.get(1).text); assertTrue(parts.get(3).italic);
        assertEquals("topic:aa-audits", parts.get(5).target); assertTrue(parts.get(7).code);
        assertEquals("nested label", Markdown.stripInline("[nested **label**](topic:example)"));
    }
    @Test public void literalMarkersAreNotLost() {
        assertEquals("5 * 3 = 15 and snake_case stay", Markdown.stripInline("5 * 3 = 15 and snake_case stay"));
        assertEquals("a [b] c", Markdown.stripInline("a [b] c"));
        assertEquals("*literal*", Markdown.stripInline("\\*literal\\*"));
    }
}
