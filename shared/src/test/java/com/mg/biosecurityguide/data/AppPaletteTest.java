package com.mg.biosecurityguide.data;

import org.junit.Test;

import static org.junit.Assert.*;

public class AppPaletteTest {
    @Test public void acceptsOnlySixDigitRgbAndCanonicalisesForStorage() {
        for (String value : new String[] {"#00aE6f", " 00aE6f "}) {
            assertTrue(AppPalette.isHexColour(value));
            assertEquals("#00AE6F", AppPalette.canonicalHex(value));
        }
        for (String value : new String[] {null, "", "#ABC", "#000000ff", "+00000", "red", "##00000"}) {
            assertFalse(AppPalette.isHexColour(value));
        }
    }

    @Test public void presetsAreDistinctAndUnknownNamesUseOriginalColours() {
        for (boolean dark : new boolean[]{false, true}) {
            AppPalette original = AppPalette.resolve("Eucalyptus", null, null, dark);
            assertEquals(dark ? 0xff0f1412 : 0xfff6f4ee, original.background);
            assertEquals(original.accent, AppPalette.resolve("missing", null, null, dark).accent);
            java.util.Set<Integer> accents = new java.util.HashSet<>();
            for (String name : AppPalette.PRESETS) {
                AppPalette palette = AppPalette.resolve(name, null, null, dark);
                assertTrue(accents.add(palette.accent));
                assertReadable(palette);
            }
        }
    }

    @Test public void customColoursStayReadableAcrossModesAndConflictingChoices() {
        String[] seeds = {"000000", "ffffff", "ff0000", "00ff00", "0000ff", "ffff00", "666666", "efedf9"};
        for (String accent : seeds) {
            for (String background : seeds) {
                for (boolean dark : new boolean[]{false, true}) {
                    assertReadable(AppPalette.resolve("Custom", accent, background, dark));
                }
            }
        }
        AppPalette light = AppPalette.resolve("Custom", "123645", "efedf9", false);
        assertEquals(0xffefedf9, light.background);
        assertEquals(0xff123645, light.accent);
        assertEquals(0xff121428, AppPalette.resolve("Custom", "ddeeff", "121428", true).background);
    }

    @Test public void aLightPaperBecomesADeepNightThatKeepsTheAccentHue() {
        AppPalette ocean = AppPalette.resolve("Ocean", null, null, true), plum = AppPalette.resolve("Plum", null, null, true);
        for (AppPalette night : new AppPalette[]{ocean, plum}) {
            assertTrue(String.format("%08x is too light for a night background", night.background),
                    1.05 / (luminance(night.background) + .05) >= 17.5);
        }
        assertTrue("Ocean's night leans blue", (ocean.background & 255) > ((ocean.background >> 16) & 255));
        assertTrue("Plum's night leans away from green", ((plum.background >> 16) & 255) > ((plum.background >> 8) & 255));
        // A background the reader chose dark is theirs to keep.
        assertEquals(0xff121428, AppPalette.resolve("Custom", "ddeeff", "121428", true).background);
    }

    @Test public void swatchesAndEmblemsAreColoursBothInterfacesCanShow() {
        for (java.util.List<String[]> list : java.util.List.of(AppPalette.ACCENT_SWATCHES, AppPalette.BACKGROUND_SWATCHES)) {
            assertEquals(6, list.size());
            for (String[] swatch : list) { assertFalse(swatch[0].isEmpty()); assertEquals(swatch[1], AppPalette.canonicalHex(swatch[1])); }
        }
        assertEquals(AppPalette.DEFAULT_ACCENT, AppPalette.emblem("Eucalyptus", "#123456"));
        assertEquals("#123456", AppPalette.emblem("Custom", "123456"));
        assertEquals(AppPalette.DEFAULT_ACCENT, AppPalette.emblem("Custom", "broken"));
        assertNotEquals(AppPalette.emblem("Ocean", null), AppPalette.emblem("Plum", null));
    }

    private static void assertReadable(AppPalette palette) {
        for (int background : new int[]{palette.background, palette.sidebar, palette.surface, palette.tint, palette.hover}) {
            for (int text : new int[]{palette.foreground, palette.muted, palette.accent}) {
                assertContrast(text, background);
            }
        }
        assertContrast(palette.onAccent, palette.accent);
        assertContrast(0xffffffff, palette.heroStart);
        assertContrast(0xffffffff, palette.heroEnd);
    }

    private static void assertContrast(int a, int b) {
        double x = luminance(a), y = luminance(b);
        double ratio = (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
        assertTrue(String.format("Contrast %.2f for %08x on %08x", ratio, a, b), ratio >= 4.5);
    }

    private static double luminance(int argb) {
        return .2126 * channel(argb >>> 16) + .7152 * channel(argb >>> 8) + .0722 * channel(argb);
    }

    private static double channel(int raw) {
        double value = (raw & 255) / 255.0;
        return value <= .04045 ? value / 12.92 : Math.pow((value + .055) / 1.055, 2.4);
    }
}
