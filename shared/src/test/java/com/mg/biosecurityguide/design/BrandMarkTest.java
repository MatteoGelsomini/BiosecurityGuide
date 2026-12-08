package com.mg.biosecurityguide.design;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class BrandMarkTest {
    private static final class Probe implements BrandMark.Brush {
        final List<String> painted = new ArrayList<>(); int outlines; float min = Float.MAX_VALUE, max = -Float.MAX_VALUE, reach;
        private void see(float... values) { for (float v : values) { min = Math.min(min, v); max = Math.max(max, v); } }
        public void move(float x, float y) { see(x, y); outlines++; }
        public void line(float x, float y) { see(x, y); }
        public void curve(float x1, float y1, float x2, float y2, float x, float y) { see(x1, y1, x2, y2, x, y); }
        public void close() { }
        public void fill(int argb) { painted.add("fill " + Integer.toHexString(argb) + " x" + outlines); outlines = 0; }
        public void stroke(int argb, float width) { painted.add("stroke " + Integer.toHexString(argb)); reach = Math.max(reach, width); outlines = 0; }
    }

    @Test public void theShieldCarriesTheLeafAsAnOpeningAndTheDotSitsOnItsOwnRing() {
        Probe probe = new Probe(); BrandMark.draw(probe, BrandMark.PAPER, BrandMark.AMBER, BrandMark.GREEN, 1f);
        // Shield and leaf are one even-odd fill; stem and side veins follow; then the ring and the dot.
        assertEquals(List.of("fill fff6f4ee x2", "stroke fff6f4ee", "stroke fff6f4ee", "fill ff0f5c4d x1", "fill fff3b766 x1"), probe.painted);
    }

    @Test public void aWatermarkLeavesTheDotOut() {
        Probe probe = new Probe(); BrandMark.draw(probe, 0x16ffffff, 0, 0, 1f);
        assertEquals(3, probe.painted.size());
        assertTrue(probe.painted.get(0).startsWith("fill 16ffffff"));
    }

    @Test public void theMarkStaysInsideItsGridEvenWithHeavierVeins() {
        Probe probe = new Probe(); BrandMark.draw(probe, BrandMark.PAPER, BrandMark.AMBER, BrandMark.GREEN, 2f);
        assertTrue(probe.min + ".." + probe.max, probe.min >= probe.reach / 2 && probe.max <= BrandMark.GRID - probe.reach / 2);
    }
}
