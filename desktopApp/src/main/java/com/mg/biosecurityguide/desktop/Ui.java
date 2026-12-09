package com.mg.biosecurityguide.desktop;

import com.formdev.flatlaf.*;
import com.mg.biosecurityguide.design.BrandMark;
import com.mg.biosecurityguide.data.AppPalette;
import com.mg.biosecurityguide.data.UserStore;
import javax.swing.*;
import java.awt.*;
import java.awt.font.TextAttribute;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Design tokens and the small shared components of the desktop interface. */
final class Ui {
    private Ui() { }
    /** Eucalyptus green shared with the application icon. */
    static final Color ACCENT = new Color(0x0f5c4d);
    /** Widest comfortable column for reading; wider windows centre it. */
    static final int CONTENT_WIDTH = 800;
    static final int CARD_ARC = 18;
    private static String family;

    private static AppPalette lightColours = AppPalette.resolve(AppPalette.DEFAULT_NAME, null, null, false);
    private static AppPalette darkColours = AppPalette.resolve(AppPalette.DEFAULT_NAME, null, null, true);

    static boolean systemDark() {
        Object light = Toolkit.getDefaultToolkit().getDesktopProperty("win.lightTheme.on");
        if (light instanceof Boolean) return Boolean.FALSE.equals(light);
        String themeName = System.getenv("GTK_THEME");
        if (themeName == null || themeName.isBlank()) {
            Object gtkTheme = Toolkit.getDefaultToolkit().getDesktopProperty("gnome.Net/ThemeName");
            themeName = gtkTheme instanceof String ? (String) gtkTheme : "";
        }
        return themeName.toLowerCase(java.util.Locale.ROOT).contains("dark");
    }
    static void theme(boolean dark) {
        theme(dark, null);
    }
    static void theme(boolean dark, UserStore user) {
        lightColours = user == null ? AppPalette.resolve(AppPalette.DEFAULT_NAME, null, null, false) : user.colours(false);
        darkColours = user == null ? AppPalette.resolve(AppPalette.DEFAULT_NAME, null, null, true) : user.colours(true);
        Map<String, String> base = new LinkedHashMap<>();
        base.put("@accentColor", hex(accent(dark)));
        base.put("@background", hex(background(dark)));
        base.put("@foreground", hex(foreground(dark)));
        base.put("@componentBackground", hex(surface(dark)));
        base.put("@selectionBackground", hex(tint(dark)));
        base.put("@selectionForeground", hex(foreground(dark)));
        FlatLaf.setGlobalExtraDefaults(base);
        if (dark) FlatDarkLaf.setup(); else FlatLightLaf.setup();
        UIManager.put("defaultFont", font(Font.PLAIN, 14));
        UIManager.put("Component.arc", 14); UIManager.put("Button.arc", 14);
        UIManager.put("TextComponent.arc", 14); UIManager.put("CheckBox.arc", 6);
        UIManager.put("Component.focusWidth", 2); UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("Component.focusColor", accent(dark));
        UIManager.put("Component.borderColor", control(dark));
        UIManager.put("TextComponent.selectionBackground", tint(dark));
        UIManager.put("TextComponent.selectionForeground", foreground(dark));
        UIManager.put("ScrollBar.width", 12); UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 3, 2, 3)); UIManager.put("ScrollBar.showButtons", false);
        UIManager.put("ScrollBar.track", background(dark));
        UIManager.put("ProgressBar.arc", 999); UIManager.put("ProgressBar.background", line(dark));
        UIManager.put("ProgressBar.foreground", accent(dark));
        // Swing draws HTML labels of disabled buttons with this colour; checked quiz answers must stay readable.
        UIManager.put("textInactiveText", muted(dark));
        UIManager.put("ToolTip.background", foreground(dark));
        UIManager.put("ToolTip.foreground", background(dark));
        UIManager.put("ToolTip.border", BorderFactory.createEmptyBorder(6, 10, 6, 10));
    }

    static AppPalette colours(boolean dark) { return dark ? darkColours : lightColours; }
    static Color background(boolean dark) { return new Color(colours(dark).background); }
    static Color sidebar(boolean dark) { return new Color(colours(dark).sidebar); }
    static Color surface(boolean dark) { return new Color(colours(dark).surface); }
    static Color foreground(boolean dark) { return new Color(colours(dark).foreground); }
    static Color muted(boolean dark) { return new Color(colours(dark).muted); }
    static Color line(boolean dark) { return new Color(colours(dark).line); }
    static Color control(boolean dark) { return new Color(colours(dark).control); }
    static Color accent(boolean dark) { return new Color(colours(dark).accent); }
    static Color onAccent(boolean dark) { return new Color(colours(dark).onAccent); }
    static Color tint(boolean dark) { return new Color(colours(dark).tint); }
    static Color hover(boolean dark) { return new Color(colours(dark).hover); }
    static Color success(boolean dark) { return dark ? new Color(0x7fd6be) : ACCENT; }
    static Color successTint(boolean dark) { return new Color(dark ? 0x1b322c : 0xdcebe4); }
    static Color amber(boolean dark) { return new Color(dark ? 0xf3b766 : 0x8f4505); }
    static Color amberTint(boolean dark) { return new Color(dark ? 0x33270f : 0xfbeed8); }
    static String hex(Color c) { return String.format("#%06x", c.getRGB() & 0xffffff); }

    /** The family of the bundled typeface, the same one Android supplies, or the logical sans-serif if it cannot be loaded. */
    static String family() {
        if (family == null) {
            family = Font.SANS_SERIF;
            try {
                GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment(); String bundled = null;
                for (String face : new String[]{"Regular", "Bold", "Italic", "BoldItalic"}) {
                    try (java.io.InputStream stream = Ui.class.getResourceAsStream("/fonts/Roboto-" + face + ".ttf")) {
                        if (stream == null) throw new java.io.IOException("Bundled typeface is missing");
                        Font font = Font.createFont(Font.TRUETYPE_FONT, stream);
                        // Registration is refused when the system already has the family installed; that copy is then used.
                        environment.registerFont(font); bundled = font.getFamily();
                    }
                }
                if (bundled != null && bundled.equals(new Font(bundled, Font.PLAIN, 12).getFamily())) family = bundled;
            } catch (java.io.IOException | FontFormatException | RuntimeException unavailable) { family = Font.SANS_SERIF; }
        }
        return family;
    }
    static Font font(int style, float size) { return new Font(family(), style, Math.round(size)); }
    static Font overlineFont(float size) {
        return font(Font.BOLD, size).deriveFont(Collections.singletonMap(TextAttribute.TRACKING, 0.09f));
    }

    static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel l = new JLabel(text); l.setFont(font(bold ? Font.BOLD : Font.PLAIN, size)); l.setForeground(color); return l;
    }
    /** Small spaced capitals used above headings and for metadata. */
    static JLabel overline(String text, Color color) {
        JLabel l = new JLabel(text); l.setFont(overlineFont(11)); l.setForeground(color); return l;
    }
    /** Selectable text that wraps at the available width inside a {@link FlowColumn}. */
    static JTextArea text(String value, float size, boolean bold, Color color) {
        JTextArea text = new JTextArea(value);
        text.setEditable(false); text.setLineWrap(true); text.setWrapStyleWord(true); text.setOpaque(false);
        text.setBorder(BorderFactory.createEmptyBorder()); text.setFont(font(bold ? Font.BOLD : Font.PLAIN, size));
        text.setForeground(color); text.setCaretColor(color); text.setFocusable(false);
        text.getAccessibleContext().setAccessibleName(value); return text;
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
        b.setFont(font(Font.BOLD, 13)); b.setMargin(new Insets(8, 10, 8, 12));
        b.putClientProperty(FlowColumn.NATURAL_WIDTH, true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); b.addActionListener(e -> action.run()); return b;
    }
    static JScrollPane scroll(Component view, boolean dark) {
        JScrollPane s = new JScrollPane(view); s.setBorder(BorderFactory.createEmptyBorder());
        s.getViewport().setBackground(background(dark)); s.getVerticalScrollBar().setUnitIncrement(24);
        s.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER); return s;
    }
    /** Page margins: a centred reading column on wide windows, tight gutters on narrow ones. */
    static Insets pageInsets(int width) {
        int side = width < 640 ? 22 : Math.max(36, (width - CONTENT_WIDTH) / 2);
        return new Insets(30, side, 44, side);
    }
    /** Margins that keep a scrolled page on the same column as the fixed chrome, with or without a scrollbar. */
    static Insets columnInsets(Component page) {
        int own = page.getWidth() > 0 ? page.getWidth() : 880, full = own;
        Container parent = page.getParent();
        if (parent instanceof JViewport && parent.getParent() != null) {
            // Measure the viewport, not the page: content that cannot shrink would otherwise widen its own margins.
            if (parent.getWidth() > 0) own = parent.getWidth();
            full = Math.max(own, parent.getParent().getWidth());
        }
        Insets insets = pageInsets(full);
        insets.right = Math.max(12, insets.right - (full - own)); return insets;
    }
    /** Adds breathing room before an icon placed inside a text field. */
    static Icon inset(Icon icon, int left) {
        return new Icon() {
            public int getIconWidth() { return icon.getIconWidth() + left; }
            public int getIconHeight() { return icon.getIconHeight(); }
            public void paintIcon(Component c, Graphics g, int x, int y) { icon.paintIcon(c, g, x + left, y); }
        };
    }
    /** Marks how a label is recoloured when the appearance changes: "fg", "muted" or "accent". */
    static <T extends JComponent> T role(T component, String role) { component.putClientProperty("ui.role", role); return component; }
    static void recolor(Container parent, boolean dark) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JComponent) {
                Object role = ((JComponent) child).getClientProperty("ui.role");
                if ("fg".equals(role)) child.setForeground(foreground(dark));
                else if ("muted".equals(role)) child.setForeground(muted(dark));
                else if ("accent".equals(role)) child.setForeground(accent(dark));
            }
            if (child instanceof JLabel && ((JLabel) child).getIcon() instanceof GuideIcon)
                ((JLabel) child).setIcon(((GuideIcon) ((JLabel) child).getIcon()).recolor(accent(dark)));
            if (child instanceof Container) recolor((Container) child, dark);
        }
    }
    static Graphics2D smooth(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }
    /** Rounded surface with a hairline; {@code lift} adds the soft shadow used for hover. */
    static void paintCard(Graphics2D g, int width, int height, int arc, Color fill, Color stroke, float strokeWidth, boolean lift) {
        float inset = strokeWidth / 2f + 0.5f, w = width - 2 * inset, h = height - 2 * inset - 3;
        if (lift) for (int i = 3; i >= 1; i--) {
            g.setColor(new Color(0, 0, 0, 9));
            g.fill(new RoundRectangle2D.Float(inset, inset + i, w, h, arc, arc));
        }
        g.setColor(fill); g.fill(new RoundRectangle2D.Float(inset, inset, w, h, arc, arc));
        g.setColor(stroke); g.setStroke(new BasicStroke(strokeWidth));
        g.draw(new RoundRectangle2D.Float(inset, inset, w, h, arc, arc));
    }

    /** The brand mark: the application icon's green tile, shield and leaf, drawn as vectors. */
    static final class Mark implements Icon {
        private final int size;
        Mark(int size) { this.size = size; }
        public int getIconWidth() { return size; }
        public int getIconHeight() { return size; }
        public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = smooth(graphics);
            g.setPaint(new GradientPaint(x, y, new Color(0x14705e), x, y + size, new Color(0x0c4a3e)));
            g.fill(new RoundRectangle2D.Float(x, y, size, size, size * 0.32f, size * 0.32f));
            // The icon's margins suit a launcher; a small in-app tile fills more of itself and gets heavier veins.
            boolean small = size < 64; float zoom = small ? 1.28f : 1f;
            g.translate(x + size / 2f, y + size / 2f); g.scale(size * zoom / BrandMark.GRID, size * zoom / BrandMark.GRID);
            g.translate(-BrandMark.GRID / 2, small ? -260 : -BrandMark.GRID / 2);
            // The ring around the dot takes the tile's colour at that height.
            BrandMark.draw(brush(g), BrandMark.PAPER, BrandMark.AMBER, 0xff0e5346, small ? 1.4f : 1f); g.dispose();
        }
    }
    /** Paints the shared brand mark with Java 2D on the mark's own grid. */
    static BrandMark.Brush brush(Graphics2D g) {
        return new BrandMark.Brush() {
            private Path2D.Float path = new Path2D.Float(Path2D.WIND_EVEN_ODD);
            public void move(float x, float y) { path.moveTo(x, y); }
            public void line(float x, float y) { path.lineTo(x, y); }
            public void curve(float x1, float y1, float x2, float y2, float x, float y) { path.curveTo(x1, y1, x2, y2, x, y); }
            public void close() { path.closePath(); }
            public void fill(int argb) { g.setColor(new Color(argb, true)); g.fill(path); path = new Path2D.Float(Path2D.WIND_EVEN_ODD); }
            public void stroke(int argb, float width) {
                g.setColor(new Color(argb, true)); g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(path); path = new Path2D.Float(Path2D.WIND_EVEN_ODD);
            }
        };
    }

    /** Rounded content card whose children wrap at the card's width. */
    static class Surface extends FlowColumn {
        private Color fill, stroke;
        Surface(int gap, Color fill, Color stroke) {
            super(gap); this.fill = fill; this.stroke = stroke;
            setBorder(BorderFactory.createEmptyBorder(22, 24, 24, 24));
        }
        void colors(Color fill, Color stroke) { this.fill = fill; this.stroke = stroke; repaint(); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            g.setColor(fill); g.fill(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, CARD_ARC, CARD_ARC));
            g.setColor(stroke); g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, CARD_ARC, CARD_ARC));
            g.dispose(); super.paintComponent(graphics);
        }
    }

    /** Pill-shaped action. PRIMARY is the one filled action of a screen; TONAL and ON_BRAND support it. */
    static final class Pill extends JButton {
        enum Kind { PRIMARY, TONAL, ON_BRAND }
        private final Kind kind;
        private final boolean dark;
        Pill(String label, String icon, Kind kind, boolean dark, Runnable action) {
            super(label); this.kind = kind; this.dark = dark;
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false); setRolloverEnabled(true);
            setBorder(BorderFactory.createEmptyBorder(12, 22, 12, 22)); setFont(font(Font.BOLD, 14)); setForeground(ink());
            if (icon != null) { setIcon(new GuideIcon(icon, 18, ink())); setIconTextGap(10); }
            if ("arrow".equals(icon)) setHorizontalTextPosition(SwingConstants.LEFT);
            putClientProperty(FlowColumn.NATURAL_WIDTH, true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); addActionListener(e -> action.run());
        }
        private Color ink() {
            return kind == Kind.PRIMARY ? onAccent(dark) : kind == Kind.ON_BRAND ? Color.WHITE : accent(dark);
        }
        private Color fill() {
            boolean over = getModel().isRollover() || getModel().isPressed();
            if (kind == Kind.ON_BRAND) return new Color(255, 255, 255, over ? 60 : 34);
            if (kind == Kind.TONAL) return over ? hover(dark) : tint(dark);
            return accent(dark);
        }
        @Override public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            Color ink = enabled ? ink() : muted(dark); setForeground(ink);
            if (getIcon() instanceof GuideIcon) { Icon next = ((GuideIcon) getIcon()).recolor(ink); setIcon(next); setDisabledIcon(next); }
        }
        @Override public Dimension getPreferredSize() {
            Dimension size = super.getPreferredSize(); return new Dimension(size.width, Math.max(46, size.height));
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics); int w = getWidth(), h = getHeight();
            g.setColor(isEnabled() ? fill() : line(dark));
            g.fill(new RoundRectangle2D.Float(2, 2, w - 4, h - 4, h - 4, h - 4));
            if (isFocusOwner() || (kind == Kind.PRIMARY && (getModel().isRollover() || getModel().isPressed()))) {
                g.setColor(kind == Kind.ON_BRAND ? Color.WHITE : foreground(dark)); g.setStroke(new BasicStroke(2f));
                g.draw(new RoundRectangle2D.Float(1, 1, w - 2, h - 2, h - 2, h - 2));
            }
            g.dispose(); super.paintComponent(graphics);
        }
    }

    /** Vertical content follows viewport width; the native layout handles all text wrapping. */
    static class Page extends FlowColumn implements Scrollable {
        private final boolean gutters;
        Page(boolean dark) { this(dark, true); }
        Page(boolean dark, boolean gutters) {
            super(0); this.gutters = gutters; setOpaque(true); setBackground(background(dark));
        }
        @Override public Insets getInsets() {
            Insets page = columnInsets(this);
            return gutters ? page : new Insets(4, page.left, 28, page.right);
        }
        public Dimension getPreferredScrollableViewportSize() { return new Dimension(800,600); }
        public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 24; }
        public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return r.height - 24; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
