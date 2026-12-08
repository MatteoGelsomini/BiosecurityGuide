package com.mg.biosecurityguide.design;

/**
 * The application mark: a shield carrying a leaf, with an amber dot at its lower right. It is drawn
 * on the 512-unit grid of {@code design/icon.svg}, so the mark shown inside both apps is the one on
 * the launcher, the installers and the public banner. Nothing here depends on a graphics toolkit.
 */
public final class BrandMark {
    /** Side of the square grid the mark is drawn on. */
    public static final float GRID = 512f;
    /** The colours of {@code design/icon.svg}. */
    public static final int PAPER = 0xfff6f4ee, AMBER = 0xfff3b766, GREEN = 0xff0f5c4d;
    private static final float ARC = 0.5523f;

    private BrandMark() { }

    /** Receives the mark as outlines to fill and lines to stroke. */
    public interface Brush {
        void move(float x, float y);
        void line(float x, float y);
        void curve(float x1, float y1, float x2, float y2, float x, float y);
        void close();
        /** Fills everything traced since the last call with the even-odd rule, so an inner outline is a hole. */
        void fill(int argb);
        /** Strokes everything traced since the last call with round ends. */
        void stroke(int argb, float width);
    }

    /**
     * Draws the mark without its tile; the caller paints whatever lies behind it.
     *
     * @param paper  colour of the shield and of the leaf's veins
     * @param accent colour of the dot, or 0 to leave the dot out (a watermark)
     * @param ground colour behind the mark, used for the ring that separates the dot from the shield
     * @param veins  multiplier for the vein widths: 1 as designed, more to keep them visible when small
     */
    public static void draw(Brush brush, int paper, int accent, int ground, float veins) {
        // The leaf is traced with the shield so it stays open to the background.
        brush.move(256, 92); brush.line(388, 142); brush.line(388, 256);
        brush.curve(388, 340, 332, 400, 256, 428); brush.curve(180, 400, 124, 340, 124, 256);
        brush.line(124, 142); brush.close();
        brush.move(256, 170); brush.curve(308, 202, 324, 262, 256, 340); brush.curve(188, 262, 204, 202, 256, 170); brush.close();
        brush.fill(paper);
        brush.move(256, 214); brush.line(256, 326); brush.stroke(paper, 12 * veins);
        brush.move(256, 262); brush.line(282, 240); brush.move(256, 296); brush.line(230, 274); brush.stroke(paper, 10 * veins);
        if (accent == 0) return;
        circle(brush, 356, 376, 40); brush.fill(ground);
        circle(brush, 356, 376, 28); brush.fill(accent);
    }

    private static void circle(Brush brush, float x, float y, float r) {
        float k = r * ARC;
        brush.move(x + r, y); brush.curve(x + r, y + k, x + k, y + r, x, y + r); brush.curve(x - k, y + r, x - r, y + k, x - r, y);
        brush.curve(x - r, y - k, x - k, y - r, x, y - r); brush.curve(x + k, y - r, x + r, y - k, x + r, y); brush.close();
    }
}
