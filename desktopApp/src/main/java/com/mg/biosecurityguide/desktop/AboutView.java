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

/** Product information, privacy policy and selectable licence texts in one offline page. */
final class AboutView extends FlowColumn implements Scrollable {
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
        getAccessibleContext().setAccessibleName("About Biosecurity Guide AU, privacy and licences");

        add(Ui.overline("ABOUT THE APP", Ui.accent(dark)));
        RoundedColumn identity = new RoundedColumn(8);
        JLabel brand = Ui.label("Biosecurity Guide AU", 25, true, Ui.foreground(dark));
        brand.setIcon(new Ui.Mark(44));
        brand.setIconTextGap(14);
        identity.add(brand);
        identity.add(copy("An independent Australian reference by Matteo Gelsomini.", 14, true));
        identity.add(copy("Version " + library.bundle.version + "  ·  Available offline", 13, true));
        identity.add(copy(library.bundle.topics.size() + " guides   /   " + library.bundle.glossary.size()
            + " glossary terms   /   " + library.bundle.categories.size() + " categories", 13, true));
        add(identity);

        FlowColumn heading = new FlowColumn(6);
        heading.add(Ui.label("Licences & attribution", 21, true, Ui.foreground(dark)));
        heading.add(copy("Read the full notices here. All texts are included in the app and available offline.", 14, true));
        add(heading);
        FlowColumn list = new FlowColumn(10);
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

        RoundedColumn feedback = new RoundedColumn(10);
        feedback.add(section("Corrections & updates", "clipboard"));
        feedback.add(copy(Feedback.REPORT_HINT, 14, false));
        feedback.add(Ui.link(Feedback.REPORT_LABEL, "arrow", dark, () -> open.accept(Feedback.REPORT_URL)));
        feedback.add(copy("The app does not update itself. Newer versions are published on the releases page.", 14, false));
        feedback.add(Ui.link("Check for a newer version", "arrow", dark, () -> open.accept(Feedback.RELEASES_URL)));
        add(feedback);

        RoundedColumn privacy = new RoundedColumn(10);
        privacy.add(section("Offline & private", "shield"));
        privacy.add(copy("No account, server, telemetry or background updates. External source links open in your browser. Install a newer version to update the guide; bookmarks and preferences stay local.", 14, false));
        privacy.add(copy("The complete Android app privacy policy is included for offline reading.", 14, true));
        FlowColumn policyBody = new FlowColumn(10);
        String policy;
        try { policy = PrivacyPolicy.read(); }
        catch (IOException error) { policy = PrivacyPolicy.LOAD_ERROR; }
        JTextArea policyText = copy(policy, 14, false);
        policyText.getAccessibleContext().setAccessibleName("Full privacy policy for Biosecurity Guide AU");
        policyBody.add(policyText);
        policyBody.setVisible(false);
        JButton readPolicy = Ui.link("Read privacy policy", "shield", dark, () -> {
            policyBody.setVisible(true); revalidate(); repaint(); policyText.requestFocusInWindow();
        });
        readPolicy.getAccessibleContext().setAccessibleDescription("Read the full Android app privacy policy offline without opening a browser.");
        privacy.add(readPolicy);
        privacy.add(policyBody);
        policyBody.add(Ui.link("Close privacy policy", "up", dark, () -> {
            policyBody.setVisible(false); revalidate(); repaint(); readPolicy.requestFocusInWindow();
            readPolicy.scrollRectToVisible(new Rectangle(0, 0, readPolicy.getWidth(), readPolicy.getHeight()));
        }));
        privacy.add(Ui.link("Open privacy policy online", "arrow", dark, () -> open.accept(PrivacyPolicy.ONLINE_URL)));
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
        text.setFont(Ui.font(Font.PLAIN, size * scale));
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

    private class RoundedColumn extends Ui.Surface {
        RoundedColumn(int gap) { super(gap, Ui.surface(dark), Ui.line(dark)); }
    }
    @Override public Insets getInsets() { return Ui.columnInsets(this); }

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

    private final class DisclosureButton extends JButton implements FlowColumn.WidthAware {
        private final String id;
        DisclosureButton(LicenceNotices.Notice notice) {
            super("<html><b>" + Html.escape(notice.title) + "</b><br><span style='font-size:" + Math.round(12 * scale)
                + "pt;color:" + Ui.hex(Ui.muted(dark)) + "'>" + Html.escape(notice.description) + "</span></html>");
            id = notice.id;
            setFont(Ui.font(Font.PLAIN, 16 * scale));
            setForeground(Ui.foreground(dark));
            setIcon(new GuideIcon(notice.icon, 24, Ui.accent(dark)));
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
