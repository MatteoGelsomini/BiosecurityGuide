package com.mg.biosecurityguide.design;

import org.junit.Test;
import static org.junit.Assert.*;

public class IconShapesTest {
    private static final class Probe implements IconShapes.Pen {
        int strokes, dots, points; float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        private void see(float... values) { for (float v : values) { min = Math.min(min, v); max = Math.max(max, v); } points++; }
        public void move(float x, float y) { see(x, y); }
        public void line(float x, float y) { see(x, y); }
        public void curve(float x1, float y1, float x2, float y2, float x, float y) { see(x1, y1, x2, y2, x, y); }
        public void close() { }
        public void stroke() { strokes++; }
        public void dot(float x, float y, float radius) { see(x - radius, y - radius, x + radius, y + radius); dots++; }
    }

    @Test public void everyIconDrawsInsideTheGridWithRoomForItsStroke() {
        for (String name : IconShapes.names()) {
            Probe probe = new Probe(); IconShapes.draw(name, probe);
            assertTrue(name + " draws nothing", probe.points > 0 && probe.strokes + probe.dots > 0);
            assertTrue(name + " leaves the grid: " + probe.min + ".." + probe.max, probe.min >= IconShapes.STROKE / 2 && probe.max <= 24 - IconShapes.STROKE / 2);
        }
    }

    @Test public void iconsNamedByTheContentAndBothInterfacesExist() {
        for (String name : new String[]{"shield", "badge", "layers", "bug", "flask", "warehouse", "clipboard", "home", "book", "bookmark", "quiz", "more",
            "info", "search", "close", "arrow", "back", "chevron", "chevron-back", "down", "up", "check", "dot"}) assertTrue(name, IconShapes.has(name));
    }

    @Test public void anUnknownNameFallsBackToTheBook() {
        Probe unknown = new Probe(), book = new Probe(); IconShapes.draw("no-such-icon", unknown); IconShapes.draw("book", book);
        assertEquals(book.points, unknown.points);
    }
}
