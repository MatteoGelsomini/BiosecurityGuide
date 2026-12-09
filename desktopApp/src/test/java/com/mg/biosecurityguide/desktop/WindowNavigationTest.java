package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.Library;
import com.mg.biosecurityguide.data.QuizBank;
import com.mg.biosecurityguide.data.UserStore;
import org.junit.Assume;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.Rule;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

/** Opt-in native-window check: headless printAll tests cannot detect missed screen repaints. */
public class WindowNavigationTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void returningHomePaintsCardsWithoutHoverOrAnExtraRepaint() throws Exception {
        Main.configureRendering(System.getProperties());
        Assume.assumeFalse("Requires a graphical display (for example an isolated Xvfb)", GraphicsEnvironment.isHeadless());
        Robot robot = new Robot();
        robot.setAutoDelay(35);
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
            .getDefaultConfiguration().getBounds();
        Assume.assumeTrue("Requires a display at least 1200 by 840", screen.width >= 1200 && screen.height >= 840);
        Library library = Library.load();
        UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        Path screenshots = Path.of(System.getProperty("screenshots.dir", temp.getRoot().toString()));
        Files.createDirectories(screenshots);
        AtomicReference<GuidePanel> panel = new AtomicReference<>();
        AtomicReference<JFrame> frame = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                user.setTheme("Light");
                panel.set(new GuidePanel(library, user));
                JFrame window = new JFrame("Biosecurity Guide AU navigation test");
                window.setUndecorated(true);
                window.setContentPane(panel.get());
                window.setBounds(screen.x + 10, screen.y + 10, 1180, 820);
                frame.set(window);
                window.setVisible(true);
            });
            settle(robot);
            for (int width : new int[]{1180, 760}) {
                SwingUtilities.invokeAndWait(() -> frame.get().setSize(width, 820));
                settle(robot);
                for (String route : new String[]{"home", "category:aa-classes", "glossary", "topic:customs-depot-licence-s77g"}) {
                    SwingUtilities.invokeAndWait(() -> panel.get().navigate(route));
                    settle(robot);
                    // Include the previous view's non-zero scroll position in the navigation transition.
                    robot.mouseMove(screen.x + width - 60, screen.y + 600);
                    robot.mouseWheel(12);
                    settle(robot);
                    clickHome(robot, panel.get());
                    robot.mouseMove(screen.x + screen.width - 2, screen.y + screen.height - 2);
                    settle(robot);

                    AtomicReference<Rectangle> view = new AtomicReference<>();
                    List<Rectangle> visibleCards = new ArrayList<>();
                    SwingUtilities.invokeAndWait(() -> {
                        BrowseCard.Grid grid = find(panel.get(), BrowseCard.Grid.class);
                        assertNotNull(grid);
                        assertEquals(library.bundle.categories.size(), grid.getComponentCount());
                        JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, grid);
                        view.set(new Rectangle(viewport.getLocationOnScreen(), viewport.getSize()));
                        for (Component card : grid.getComponents()) {
                            assertTrue("Every category remains reachable", card.getY() + card.getHeight() <= grid.getHeight());
                            Rectangle visible = new Rectangle(card.getLocationOnScreen(), card.getSize()).intersection(view.get());
                            if (visible.width > 0 && visible.height > 30) {
                                visible.translate(-view.get().x, -view.get().y);
                                visibleCards.add(visible);
                            }
                        }
                    });
                    BufferedImage before = robot.createScreenCapture(view.get());
                    String name = "home-" + width + "-from-" + route.replace(':', '-');
                    ImageIO.write(before, "png", screenshots.resolve(name + ".png").toFile());
                    assertFalse("At least one category is visible without moving over it", visibleCards.isEmpty());
                    for (Rectangle card : visibleCards) {
                        long surfacePixels = 0;
                        for (int y = card.y; y < card.y + card.height; y++)
                            for (int x = card.x; x < card.x + card.width; x++)
                                if (before.getRGB(x, y) == Ui.surface(false).getRGB()) surfacePixels++;
                        assertTrue("Card surface must already be painted: " + name, surfacePixels > card.width * card.height / 2);
                    }
                    SwingUtilities.invokeAndWait(() -> panel.get().repaint());
                    settle(robot);
                    BufferedImage after = robot.createScreenCapture(view.get());
                    long changed = 0;
                    for (int y = 0; y < before.getHeight(); y++)
                        for (int x = 0; x < before.getWidth(); x++)
                            if (before.getRGB(x, y) != after.getRGB(x, y)) changed++;
                    if (changed != 0) ImageIO.write(after, "png", screenshots.resolve(name + "-after-repaint.png").toFile());
                    assertEquals("Home content must not need an extra repaint: " + name, 0, changed);
                }
            }
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                if (panel.get() != null) panel.get().close();
                if (frame.get() != null) frame.get().dispose();
            });
        }
    }

    @Test public void keyboardReviewKeepsTheExactSourceLinkVisibleAfterReturning() throws Exception {
        Main.configureRendering(System.getProperties());
        Assume.assumeFalse(GraphicsEnvironment.isHeadless());
        Robot robot = new Robot();
        robot.setAutoDelay(25);
        Library library = Library.load();
        UserStore user = new UserStore(temp.getRoot().toPath().resolve("quiz-review.json"));
        String topic = "bmsb-seasonal-measures";
        // Draw questions that cite the same guide so restoring by button label alone cannot pass.
        user.rememberQuizQuestions(QuizBank.load(library).questions().stream()
            .filter(q -> !q.topics.contains(topic)).map(q -> q.id).toList());
        JFrame frame = onEdt(() -> {
            JFrame window = new JFrame();
            window.setUndecorated(true);
            window.setContentPane(new GuidePanel(library, user));
            window.setBounds(20, 20, 1000, 680);
            window.setVisible(true);
            return window;
        });
        GuidePanel panel = onEdt(() -> (GuidePanel) frame.getContentPane());
        try {
            SwingUtilities.invokeAndWait(() -> {
                panel.navigate("quiz");
                button(panel, "Start quiz").doClick(0);
                for (int i = 1; i <= 10; i++) {
                    find(panel, JToggleButton.class).doClick(0);
                    button(panel, "Check answer").doClick(0);
                    button(panel, i == 10 ? "See results" : "Next question").doClick(0);
                }
            });
            settle(robot);
            Set<String> visited = new HashSet<>();
            String label = "Read guide: " + library.topic(topic).title;
            for (int i = 0; i < 180 && visited.size() < 4; i++) {
                press(robot, KeyEvent.VK_TAB);
                Component focus = onEdt(WindowNavigationTest::focusOwner);
                if (onEdt(() -> focus != null && label.equals(focus.getAccessibleContext().getAccessibleName()))) {
                    assertTrue("Tab must reveal each source link", onEdt(() -> fullyVisible(focus)));
                    visited.add(onEdt(focus::getName));
                }
            }
            assertEquals("Reached four different links to the same guide", 4, visited.size());
            String original = onEdt(() -> focusOwner().getName());
            int position = onEdt(() -> viewport(focusOwner()).getViewPosition().y);
            assertTrue("Review has scrolled beyond its first page", position > 0);
            press(robot, KeyEvent.VK_SPACE);
            settle(robot);
            assertTrue("The guide receives keyboard focus", onEdt(() -> focusOwner() instanceof JEditorPane));
            robot.keyPress(KeyEvent.VK_ALT);
            press(robot, KeyEvent.VK_LEFT);
            robot.keyRelease(KeyEvent.VK_ALT);
            settle(robot);
            assertEquals(original, onEdt(() -> focusOwner().getName()));
            assertTrue("Back must show the originating question's link", onEdt(() -> fullyVisible(focusOwner())));
            assertEquals(position, (int) onEdt(() -> viewport(focusOwner()).getViewPosition().y));
        } finally {
            SwingUtilities.invokeAndWait(() -> { panel.close(); frame.dispose(); });
        }
    }

    private static void press(Robot robot, int key) {
        robot.keyPress(key); robot.keyRelease(key); robot.waitForIdle();
    }
    private static Component focusOwner() {
        return KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
    }
    private static JViewport viewport(Component c) {
        return (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, c);
    }
    private static boolean fullyVisible(Component c) {
        JViewport viewport = viewport(c);
        Rectangle bounds = SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), viewport);
        return new Rectangle(viewport.getExtentSize()).contains(bounds);
    }
    @Test public void settingsKeepKeyboardControlsVisibleAtMinimumWindowSize() throws Exception {
        Assume.assumeFalse(GraphicsEnvironment.isHeadless());
        Main.configureRendering(System.getProperties());
        Library library = Library.load();
        UserStore user = new UserStore(temp.getRoot().toPath().resolve("settings.json"));
        user.setTheme("Light");
        JFrame frame = onEdt(() -> {
            JFrame window = new JFrame("Settings");
            window.setUndecorated(true);
            window.setContentPane(new GuidePanel(library, user));
            window.setSize(760, 560);
            window.setVisible(true);
            window.toFront();
            return window;
        });
        try {
            Robot robot = new Robot();
            GuidePanel panel = (GuidePanel) frame.getContentPane();
            onEdt(() -> { button(panel, "Settings").doClick(); return null; });
            settle(robot);
            assertEquals("Theme mode", onEdt(() -> focusOwner().getAccessibleContext().getAccessibleName()));
            onEdt(() -> { SettingsViewTest.select(panel, "Colour palette", "Custom"); return null; });
            settle(robot);
            assertEquals("Accent colour", onEdt(() -> focusOwner().getAccessibleContext().getAccessibleName()));
            onEdt(() -> {
                SettingsViewTest.named(panel, "Accent colour", JTextField.class).setText("#763650");
                SettingsViewTest.named(panel, "Background colour", JTextField.class).setText("#F4EBEF");
                return null;
            });
            for (int step = 0; step < 7; step++) {
                if ("Apply colours".equals(onEdt(() -> focusOwner().getAccessibleContext().getAccessibleName()))) break;
                robot.keyPress(KeyEvent.VK_TAB); robot.keyRelease(KeyEvent.VK_TAB); settle(robot);
            }
            assertEquals("Apply colours", onEdt(() -> focusOwner().getAccessibleContext().getAccessibleName()));
            assertTrue(onEdt(() -> fullyVisible(focusOwner())));
            Path screenshots = Path.of(System.getProperty("screenshots.dir", temp.getRoot().toString()));
            Files.createDirectories(screenshots);
            ImageIO.write(robot.createScreenCapture(onEdt(frame::getBounds)), "png", screenshots.resolve("settings-custom-compact.png").toFile());
            robot.keyPress(KeyEvent.VK_SPACE); robot.keyRelease(KeyEvent.VK_SPACE); settle(robot);
            assertEquals("Custom", new UserStore(temp.getRoot().toPath().resolve("settings.json")).palette);
            assertEquals("Colour palette", onEdt(() -> focusOwner().getAccessibleContext().getAccessibleName()));
            onEdt(() -> {
                panel.activate("media:treatment-document-workflow");
                JDialog viewer = null;
                for (Window window : frame.getOwnedWindows()) {
                    if (window instanceof JDialog dialog && dialog.isShowing()) viewer = dialog;
                }
                assertNotNull("The illustration opened as a modeless window", viewer);
                MediaViewer.ViewerPage previous = (MediaViewer.ViewerPage) viewer.getContentPane();
                previous.zoom.setSelectedIndex(2);
                SettingsViewTest.select(panel, "Colour palette", "Ocean");
                MediaViewer.ViewerPage current = (MediaViewer.ViewerPage) viewer.getContentPane();
                assertEquals(2, current.zoom.getSelectedIndex());
                assertEquals(new Color(user.colours(false).background), current.getBackground());
                return null;
            });
        } finally {
            onEdt(() -> { ((GuidePanel) frame.getContentPane()).close(); frame.dispose(); return null; });
        }
    }

    private static <T> T onEdt(Callable<T> read) throws Exception {
        FutureTask<T> task = new FutureTask<>(read);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static void settle(Robot robot) throws Exception {
        robot.waitForIdle();
        Thread.sleep(350);
        robot.waitForIdle();
    }

    private static void clickHome(Robot robot, GuidePanel panel) throws Exception {
        AtomicReference<Point> position = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            AbstractButton home = button(panel, "Home");
            assertNotNull(home);
            Point point = home.getLocationOnScreen();
            point.translate(home.getWidth() / 2, home.getHeight() / 2);
            position.set(point);
        });
        robot.mouseMove(position.get().x, position.get().y);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
    }

    private static AbstractButton button(Container root, String name) {
        for (Component child : root.getComponents()) {
            if (child instanceof AbstractButton && name.equals(child.getAccessibleContext().getAccessibleName())) return (AbstractButton) child;
            if (child instanceof Container) {
                AbstractButton result = button((Container) child, name);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static <T> T find(Container root, Class<T> type) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container) {
                T result = find((Container) child, type);
                if (result != null) return result;
            }
        }
        return null;
    }
}
