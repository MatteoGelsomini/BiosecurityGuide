package com.mg.biosecurityguide.desktop;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * "On this page" beside the reading column. It appears only where the window's right margin can
 * spare the room, stays put while the guide scrolls and marks the section being read.
 */
final class ContentsRail extends JPanel {
    /** Not named WIDTH: inside a component that name means ImageObserver.WIDTH. */
    static final int RAIL_WIDTH = 196, GAP = 32, EDGE = 20;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private boolean dark;

    ContentsRail() { super(null); setOpaque(false); setVisible(false); }

    /** Whether a content area of this width leaves a margin wide enough for the rail. */
    static boolean fits(int contentWidth) { return Ui.pageInsets(contentWidth).right >= GAP + RAIL_WIDTH + EDGE; }

    void clear() { entries.clear(); removeAll(); }
    void restyle(boolean dark) { this.dark = dark; }
    void add(String anchor, String title, boolean nested, float scale, Consumer<String> open) {
        Entry entry = new Entry(title, nested, scale); entry.addActionListener(e -> open.accept(anchor));
        entries.put(anchor, entry); add(entry);
    }
    int count() { return entries.size(); }
    void current(String anchor) { for (Map.Entry<String, Entry> entry : entries.entrySet()) entry.getValue().current(entry.getKey().equals(anchor)); }
    String first() { return entries.isEmpty() ? null : entries.keySet().iterator().next(); }
    Iterable<String> anchors() { return entries.keySet(); }

    @Override public Dimension getPreferredSize() {
        int height = 30; for (Entry entry : entries.values()) height += entry.getPreferredSize().height + 2;
        return new Dimension(RAIL_WIDTH, height);
    }
    @Override public void doLayout() {
        int y = 30; for (Entry entry : entries.values()) { int height = entry.getPreferredSize().height; entry.setBounds(0, y, getWidth(), height); y += height + 2; }
    }
    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = Ui.smooth(graphics);
        g.setFont(Ui.overlineFont(11)); g.setColor(Ui.muted(dark)); g.drawString("ON THIS PAGE", 14, 14);
        g.setColor(Ui.line(dark)); g.fillRect(0, 30, 1, Math.max(0, getHeight() - 30)); g.dispose();
    }

    /** Draws its own wrapped label: a button's HTML text cannot be given a reliable measure. */
    private final class Entry extends JButton {
        private final java.util.List<String> lines = new java.util.ArrayList<>();
        private final int indent;
        private boolean current;
        Entry(String title, boolean nested, float scale) {
            indent = nested ? 26 : 14; setFont(Ui.font(Font.PLAIN, 13 * Math.min(scale, 1.15f)));
            FontMetrics metrics = getFontMetrics(getFont()); int measure = RAIL_WIDTH - indent - 6; StringBuilder line = new StringBuilder();
            for (String word : title.trim().split("\\s+")) {
                if (line.length() > 0 && metrics.stringWidth(line + " " + word) > measure) { lines.add(line.toString()); line.setLength(0); }
                line.append(line.length() > 0 ? " " : "").append(word);
            }
            lines.add(line.toString());
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false); setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); getAccessibleContext().setAccessibleName("On this page: " + title); current(false);
        }
        void current(boolean value) { current = value; repaint(); }
        @Override public Dimension getPreferredSize() { return new Dimension(RAIL_WIDTH, lines.size() * getFontMetrics(getFont()).getHeight() + 10); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = Ui.smooth(graphics); FontMetrics metrics = g.getFontMetrics(getFont());
            if (current) { g.setColor(Ui.accent(dark)); g.fillRect(0, 0, 2, getHeight()); }
            else if (getModel().isRollover()) { g.setColor(Ui.control(dark)); g.fillRect(0, 0, 2, getHeight()); }
            if (isFocusOwner()) { g.setColor(Ui.accent(dark)); g.setStroke(new BasicStroke(1.5f)); g.drawRoundRect(6, 1, getWidth() - 8, getHeight() - 3, 8, 8); }
            g.setFont(current ? getFont().deriveFont(Font.BOLD) : getFont());
            g.setColor(current || getModel().isRollover() ? Ui.accent(dark) : Ui.muted(dark));
            int y = 5 + metrics.getAscent(); for (String line : lines) { g.drawString(line, indent, y); y += metrics.getHeight(); }
            g.dispose();
        }
    }
}
