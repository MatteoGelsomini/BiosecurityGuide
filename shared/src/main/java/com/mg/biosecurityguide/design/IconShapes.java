package com.mg.biosecurityguide.design;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The outline icons of both interfaces, drawn once on a 24-unit grid so desktop and Android show
 * the same shapes. Each platform supplies a {@link Pen}; nothing here depends on a graphics toolkit.
 *
 * <p>Shape notation, numbers separated by spaces: {@code M x y} move, {@code L x y} line,
 * {@code C x1 y1 x2 y2 x y} curve, {@code Z} close, {@code O cx cy r} circle,
 * {@code R x y w h r} rounded rectangle, {@code D cx cy r} filled dot.
 */
public final class IconShapes {
    /** Stroke width on the 24-unit grid; ends and corners are round. */
    public static final float STROKE = 1.7f;
    private static final float ARC = 0.5523f;
    private static final Map<String, String> SHAPES = new LinkedHashMap<>();
    static {
        // Navigation
        SHAPES.put("home", "M3 10.5 L12 3 L21 10.5 M5.5 8.6 L5.5 19 C5.5 20.1 6.4 21 7.5 21 L16.5 21 C17.6 21 18.5 20.1 18.5 19 L18.5 8.6 M10 21 L10 15 L14 15 L14 21");
        SHAPES.put("book", "M12 6.6 C10.6 5.2 8.6 4.5 6 4.5 L3 4.5 L3 18.5 L6.3 18.5 C8.7 18.5 10.6 19.1 12 20.5 C13.4 19.1 15.3 18.5 17.7 18.5 L21 18.5 L21 4.5 L18 4.5 C15.4 4.5 13.4 5.2 12 6.6 Z M12 6.6 L12 20.5");
        SHAPES.put("bookmark", "M7.5 3.5 L16.5 3.5 C17.6 3.5 18.5 4.4 18.5 5.5 L18.5 21 L12 16.6 L5.5 21 L5.5 5.5 C5.5 4.4 6.4 3.5 7.5 3.5 Z");
        SHAPES.put("quiz", "R 3.5 3 17 18 3.2 M7.4 8.8 L8.9 10.3 L11.4 7.3 M7.4 15 L8.9 16.5 L11.4 13.5 M14.4 9 L16.8 9 M14.4 15.2 L16.8 15.2");
        SHAPES.put("settings", "M3 7 L7 7 O 10 7 3 M13 7 L21 7 M3 17 L12 17 O 15 17 3 M18 17 L21 17");
        SHAPES.put("more", "D 5 12 1.5 D 12 12 1.5 D 19 12 1.5");
        SHAPES.put("info", "O 12 12 9.3 M12 11 L12 16.6 D 12 7.6 1.15");
        // Categories
        SHAPES.put("shield", "M12 2.6 L19.8 5.4 L19.8 11.4 C19.8 16.3 16.7 19.9 12 21.5 C7.3 19.9 4.2 16.3 4.2 11.4 L4.2 5.4 Z M8.4 11.6 L11 14.2 L15.7 9");
        SHAPES.put("badge", "O 12 9 6.2 M8.6 14.2 L7.2 21.5 L12 18.7 L16.8 21.5 L15.4 14.2 M9.4 9.1 L11.2 10.9 L14.6 7.2");
        SHAPES.put("layers", "M12 3 L21 7.6 L12 12.2 L3 7.6 Z M3 12.1 L12 16.7 L21 12.1 M3 16.5 L12 21.1 L21 16.5");
        SHAPES.put("bug", "R 7.8 7.6 8.4 13 4.2 M9.2 7.9 C9.2 5.8 10.3 4.6 12 4.6 C13.7 4.6 14.8 5.8 14.8 7.9 M9.8 5.2 L7.8 2.8 M14.2 5.2 L16.2 2.8 M12 10.6 L12 20.6 "
            + "M7.8 11.2 L4 9.6 M7.8 14.2 L3.4 14.2 M7.9 17.2 L4 19 M16.2 11.2 L20 9.6 M16.2 14.2 L20.6 14.2 M16.1 17.2 L20 19");
        SHAPES.put("flask", "M8.8 3 L15.2 3 M10 3 L10 8.8 L4.7 18 C3.9 19.4 4.8 21 6.4 21 L17.6 21 C19.2 21 20.1 19.4 19.3 18 L14 8.8 L14 3 M7.4 15 L16.6 15");
        SHAPES.put("warehouse", "M3 21 L3 9.2 C3 8.7 3.3 8.3 3.7 8 L11.2 3.5 C11.7 3.2 12.3 3.2 12.8 3.5 L20.3 8 C20.7 8.3 21 8.7 21 9.2 L21 21 M7 21 L7 12 L17 12 L17 21 M7 15 L17 15 M7 18 L17 18");
        SHAPES.put("clipboard", "R 5 4.6 14 16.9 2.6 R 8.8 2.5 6.4 4.2 1.4 M9 12 L15 12 M9 16 L13.2 16");
        // Controls
        SHAPES.put("search", "O 10.6 10.6 6.6 M15.5 15.5 L21 21");
        SHAPES.put("close", "M6 6 L18 18 M18 6 L6 18");
        SHAPES.put("arrow", "M4.5 12 L19.5 12 M13.5 6 L19.5 12 L13.5 18");
        SHAPES.put("back", "M19.5 12 L4.5 12 M10.5 6 L4.5 12 L10.5 18");
        SHAPES.put("chevron", "M9 5.5 L15.5 12 L9 18.5");
        SHAPES.put("chevron-back", "M15 5.5 L8.5 12 L15 18.5");
        SHAPES.put("down", "M5.5 9 L12 15.5 L18.5 9");
        SHAPES.put("up", "M5.5 15 L12 8.5 L18.5 15");
        SHAPES.put("external", "M7 17 L17 7 M9.5 7 L17 7 L17 14.5");
        SHAPES.put("check", "M4.5 12.5 L9.5 17.5 L19.5 6.5");
        SHAPES.put("dot", "D 12 12 5");
    }

    private IconShapes() { }

    /** Receives one icon as outlines to stroke and dots to fill. */
    public interface Pen {
        void move(float x, float y);
        void line(float x, float y);
        void curve(float x1, float y1, float x2, float y2, float x, float y);
        void close();
        /** Strokes everything drawn since the last call. */
        void stroke();
        /** Fills a circle; used for the few solid dots. */
        void dot(float x, float y, float radius);
    }

    public static Set<String> names() { return Collections.unmodifiableSet(SHAPES.keySet()); }
    public static boolean has(String name) { return SHAPES.containsKey(name); }

    /** Draws the named icon; an unknown name draws the book, as category icons come from content. */
    public static void draw(String name, Pen pen) {
        String shape = SHAPES.get(name); if (shape == null) shape = SHAPES.get("book");
        // A command letter may be written against its first number, as in "M3 10.5".
        String[] t = shape.replaceAll("([MLCZORD])(?=[0-9.])", "$1 ").trim().split("\\s+"); int i = 0; boolean drawn = false;
        while (i < t.length) {
            String command = t[i++];
            switch (command) {
                case "M": pen.move(n(t, i), n(t, i + 1)); i += 2; drawn = true; break;
                case "L": pen.line(n(t, i), n(t, i + 1)); i += 2; break;
                case "C": pen.curve(n(t, i), n(t, i + 1), n(t, i + 2), n(t, i + 3), n(t, i + 4), n(t, i + 5)); i += 6; break;
                case "Z": pen.close(); break;
                case "O": { float x = n(t, i), y = n(t, i + 1), r = n(t, i + 2); i += 3; round(pen, x - r, y - r, 2 * r, 2 * r, r); drawn = true; break; }
                case "R": round(pen, n(t, i), n(t, i + 1), n(t, i + 2), n(t, i + 3), n(t, i + 4)); i += 5; drawn = true; break;
                case "D": pen.dot(n(t, i), n(t, i + 1), n(t, i + 2)); i += 3; break;
                default: throw new IllegalStateException("Unknown icon command " + command + " in " + name);
            }
        }
        if (drawn) pen.stroke();
    }
    private static float n(String[] tokens, int index) { return Float.parseFloat(tokens[index]); }
    private static void round(Pen pen, float x, float y, float w, float h, float r) {
        float k = r * (1 - ARC), right = x + w, bottom = y + h;
        pen.move(x + r, y); pen.line(right - r, y); pen.curve(right - k, y, right, y + k, right, y + r);
        pen.line(right, bottom - r); pen.curve(right, bottom - k, right - k, bottom, right - r, bottom);
        pen.line(x + r, bottom); pen.curve(x + k, bottom, x, bottom - k, x, bottom - r);
        pen.line(x, y + r); pen.curve(x, y + k, x + k, y, x + r, y); pen.close();
    }
}
