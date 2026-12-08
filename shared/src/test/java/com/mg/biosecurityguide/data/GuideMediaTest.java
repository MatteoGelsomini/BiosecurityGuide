package com.mg.biosecurityguide.data;

import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;

public class GuideMediaTest {
    @Test public void everyBundledIllustrationIsLocalIntactDecodableAndAttributed() throws Exception {
        GuideMedia media = GuideMedia.load(); Library library = Library.load();
        assertFalse(media.all().isEmpty());
        Set<String> sources = library.sources().keySet().stream().map(s -> s.file).collect(Collectors.toSet());
        Set<String> kinds = new HashSet<>();
        for (MediaAsset asset : media.all()) {
            String protocol = media.url(asset.id).getProtocol();
            assertTrue(protocol, protocol.equals("file") || protocol.equals("jar"));
            byte[] bytes;
            try (InputStream stream = media.open(asset.id)) { bytes = stream.readAllBytes(); }
            assertEquals(asset.sha256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
            assertArrayEquals(new byte[]{(byte)137,80,78,71,13,10,26,10}, Arrays.copyOf(bytes, 8));
            assertEquals(asset.width, ByteBuffer.wrap(bytes).getInt(16));
            assertEquals(asset.height, ByteBuffer.wrap(bytes).getInt(20));
            var decoded = ImageIO.read(new ByteArrayInputStream(bytes));
            assertNotNull(decoded); assertEquals(asset.width, decoded.getWidth()); assertEquals(asset.height, decoded.getHeight());
            assertFalse(asset.caption.isBlank()); assertFalse(asset.credit.isBlank()); assertFalse(asset.licence.isBlank());
            assertFalse(asset.sourcePage.isBlank()); assertTrue(asset.sourceFile, sources.contains(asset.sourceFile));
            kinds.add(asset.kind);
        }
        assertTrue(kinds.containsAll(Set.of("official-extract", "original-diagram", "generated-illustration")));
        assertThrows(IOException.class, () -> media.open("../outside"));
        assertThrows(IOException.class, () -> media.open("https://example.invalid/image.png"));
        assertThrows(IOException.class, () -> media.open("missing-illustration"));
    }

    @Test public void parserOnlyCreatesImagesForLocalSafeMediaIds() {
        Markdown.Block image = Markdown.parse("![Soil and roots](media:risk-material-examples)").get(0);
        assertEquals(Markdown.Kind.IMAGE, image.kind); assertEquals("risk-material-examples", image.target);
        assertEquals("Soil and roots", image.plainText());
        for (String target : List.of("https://example.invalid/image.png", "file:///tmp/image.png", "../image.png",
                "media:../image", "media:%2e%2e%2fimage", "media:folder/image", "media:with'quote", "media:bad--id")) {
            List<Markdown.Block> blocks = Markdown.parse("![Illustration](" + target + ")");
            assertTrue(target, blocks.stream().noneMatch(block -> block.kind == Markdown.Kind.IMAGE));
        }
    }

    @Test public void searchFindsAltTextAndManifestCaptionsInTheirGuideSection() {
        ContentBundle bundle = new ContentBundle(); Topic topic = new Topic();
        topic.id = "illustrated-guide"; topic.title = "Illustrated guide"; topic.category = "basics";
        topic.body = "## Examine the goods\n![Distinctive alt search phrase](media:risk-material-examples)";
        bundle.topics.add(topic); SearchIndex index = new SearchIndex(new Library(bundle));
        SearchIndex.Hit alt = index.search("distinctive alt").topics.get(0);
        assertEquals(topic.id, alt.topic.id); assertEquals("Examine the goods", alt.sectionTitle); assertEquals(0, alt.blockIndex);
        SearchIndex.Hit caption = index.search("roots threshold").topics.get(0);
        assertEquals(topic.id, caption.topic.id); assertTrue(caption.snippet.contains("threshold"));
        assertEquals(topic.id, index.search("material to notice").topics.get(0).topic.id);
    }
}
