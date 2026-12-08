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

    @Test public void everyScreenRendersInBothAppearancesAndAtWindowExtremes() throws Exception {
        Library library = Library.load(); UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        for (String appearance : new String[]{"Light", "Dark"}) {
            user.setTheme(appearance); String suffix = "-" + appearance.toLowerCase();
            AtomicReference<GuidePanel> panel = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> panel.set(new GuidePanel(library, user)));
            try {
                for (String route : new String[]{"home", "category:customs", "topic:customs-depot-licence-s77g", "bookmarks", "glossary", "about", "sources", "quiz"}) {
                    SwingUtilities.invokeAndWait(() -> panel.get().navigate(route));
                    capture(panel.get(), "tour-" + route.replace(':', '-') + suffix, 1180, 820);
                }
                capture(panel.get(), "tour-quiz-wide" + suffix, 1680, 900);
                SwingUtilities.invokeAndWait(() -> button(panel.get(), "Start practice").doClick());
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
        });
        assertTrue(Files.size(directory.resolve(name + ".png")) > 10000);
    }
}
