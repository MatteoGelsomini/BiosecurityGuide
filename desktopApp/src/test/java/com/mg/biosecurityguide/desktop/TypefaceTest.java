package com.mg.biosecurityguide.desktop;

import org.junit.Test;
import static org.junit.Assert.*;
import java.awt.Font;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TypefaceTest {
    @Test public void theBundledFamilyIsUsedInAllFourStyles() {
        assertEquals("Roboto", Ui.family());
        for (int style : new int[]{Font.PLAIN, Font.BOLD, Font.ITALIC, Font.BOLD | Font.ITALIC}) assertEquals("Roboto", Ui.font(style, 14).getFamily());
        assertNotEquals(Ui.font(Font.PLAIN, 14).getFontName(), Ui.font(Font.BOLD, 14).getFontName());
    }

    /** A character missing from the typeface would be drawn as an empty box in the guide. */
    @Test public void everyCharacterOfTheBundledGuideAndQuizCanBeDrawn() throws Exception {
        Font font = Ui.font(Font.PLAIN, 14); Set<String> missing = new TreeSet<>();
        for (String file : new String[]{"content.json", "quiz.json"}) {
            String text;
            try (InputStream stream = com.mg.biosecurityguide.data.Library.class.getResourceAsStream("/biosecurity/files/" + file)) {
                assertNotNull(file, stream); text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            Matcher escape = Pattern.compile("\\\\u([0-9a-fA-F]{4})").matcher(text); StringBuilder decoded = new StringBuilder();
            while (escape.find()) escape.appendReplacement(decoded, Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(escape.group(1), 16))));
            escape.appendTail(decoded);
            decoded.codePoints().filter(c -> c >= 32 && !font.canDisplay(c)).forEach(c -> missing.add(String.format("U+%04X in %s", c, file)));
        }
        assertTrue("Not in the bundled typeface: " + missing, missing.isEmpty());
    }
}
