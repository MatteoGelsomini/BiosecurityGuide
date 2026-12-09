package com.mg.biosecurityguide.data;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Opaque sRGB colours shared by the native desktop and Android views. */
public final class AppPalette {
    public static final String DEFAULT_NAME = "Eucalyptus";
    public static final String CUSTOM = "Custom";
    public static final String DEFAULT_ACCENT = "#0F5C4D";
    public static final String DEFAULT_BACKGROUND = "#F6F4EE";
    public static final List<String> PRESETS = Collections.unmodifiableList(
            Arrays.asList(DEFAULT_NAME, "Ocean", "Plum"));

    /** Ready-made accents and backgrounds offered beside the hexadecimal fields: name, then colour. */
    public static final List<String[]> ACCENT_SWATCHES = swatches("Eucalyptus", DEFAULT_ACCENT, "Ocean", "#175B82",
            "Plum", "#743D71", "Ochre", "#88500F", "Teal", "#007A80", "Slate", "#475569");
    public static final List<String[]> BACKGROUND_SWATCHES = swatches("Warm paper", DEFAULT_BACKGROUND, "Mist blue", "#E0ECF6",
            "Soft plum", "#EEE1EF", "Pale sage", "#E1ECDF", "Sand", "#F2E4CD", "Charcoal", "#374151");

    private static List<String[]> swatches(String... pairs) {
        String[][] list = new String[pairs.length / 2][];
        for (int i = 0; i < list.length; i++) list[i] = new String[]{pairs[2 * i], pairs[2 * i + 1]};
        return Collections.unmodifiableList(Arrays.asList(list));
    }

    /** The colour that stands for a palette in a list of palettes. */
    public static String emblem(String name, String customAccent) {
        if ("Ocean".equals(name)) return "#175B82";
        if ("Plum".equals(name)) return "#743D71";
        return CUSTOM.equals(name) && isHexColour(customAccent) ? canonicalHex(customAccent) : DEFAULT_ACCENT;
    }

    private static final Pattern HEX = Pattern.compile("#?[0-9A-Fa-f]{6}");
    private static final int BLACK = 0xff000000, WHITE = 0xffffffff;
    public final int background, sidebar, surface, foreground, muted, line, control;
    public final int accent, onAccent, tint, hover, heroStart, heroEnd;

    private AppPalette(int background, int sidebar, int surface, int foreground, int muted,
                       int line, int control, int accent, int onAccent, int tint, int hover,
                       int heroStart, int heroEnd) {
        this.background = BLACK | background;
        this.sidebar = BLACK | sidebar;
        this.surface = BLACK | surface;
        this.foreground = BLACK | foreground;
        this.muted = BLACK | muted;
        this.line = BLACK | line;
        this.control = BLACK | control;
        this.accent = BLACK | accent;
        this.onAccent = BLACK | onAccent;
        this.tint = BLACK | tint;
        this.hover = BLACK | hover;
        this.heroStart = BLACK | heroStart;
        this.heroEnd = BLACK | heroEnd;
    }

    private static final AppPalette LIGHT = new AppPalette(
            0xf6f4ee, 0xefece3, 0xffffff, 0x1b2a26, 0x56655f, 0xe1ddd1, 0xc4bfb0,
            0x0f5c4d, 0xffffff, 0xdcebe4, 0xe6e2d6, 0x14705e, 0x0a3f35);
    private static final AppPalette DARK = new AppPalette(
            0x0f1412, 0x0b0f0e, 0x171e1b, 0xe7edea, 0x9fb0aa, 0x27322e, 0x3d4c46,
            0x7fd6be, 0x06231c, 0x1b322c, 0x1a2320, 0x17493e, 0x0c2721);

    private static final AppPalette OCEAN_LIGHT = fromColours(0x175b82, 0xeff4f7, false);
    private static final AppPalette OCEAN_DARK = fromColours(0x175b82, 0xeff4f7, true);
    private static final AppPalette PLUM_LIGHT = fromColours(0x743d71, 0xf6f0f6, false);
    private static final AppPalette PLUM_DARK = fromColours(0x743d71, 0xf6f0f6, true);

    public static boolean isHexColour(String value) {
        return value != null && HEX.matcher(value.trim()).matches();
    }

    public static String canonicalHex(String value) {
        if (!isHexColour(value)) throw new IllegalArgumentException("Enter a six-digit RGB colour");
        return "#" + value.trim().replace("#", "").toUpperCase(Locale.ROOT);
    }

    private static int parse(String value, String fallback) {
        String canonical = isHexColour(value) ? canonicalHex(value) : fallback;
        return BLACK | Integer.parseInt(canonical.substring(1), 16);
    }

    public static AppPalette resolve(String name, String customAccent, String customBackground, boolean dark) {
        if ("Ocean".equals(name)) return dark ? OCEAN_DARK : OCEAN_LIGHT;
        if ("Plum".equals(name)) return dark ? PLUM_DARK : PLUM_LIGHT;
        if (CUSTOM.equals(name)) {
            return fromColours(parse(customAccent, DEFAULT_ACCENT), parse(customBackground, DEFAULT_BACKGROUND), dark);
        }
        return dark ? DARK : LIGHT;
    }

    private static AppPalette fromColours(int seed, int paper, boolean dark) {
        int ink = dark ? WHITE : BLACK;
        int canvas = dark ? BLACK : WHITE;
        // Bound the surface brightness for this mode; keep the chosen paper colour where possible.
        int background;
        if (dark && contrast(paper, ink) < 14.0) {
            // A light paper has to be replaced at night: go as deep as the Eucalyptus night and keep a trace of the accent.
            background = ensureContrast(mix(paper, seed, .30), ink, canvas, 17.5);
        } else background = ensureContrast(paper, ink, canvas, dark ? 14.0 : 16.0);
        int sidebar = mix(background, BLACK, dark ? .22 : .035);
        int surface = mix(background, WHITE, dark ? .045 : .50);
        int tint = mix(background, seed, dark ? .18 : .11);
        int hover = mix(sidebar, seed, .08);

        // Check against the least favourable surface, including highlighted rows.
        int limiting = background;
        for (int other : new int[]{sidebar, surface, tint, hover}) {
            if (contrast(ink, other) < contrast(ink, limiting)) limiting = other;
        }
        int accent = ensureContrast(seed, limiting, ink, 4.55);
        int muted = ensureContrast(mix(background, ink, .6), limiting, ink, 4.55);
        int onAccent = contrast(accent, WHITE) > contrast(accent, BLACK) ? WHITE : BLACK;
        int heroStart = ensureContrast(seed, WHITE, BLACK, 7.0);
        return new AppPalette(background, sidebar, surface, mix(background, ink, .9), muted,
                mix(background, ink, .12), mix(background, ink, .32), accent, onAccent,
                tint, hover, heroStart, mix(heroStart, BLACK, .35));
    }

    private static int ensureContrast(int colour, int against, int towards, double minimum) {
        if (contrast(colour, against) >= minimum) return colour;
        double low = 0, high = 1;
        for (int i = 0; i < 10; i++) {
            double mid = (low + high) / 2;
            if (contrast(mix(colour, towards, mid), against) >= minimum) high = mid;
            else low = mid;
        }
        return mix(colour, towards, high);
    }

    private static int mix(int first, int second, double fraction) {
        int result = BLACK;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (first >> shift) & 255, b = (second >> shift) & 255;
            result |= (int) Math.round(a + (b - a) * fraction) << shift;
        }
        return result;
    }

    private static double contrast(int first, int second) {
        double a = luminance(first), b = luminance(second);
        return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
    }

    private static double luminance(int rgb) {
        return .2126 * linear(rgb >> 16) + .7152 * linear(rgb >> 8) + .0722 * linear(rgb);
    }

    private static double linear(int channel) {
        double value = (channel & 255) / 255.0;
        return value <= .04045 ? value / 12.92 : Math.pow((value + .055) / 1.055, 2.4);
    }
}
