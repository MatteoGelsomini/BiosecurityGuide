package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;

/** Renders the screens a design review needs, in both appearances and at the supported window extremes. */
public class VisualTourTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void illustratedGuideFitsDifferentNativeScrollbarWidths() throws Exception {
        Library library = Library.load(); UserStore user = new UserStore(temp.getRoot().toPath().resolve("scrollbar-user.json"));
        user.setTheme("Light"); AtomicReference<GuidePanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> panel.set(new GuidePanel(library, user)));
        try {
            for (int scrollbarWidth : new int[]{12, 15, 22}) {
                SwingUtilities.invokeAndWait(() -> {
                    panel.get().navigate("topic:methyl-bromide-fumigation-record");
                    JScrollPane scroll = (JScrollPane) panel.get().reader.getParent().getParent();
                    scroll.getVerticalScrollBar().setPreferredSize(new Dimension(scrollbarWidth, 48));
                });
                capture(panel.get(), "tour-native-scrollbar-" + scrollbarWidth, 760, 560);
            }
        } finally { SwingUtilities.invokeAndWait(() -> panel.get().close()); }
    }

    @Test public void paletteNightsAndTheCustomColourEditorRender() throws Exception {
        Library library = Library.load(); int profile = 0;
        for (String palette : new String[]{"Ocean", "Plum"}) {
            UserStore user = new UserStore(temp.getRoot().toPath().resolve("palette-" + profile++ + ".json"));
            user.setTheme("Dark"); user.setPalette(palette); AtomicReference<GuidePanel> panel = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> panel.set(new GuidePanel(library, user)));
            try { capture(panel.get(), "tour-home-" + palette.toLowerCase() + "-dark", 1180, 820); }
            finally { SwingUtilities.invokeAndWait(() -> panel.get().close()); }
        }
        for (String appearance : new String[]{"Light", "Dark"}) {
            UserStore user = new UserStore(temp.getRoot().toPath().resolve("palette-" + profile++ + ".json"));
            user.setTheme(appearance); user.setCustomColours("#88500F", "#F2E4CD"); AtomicReference<GuidePanel> panel = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> panel.set(new GuidePanel(library, user)));
            try {
                SwingUtilities.invokeAndWait(() -> { panel.get().navigate("settings"); button(panel.get(), "Edit custom colours").doClick(); });
                String suffix = "-" + appearance.toLowerCase();
                capture(panel.get(), "tour-settings-custom" + suffix, 1180, 820);
                // The narrowest window: the colour rows must wrap instead of widening the page.
                capture(panel.get(), "tour-settings-custom-narrow" + suffix, 760, 760);
            } finally { SwingUtilities.invokeAndWait(() -> panel.get().close()); }
        }
    }

    @Test public void everyScreenRendersInBothAppearancesAndAtWindowExtremes() throws Exception {
        Library library = Library.load(); UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        for (String appearance : new String[]{"Light", "Dark"}) {
            user.setTheme(appearance); String suffix = "-" + appearance.toLowerCase();
            AtomicReference<GuidePanel> panel = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> panel.set(new GuidePanel(library, user)));
            try {
                for (String route : new String[]{"home", "category:customs", "topic:customs-depot-licence-s77g", "bookmarks", "glossary", "about", "sources", "quiz", "settings"}) {
                    SwingUtilities.invokeAndWait(() -> panel.get().navigate(route));
                    capture(panel.get(), "tour-" + route.replace(':', '-') + suffix, 1180, 820);
                }
                // Tall captures show what sits below the first screen: overview labels, the content date and the correction links.
                for (String[] tall : new String[][]{{"home", "1750"}, {"category:aa-classes", "2600"}, {"topic:aa-class-4-4", "1500"}, {"about", "2000"}}) {
                    SwingUtilities.invokeAndWait(() -> panel.get().navigate(tall[0]));
                    capture(panel.get(), "tour-tall-" + tall[0].replace(':', '-') + suffix, 1180, Integer.parseInt(tall[1]));
                }
                SwingUtilities.invokeAndWait(() -> panel.get().navigate("quiz"));
                capture(panel.get(), "tour-quiz-wide" + suffix, 1680, 900);
                SwingUtilities.invokeAndWait(() -> button(panel.get(), "Start quiz").doClick());
                capture(panel.get(), "tour-quiz-question" + suffix, 1180, 820);
                SwingUtilities.invokeAndWait(() -> {
                    AbstractButton first = firstOption(panel.get()); assertNotNull(first); first.doClick();
                    button(panel.get(), "Check answer").doClick();
                });
                capture(panel.get(), "tour-quiz-feedback" + suffix, 1180, 820);
                SwingUtilities.invokeAndWait(() -> {
                    for (int i = 0; i < 10; i++) {
                        if (button(panel.get(), "Check answer") != null) { firstOption(panel.get()).doClick(); button(panel.get(), "Check answer").doClick(); }
                        AbstractButton next = button(panel.get(), "Next question");
                        (next != null ? next : button(panel.get(), "See results")).doClick();
                    }
                });
                capture(panel.get(), "tour-quiz-results" + suffix, 1180, 820);
                SwingUtilities.invokeAndWait(() -> panel.get().navigate("home"));
                capture(panel.get(), "tour-home-wide" + suffix, 1680, 900);
                capture(panel.get(), "tour-home-narrow" + suffix, 760, 560);
                SwingUtilities.invokeAndWait(() -> panel.get().navigate("topic:customs-depot-licence-s77g"));
                capture(panel.get(), "tour-topic-wide" + suffix, 1680, 900);
                capture(panel.get(), "tour-topic-narrow" + suffix, 760, 560);
                // Callouts, an example, a table and an illustration card, which only an illustrated guide has together.
                SwingUtilities.invokeAndWait(() -> panel.get().navigate("topic:methyl-bromide-fumigation-record"));
                capture(panel.get(), "tour-blocks-top" + suffix, 1180, 820);
                String[][] stops = {{"callout", "The factsheet identifies a typographical"}, {"example", "Fictional training extract only"}, {"figure", "A simplified document relationship"}};
                for (String[] stop : stops) {
                    SwingUtilities.invokeAndWait(() -> reveal(panel.get(), stop[1]));
                    capture(panel.get(), "tour-blocks-" + stop[0] + suffix, 1180, 820);
                }
                capture(panel.get(), "tour-blocks-narrow" + suffix, 760, 560);
                capture(panel.get(), "tour-blocks-wide" + suffix, 1680, 900);
                SwingUtilities.invokeAndWait(() -> reveal(panel.get(), "Fictional training extract only"));
                capture(panel.get(), "tour-blocks-wide-reading" + suffix, 1680, 900);
                viewer("treatment-document-workflow", appearance.equals("Dark"), "tour-illustration" + suffix);
                icons(appearance.equals("Dark"), "tour-icons" + suffix);
            } finally { SwingUtilities.invokeAndWait(() -> panel.get().close()); }
        }
    }

    private static AbstractButton firstOption(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof JRadioButton || c instanceof JCheckBox) return (AbstractButton) c;
            if (c instanceof Container) { AbstractButton found = firstOption((Container) c); if (found != null) return found; }
        }
        return null;
    }
    private static AbstractButton button(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton && name.equals(c.getAccessibleContext().getAccessibleName())) return (AbstractButton) c;
            if (c instanceof Container) { AbstractButton found = button((Container) c, name); if (found != null) return found; }
        }
        return null;
    }
    /** Every icon at the sizes the interfaces use, for reviewing the set as a whole. */
    private static void icons(boolean dark, String name) throws Exception {
        java.util.List<String> names = new java.util.ArrayList<>(com.mg.biosecurityguide.design.IconShapes.names());
        int columns = 6, cell = 150, rows = (names.size() + columns - 1) / columns;
        BufferedImage image = new BufferedImage(columns * cell, rows * 130 + 20, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = Ui.smooth(image.createGraphics()); g.setColor(Ui.background(dark)); g.fillRect(0, 0, image.getWidth(), image.getHeight());
        for (int i = 0; i < names.size(); i++) {
            int x = (i % columns) * cell + 20, y = (i / columns) * 130 + 20;
            new GuideIcon(names.get(i), 48, Ui.foreground(dark)).paintIcon(null, g, x, y);
            new GuideIcon(names.get(i), 24, Ui.accent(dark)).paintIcon(null, g, x + 62, y);
            new GuideIcon(names.get(i), 18, Ui.muted(dark)).paintIcon(null, g, x + 62, y + 30);
            g.setFont(Ui.font(Font.PLAIN, 12)); g.setColor(Ui.muted(dark)); g.drawString(names.get(i), x, y + 70);
        }
        // The brand mark at the sizes the apps use (sidebar 38, About 44) and large enough to check its detail.
        int right = image.getWidth() - 20;
        for (int size : new int[]{96, 44, 38}) { right -= size; new Ui.Mark(size).paintIcon(null, g, right, image.getHeight() - 20 - size); right -= 16; }
        g.dispose();
        Path directory = Paths.get(System.getProperty("screenshots.dir")); Files.createDirectories(directory);
        ImageIO.write(image, "png", directory.resolve(name + ".png").toFile());
    }
    /** The full-size illustration window, drawn without the window itself. */
    private static void viewer(String id, boolean dark, String name) throws Exception {
        GuideMedia media = GuideMedia.load(); MediaAsset asset = media.find(id); assertNotNull(asset);
        BufferedImage bitmap; try (java.io.InputStream stream = media.open(id)) { bitmap = ImageIO.read(stream); }
        Path directory = Paths.get(System.getProperty("screenshots.dir")); Files.createDirectories(directory);
        AtomicReference<JPanel> viewer = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> { viewer.set(MediaViewer.content(asset, bitmap, dark, () -> { })); viewer.get().setSize(1100, 800); for (int i = 0; i < 3; i++) layout(viewer.get()); });
        // The picture is fitted to the window by a resize event, which is delivered between these two steps.
        SwingUtilities.invokeAndWait(() -> {
            JPanel content = viewer.get(); for (int i = 0; i < 3; i++) layout(content);
            AbstractButton close = button(content, "Close"); assertNotNull(close);
            assertTrue("Close stays inside the window", close.getY() + close.getHeight() <= 800 && SwingUtilities.convertPoint(close, 0, 0, content).y < 120);
            assertFits(content, name);
            BufferedImage image = new BufferedImage(1100, 800, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics(); content.printAll(graphics); graphics.dispose();
            try { ImageIO.write(image, "png", directory.resolve(name + ".png").toFile()); }
            catch (java.io.IOException e) { throw new RuntimeException(e); }
        });
    }
    /** Scrolls the guide reader so the given passage sits in the upper part of the window. */
    private static void reveal(Container root, String passage) {
        for (Component c : root.getComponents()) {
            if (c instanceof JEditorPane && c.getParent() instanceof JViewport && c.isShowing() || c instanceof JEditorPane && c.getParent() instanceof JViewport && c.getHeight() > 2000) {
                JEditorPane pane = (JEditorPane) c;
                try {
                    String text = pane.getDocument().getText(0, pane.getDocument().getLength()); int at = text.indexOf(passage);
                    if (at < 0) continue;
                    Rectangle spot = pane.modelToView2D(at).getBounds();
                    ((JViewport) pane.getParent()).setViewPosition(new Point(0, Math.max(0, spot.y - 260)));
                } catch (javax.swing.text.BadLocationException e) { throw new RuntimeException(e); }
            } else if (c instanceof Container) reveal((Container) c, passage);
        }
    }
    /** A page wider than its viewport means clipped text and a horizontal scrollbar. */
    private static void assertFits(Container root, String name) {
        // The panel is never on screen here, so visibility is followed by hand instead of isShowing().
        for (Component c : root.getComponents()) {
            if (!c.isVisible()) continue;
            if (c instanceof JViewport && ((JViewport) c).getView() != null)
                assertTrue(name + ": " + ((JViewport) c).getView().getClass().getName()
                    + " content overflows horizontally by " + (((JViewport) c).getView().getWidth() - c.getWidth())
                    + " px (view=" + ((JViewport) c).getView().getSize() + ", viewport=" + c.getSize() + ")",
                    ((JViewport) c).getView().getWidth() <= c.getWidth());
            if (c instanceof Container) assertFits((Container) c, name);
        }
    }
    private static void layout(Container parent) {
        parent.doLayout(); for (Component child : parent.getComponents()) if (child instanceof Container) layout((Container) child);
    }
    private static void capture(GuidePanel panel, String name, int width, int height) throws Exception {
        Path directory = Paths.get(System.getProperty("screenshots.dir")); Files.createDirectories(directory);
        // Let debounced re-rendering after a resize settle before drawing.
        SwingUtilities.invokeAndWait(() -> { panel.setSize(width, height); for (int i = 0; i < 3; i++) layout(panel); });
        Thread.sleep(260);
        SwingUtilities.invokeAndWait(() -> {
            for (int i = 0; i < 3; i++) layout(panel);
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics(); panel.printAll(graphics); graphics.dispose();
            try { ImageIO.write(image, "png", directory.resolve(name + ".png").toFile()); }
            catch (java.io.IOException e) { throw new RuntimeException(e); }
            assertFits(panel, name);
        });
        assertTrue(Files.size(directory.resolve(name + ".png")) > 10000);
    }
}
