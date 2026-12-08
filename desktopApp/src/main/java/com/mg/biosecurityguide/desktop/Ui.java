package com.mg.biosecurityguide.desktop;

import com.formdev.flatlaf.*;
import javax.swing.*;
import java.awt.*;

final class Ui {
    private Ui() { }
    static final Color ACCENT = new Color(0x176b60);
    static boolean systemDark() {
        Object light = Toolkit.getDefaultToolkit().getDesktopProperty("win.lightTheme.on");
        return Boolean.FALSE.equals(light);
    }
    static void theme(boolean dark) {
        if (dark) FlatDarkLaf.setup(); else FlatLightLaf.setup();
        UIManager.put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        UIManager.put("Component.arc", 12); UIManager.put("Button.arc", 12);
        UIManager.put("TextComponent.arc", 12); UIManager.put("Component.focusWidth", 2);
        UIManager.put("Component.focusColor", ACCENT);
        UIManager.put("TextComponent.selectionBackground", dark ? new Color(0x285f56) : new Color(0xc9e7df));
        UIManager.put("ScrollBar.width", 10);
    }
    static Color background(boolean dark) { return new Color(dark ? 0x121d21 : 0xf3f6f6); }
    static Color surface(boolean dark) { return new Color(dark ? 0x1b292e : 0xffffff); }
    static Color foreground(boolean dark) { return new Color(dark ? 0xe6eeed : 0x203437); }
    static Color muted(boolean dark) { return new Color(dark ? 0xa5b9b8 : 0x586d70); }
    static Color line(boolean dark) { return new Color(dark ? 0x34474b : 0xdbe5e3); }
    static Color accent(boolean dark) { return dark ? new Color(0x8cddc7) : ACCENT; }
    static String hex(Color c) { return String.format("#%06x", c.getRGB() & 0xffffff); }
    static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel l = new JLabel(text); l.setFont(new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size)); l.setForeground(color); return l;
    }
    static JPanel column() {
        JPanel p = new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); return p;
    }
    static void add(JPanel column, JComponent child, int gap) {
        child.setAlignmentX(Component.LEFT_ALIGNMENT); column.add(child);
        if (gap > 0) column.add(Box.createVerticalStrut(gap));
    }
    static JButton link(String label, String icon, boolean dark, Runnable action) {
        JButton b = new JButton(label, new GuideIcon(icon,18,accent(dark)));
        b.setHorizontalAlignment(SwingConstants.LEFT); b.setIconTextGap(10);
        b.putClientProperty("JButton.buttonType", "borderless"); b.setForeground(accent(dark));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); b.addActionListener(e -> action.run()); return b;
    }
    static JScrollPane scroll(Component view, boolean dark) {
        JScrollPane s = new JScrollPane(view); s.setBorder(BorderFactory.createEmptyBorder());
        s.getViewport().setBackground(background(dark)); s.getVerticalScrollBar().setUnitIncrement(24);
        s.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER); return s;
    }
    /** Vertical content follows viewport width; the native layout handles all text wrapping. */
    static final class Page extends JPanel implements Scrollable {
        Page(boolean dark) {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); setBackground(background(dark));
            setBorder(BorderFactory.createEmptyBorder(28,32,32,32));
        }
        public Dimension getPreferredScrollableViewportSize() { return new Dimension(800,600); }
        public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 24; }
        public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return r.height - 24; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
