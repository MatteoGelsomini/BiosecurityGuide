package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import javax.swing.*;
import javax.swing.text.View;
import javax.swing.plaf.basic.BasicHTML;
import java.awt.*;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Product information and full, selectable licence texts in one offline page. */
final class AboutView extends AboutViewColumn implements Scrollable {
    private final Map<String, LicenceCard> licences = new LinkedHashMap<>();
    private final Set<String> expanded;
    private final boolean dark;
    private final float scale;

    AboutView(Library library, UserStore user, boolean dark, Set<String> expanded, Consumer<String> open) {
        super(18);
        this.expanded = expanded;
        this.dark = dark;
        scale = user.scale();
        setOpaque(true);
        setBackground(Ui.background(dark));
        setBorder(BorderFactory.createEmptyBorder(28, 32, 32, 32));
        getAccessibleContext().setAccessibleName("About Biosecurity Guide and licences");

        add(Ui.label("ABOUT THE APP", 11, true, Ui.accent(dark)));
        RoundedColumn identity = new RoundedColumn(8);
        JLabel brand = Ui.label("Biosecurity Guide", 25, true, Ui.foreground(dark));
        brand.setIcon(new GuideIcon("shield", 32, Ui.accent(dark)));
        brand.setIconTextGap(14);
        identity.add(brand);
        identity.add(copy("An independent Australian reference by MatteoGelsomini.", 14, true));
        identity.add(copy("Version " + library.bundle.version + "  ·  Available offline", 13, true));
        identity.add(copy(library.bundle.topics.size() + " guides   /   " + library.bundle.glossary.size()
            + " glossary terms   /   " + library.bundle.categories.size() + " categories", 13, true));
        add(identity);

        AboutViewColumn heading = new AboutViewColumn(6);
        heading.add(Ui.label("Licences & attribution", 21, true, Ui.foreground(dark)));
        heading.add(copy("Read the full notices here. All texts are included in the app and available offline.", 14, true));
        add(heading);
        AboutViewColumn list = new AboutViewColumn(10);
        for (LicenceNotices.Notice notice : LicenceNotices.all()) {
            LicenceCard card = new LicenceCard(notice);
            licences.put(notice.id, card);
            list.add(card);
        }
        add(list);

        RoundedColumn scope = new RoundedColumn(10);
        scope.add(section("Scope & source editions", "book"));
        scope.add(copy("This is not an official government product. Some AA pages are scope overviews, not complete operational checklists. Source editions vary, including older customs manuals. The assembly date does not establish that every rule is current. Follow the applicable directions and approval conditions.", 14, false));
        scope.add(Ui.link("Browse source documents", "arrow", dark, () -> open.accept("sources")));
        add(scope);

        RoundedColumn privacy = new RoundedColumn(10);
        privacy.add(section("Offline & private", "shield"));
        privacy.add(copy("No account, server, telemetry or background updates. External source links open in your browser. Install a newer version to update the guide; bookmarks and preferences stay local.", 14, false));
        add(privacy);
        add(copy("Content assembled " + library.bundle.snapshotDate + "  ·  Build " + library.bundle.commit, 12, true));
    }

    private JLabel section(String title, String icon) {
        JLabel label = Ui.label(title, 17, true, Ui.foreground(dark));
        label.setIcon(new GuideIcon(icon, 20, Ui.accent(dark)));
        label.setIconTextGap(10);
        return label;
    }

    private JTextArea copy(String value, int size, boolean muted) {
        JTextArea text = new JTextArea(value);
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setBorder(BorderFactory.createEmptyBorder());
        text.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, Math.round(size * scale)));
        text.setForeground(muted ? Ui.muted(dark) : Ui.foreground(dark));
        text.setCaretColor(Ui.foreground(dark));
        text.getAccessibleContext().setAccessibleName(value);
        return text;
    }

    void reveal(String id) {
        LicenceCard card = licences.get(id);
        if (card == null) return;
        SwingUtilities.invokeLater(() -> card.scrollRectToVisible(new Rectangle(0, 0, card.getWidth(), card.header.getHeight())));
    }

    boolean isExpanded(String id) { return expanded.contains(id); }
    String visibleText(String id) {
        LicenceCard card = licences.get(id);
        return card == null || card.text == null || !isExpanded(id) ? "" : card.text.getText();
    }

    private class RoundedColumn extends AboutViewColumn {
        RoundedColumn(int gap) {
            super(gap);
            setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Ui.surface(dark));
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
            g.setColor(Ui.line(dark));
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    private final class LicenceCard extends RoundedColumn {
        private final LicenceNotices.Notice notice;
        private final DisclosureButton header;
        private JTextArea text;
        private JButton collapse;

        LicenceCard(LicenceNotices.Notice notice) {
            super(14);
            this.notice = notice;
            setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
            header = new DisclosureButton(notice);
            header.addActionListener(e -> setExpanded(!isExpanded(notice.id)));
            add(header);
            setExpanded(isExpanded(notice.id));
        }

        void setExpanded(boolean show) {
            if (show) {
                expanded.add(notice.id);
                if (text == null) {
                    String fullText;
                    try { fullText = notice.read(); }
                    catch (IOException e) { fullText = "The bundled licence could not be loaded. Please reinstall this version of the app."; }
                    text = copy(fullText, 14, false);
                    text.getAccessibleContext().setAccessibleName("Full text of " + notice.title);
                    text.setBorder(BorderFactory.createEmptyBorder(2, 10, 8, 10));
                    add(text);
                    collapse = Ui.link("Collapse " + notice.title, "up", dark, () -> {
                        setExpanded(false);
                        header.requestFocusInWindow();
                        scrollRectToVisible(new Rectangle(0, 0, getWidth(), header.getHeight()));
                    });
                    add(collapse);
                }
            } else expanded.remove(notice.id);
            if (text != null) { text.setVisible(show); collapse.setVisible(show); }
            header.getAccessibleContext().setAccessibleDescription(notice.description + (show ? ". Expanded; activate to collapse." : ". Collapsed; activate to read the full text."));
            revalidate();
            repaint();
        }
    }

    private final class DisclosureButton extends JButton implements AboutViewColumn.WidthAware {
        private final String id;
        DisclosureButton(LicenceNotices.Notice notice) {
            super("<html><b>" + Html.escape(notice.title) + "</b><br><span style='font-size:" + Math.round(12 * scale)
                + "pt;color:" + Ui.hex(Ui.muted(dark)) + "'>" + Html.escape(notice.description) + "</span></html>");
            id = notice.id;
            setFont(new Font(Font.SANS_SERIF, Font.PLAIN, Math.round(16 * scale)));
            setForeground(Ui.foreground(dark));
            setIcon(new GuideIcon(notice.icon, 26, Ui.accent(dark)));
            setIconTextGap(14);
            setHorizontalAlignment(SwingConstants.LEFT);
            setMargin(new Insets(8, 10, 8, 38));
            putClientProperty("JButton.buttonType", "borderless");
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName(notice.title);
        }
        @Override public Dimension getPreferredSize() { return new Dimension(340, heightForWidth(getWidth() > 0 ? getWidth() : 600)); }
        public int heightForWidth(int width) {
            View html = (View) getClientProperty(BasicHTML.propertyKey);
            if (html == null) return super.getPreferredSize().height;
            html.setSize(Math.max(120, width - 96), 0);
            return Math.max(58, (int) Math.ceil(html.getPreferredSpan(View.Y_AXIS)) + 20);
        }
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            new GuideIcon(isExpanded(id) ? "up" : "down", 18, Ui.accent(dark)).paintIcon(this, graphics, getWidth() - 28, (getHeight() - 18) / 2);
        }
    }

    public Dimension getPreferredScrollableViewportSize() { return new Dimension(800, 650); }
    public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 24; }
    public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return Math.max(24, r.height - 24); }
    public boolean getScrollableTracksViewportWidth() { return true; }
    public boolean getScrollableTracksViewportHeight() { return false; }
}

/** Measures wrapped text at the available width, without cached BoxLayout heights. */
class AboutViewColumn extends JPanel {
    interface WidthAware { int heightForWidth(int width); }
    private final int gap;
    AboutViewColumn(int gap) {
        this.gap = gap;
        setOpaque(false);
        setLayout(new LayoutManager() {
            public void addLayoutComponent(String name, Component child) { }
            public void removeLayoutComponent(Component child) { }
            public Dimension preferredLayoutSize(Container parent) { return measure(getWidth() > 0 ? getWidth() : 800, false); }
            public Dimension minimumLayoutSize(Container parent) { return new Dimension(100, 0); }
            public void layoutContainer(Container parent) { measure(getWidth(), true); }
        });
    }
    private Dimension measure(int totalWidth, boolean apply) {
        Insets insets = getInsets();
        int width = Math.max(120, totalWidth - insets.left - insets.right);
        int y = insets.top;
        boolean first = true;
        for (Component child : getComponents()) {
            if (!child.isVisible()) continue;
            if (!first) y += gap;
            first = false;
            int height;
            if (child instanceof AboutViewColumn) {
                height = ((AboutViewColumn) child).measure(width, false).height;
            } else if (child instanceof JTextArea) {
                JTextArea text = (JTextArea) child;
                Insets padding = text.getInsets();
                View view = text.getUI().getRootView(text);
                view.setSize(Math.max(1, width - padding.left - padding.right), Integer.MAX_VALUE);
                height = (int) Math.ceil(view.getPreferredSpan(View.Y_AXIS)) + padding.top + padding.bottom;
            } else if (child instanceof WidthAware) {
                height = ((WidthAware) child).heightForWidth(width);
            } else height = child.getPreferredSize().height;
            if (apply) child.setBounds(insets.left, y, width, height);
            y += height;
        }
        return new Dimension(width + insets.left + insets.right, y + insets.bottom);
    }
    @Override public void setBounds(int x, int y, int width, int height) {
        boolean changed = width != getWidth();
        super.setBounds(x, y, width, height);
        if (changed) revalidate();
    }
}
