package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.design.IconShapes;
import javax.swing.Icon;
import java.awt.*;
import java.awt.geom.*;

/** Draws the shared outline icons with Java 2D: no font glyphs, image files or network assets. */
final class GuideIcon implements Icon {
    private final String name;
    private final int size;
    private final Color color;
    GuideIcon(String name, int size, Color color) { this.name = name; this.size = size; this.color = color; }
    GuideIcon recolor(Color next) { return new GuideIcon(name, size, next); }
    public int getIconWidth() { return size; }
    public int getIconHeight() { return size; }
    public void paintIcon(Component c, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y); g.scale(size / 24.0, size / 24.0);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setStroke(new BasicStroke(IconShapes.STROKE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.setColor(color);
        IconShapes.draw(name, new IconShapes.Pen() {
            private Path2D.Float path = new Path2D.Float();
            public void move(float px, float py) { path.moveTo(px, py); }
            public void line(float px, float py) { path.lineTo(px, py); }
            public void curve(float x1, float y1, float x2, float y2, float px, float py) { path.curveTo(x1, y1, x2, y2, px, py); }
            public void close() { path.closePath(); }
            public void stroke() { g.draw(path); path = new Path2D.Float(); }
            public void dot(float px, float py, float radius) { g.fill(new Ellipse2D.Float(px - radius, py - radius, 2 * radius, 2 * radius)); }
        });
        g.dispose();
    }
}
