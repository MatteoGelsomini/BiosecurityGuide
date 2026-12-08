package com.mg.biosecurityguide.data;

import org.junit.Test;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import static org.junit.Assert.*;

public class LicenceNoticesTest {
    @Test public void allNamedNoticesLoadFromThePackagedResources() throws Exception {
        List<LicenceNotices.Notice> notices = LicenceNotices.all();
        assertEquals(Arrays.asList("mit", "cc-by", "third-party", "apache", "ofl"),
            notices.stream().map(n -> n.id).collect(Collectors.toList()));
        for (LicenceNotices.Notice notice : notices) {
            assertFalse(notice.title.endsWith(".txt"));
            assertFalse(notice.description.isEmpty());
            assertFalse(notice.icon.isEmpty());
            assertTrue(notice.read().length() > 1000);
        }
        assertTrue(LicenceNotices.find("mit").read().contains("THE SOFTWARE IS PROVIDED"));
        assertTrue(LicenceNotices.find("apache").read().contains("END OF TERMS AND CONDITIONS"));
        assertTrue(LicenceNotices.find("third-party").read().contains("FlatLaf"));
        assertTrue(LicenceNotices.find("third-party").read().contains("Roboto"));
        assertTrue(LicenceNotices.find("ofl").read().contains("The Roboto Project Authors"));
        assertTrue(LicenceNotices.find("ofl").read().contains("SIL OPEN FONT LICENSE Version 1.1"));
    }

    @Test public void creativeCommonsIncludesAttributionAndTheCompleteUnmodifiedOfficialText() throws Exception {
        String legalCode = Library.notice("CC-BY-4.0.txt");
        String combined = LicenceNotices.find("cc-by").read();
        assertTrue(combined.startsWith(Library.notice("CONTENT-LICENSE.txt")));
        assertTrue(combined.endsWith(legalCode));
        assertTrue(legalCode.contains("Section 8 -- Interpretation."));
        assertTrue(legalCode.contains("Creative Commons may be contacted at creativecommons.org."));
        byte[] bytes = legalCode.getBytes(StandardCharsets.UTF_8);
        assertEquals(18657, bytes.length);
        StringBuilder digest = new StringBuilder();
        for (byte value : MessageDigest.getInstance("SHA-256").digest(bytes)) digest.append(String.format("%02x", value & 0xff));
        assertEquals("9ba9550ad48438d0836ddab3da480b3b69ffa0aac7b7878b5a0039e7ab429411", digest.toString());
    }

    @Test public void legacyLinksResolveOnlyKnownLocalNotices() {
        assertSame(LicenceNotices.find("mit"), LicenceNotices.forLegacyFile("LICENSE.txt"));
        assertSame(LicenceNotices.find("cc-by"), LicenceNotices.forLegacyFile("CONTENT-LICENSE.txt"));
        assertSame(LicenceNotices.find("cc-by"), LicenceNotices.forLegacyFile("CC-BY-4.0.txt"));
        assertSame(LicenceNotices.find("third-party"), LicenceNotices.forLegacyFile("THIRD_PARTY_NOTICES.txt"));
        assertSame(LicenceNotices.find("apache"), LicenceNotices.forLegacyFile("APACHE-2.0.txt"));
        assertSame(LicenceNotices.find("ofl"), LicenceNotices.forLegacyFile("OFL-1.1.txt"));
        assertNull(LicenceNotices.find(null));
        assertNull(LicenceNotices.find("unknown"));
        assertNull(LicenceNotices.forLegacyFile(null));
        assertNull(LicenceNotices.forLegacyFile("../LICENSE.txt"));
        assertNull(LicenceNotices.forLegacyFile("https://example.invalid/notice"));
    }

    @Test public void rawResourceLookupRejectsUnknownPaths() {
        for (String name : Arrays.asList("../LICENSE.txt", "content.json", "https://example.invalid/notice")) {
            try { Library.notice(name); fail("Unexpected resource access"); }
            catch (IOException expected) { assertEquals("Unknown notice", expected.getMessage()); }
        }
    }
}
