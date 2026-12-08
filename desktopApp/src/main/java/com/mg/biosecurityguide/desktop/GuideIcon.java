package com.mg.biosecurityguide.desktop;

import javax.swing.Icon;
import java.awt.*;
import java.awt.geom.*;

/** Small original vector drawings: no font glyphs or network assets. */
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
        g.setStroke(new BasicStroke(1.65f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.setColor(color);
        switch (name) {
            case "shield": path(g, 12,2, 21,6, 20,14, 17,19, 12,22, 7,19, 4,14, 3,6, 12,2); path(g, 8,12, 11,15, 16,9); break;
            case "badge": g.draw(new Ellipse2D.Double(5,2,14,14)); path(g, 7,15, 5,22, 10,20, 12,16); path(g, 17,15, 19,22, 14,20, 12,16); path(g, 8,9, 11,12, 16,7); break;
            case "layers": path(g, 2,8, 12,3, 22,8, 12,13, 2,8); path(g, 2,13, 12,18, 22,13); path(g, 2,18, 12,23, 22,18); break;
            case "bug": g.draw(new RoundRectangle2D.Double(7,7,10,14,8,8)); path(g, 9,7, 8,3); path(g, 15,7, 16,3); path(g, 12,9, 12,20); for (int v : new int[]{10,14,18}) { path(g,3,v,7,v); path(g,17,v,21,v); } break;
            case "flask": path(g, 9,2, 15,2); path(g, 10,2, 10,9, 3,20, 4,22, 20,22, 21,20, 14,9, 14,2); path(g,7,15,17,15); g.draw(new Ellipse2D.Double(10,17,2,2)); break;
            case "warehouse": path(g, 2,21, 2,8, 12,2, 22,8, 22,21, 2,21); path(g, 6,21, 6,11, 18,11, 18,21); path(g,6,15,18,15); path(g,6,18,18,18); break;
            case "quiz": g.draw(new RoundRectangle2D.Double(3,2,18,20,3,3)); path(g,7,8,9,10,13,6); path(g,7,15,9,17,13,13); path(g,16,8,18,8); path(g,16,15,18,15); break;
            case "clipboard": g.draw(new RoundRectangle2D.Double(4,4,16,18,3,3)); g.draw(new RoundRectangle2D.Double(8,2,8,5,2,2)); path(g,8,12,16,12); path(g,8,17,14,17); break;
            case "home": path(g,2,11,12,2,22,11); path(g,5,9,5,22,10,22,10,15,14,15,14,22,19,22,19,9); break;
            case "bookmark": path(g,6,3,18,3,18,22,12,18,6,22,6,3); break;
            case "search": g.draw(new Ellipse2D.Double(3,3,13,13)); path(g,15,15,22,22); break;
            case "close": path(g,6,6,18,18); path(g,18,6,6,18); break;
            case "arrow": path(g,4,12,20,12); path(g,14,6,20,12,14,18); break;
            case "chevron": path(g,9,5,16,12,9,19); break;
            case "check": path(g,4,12,10,18,20,6); break;
            case "dot": g.fill(new Ellipse2D.Double(7,7,10,10)); break;
            case "down": path(g,5,9,12,16,19,9); break;
            case "up": path(g,5,15,12,8,19,15); break;
            case "back": path(g,20,12,4,12); path(g,10,6,4,12,10,18); break;
            case "info": g.draw(new Ellipse2D.Double(2,2,20,20)); path(g,12,11,12,17); g.fill(new Ellipse2D.Double(11,6,2,2)); break;
            default: path(g,12,5,7,3,2,3,2,20,7,20,12,22,17,20,22,20,22,3,17,3,12,5,12,22); break;
        }
        g.dispose();
    }
    private static void path(Graphics2D g, double... points) {
        Path2D p = new Path2D.Double(); p.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) p.lineTo(points[i], points[i + 1]); g.draw(p);
    }
}
