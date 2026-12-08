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
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

public class DesktopTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    @Test public void installedAndPortableProfilesAreSeparate() throws Exception {
        Path home = temp.getRoot().toPath();
        assertEquals(home.resolve(".local/share/BiosecurityGuide/user.json"), DesktopPaths.installedProfile("Linux", Collections.emptyMap(), home));
        assertEquals(home.resolve("AppData/Roaming/BiosecurityGuide/user.json"), DesktopPaths.installedProfile("Windows 11", Collections.emptyMap(), home));
        assertEquals(home.resolve("profile/BiosecurityGuide/user.json"), DesktopPaths.installedProfile("Linux", Collections.singletonMap("XDG_DATA_HOME", home.resolve("profile").toString()), home));
        Path linux = home.resolve("portable with spaces/lib/app/desktopApp.jar"); Files.createDirectories(linux.getParent()); Files.write(linux, new byte[0]);
        assertNull(DesktopPaths.portableRoot(linux)); Files.writeString(home.resolve("portable with spaces/.biosecurity-portable"), "portable");
        assertEquals(home.resolve("portable with spaces"), DesktopPaths.portableRoot(linux));
        Path windows = home.resolve("windows/app/desktopApp.jar"); Files.createDirectories(windows.getParent()); Files.writeString(home.resolve("windows/.biosecurity-portable"), "portable");
        assertEquals(home.resolve("windows"), DesktopPaths.portableRoot(windows));
    }
    @Test public void rendererEscapesMarkupAndKeepsActionTargets() throws Exception {
        Library library = Library.load(); UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        PageRenderer renderer = new PageRenderer(library, user);
        String html = renderer.render("topic:aa-class-1-1", null, false, Collections.singletonList("depot"));
        assertTrue(html.contains("action:bookmark:aa-class-1-1")); assertTrue(html.contains("name='b0'"));
        assertTrue(html.contains("Sources and attribution")); assertTrue(html.contains("background-color:#ffe08a"));
        assertEquals("&lt;script&gt;&amp;&quot;", Html.escape("<script>&\""));
        assertFalse(Html.inline("<img src='https://example.invalid/tracker'>", Collections.emptyList(), false).contains("<img"));
    }
    @Test public void nativePanelRendersAllScreensAndSearchNavigatesToTopic() throws Exception {
        Library library = Library.load(); UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        AtomicReference<GuidePanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> panel.set(new GuidePanel(library, user)));
        try {
            for (String route : Arrays.asList("home", "category:aa-classes", "topic:aa-class-1-1", "glossary", "about", "sources", "bookmarks")) {
                SwingUtilities.invokeAndWait(() -> panel.get().navigate(route));
                capture(panel.get(), route.replace(':', '-'), 1120, 820);
            }
            SwingUtilities.invokeAndWait(() -> panel.get().search.setText("s77g"));
            long deadline = System.nanoTime() + 10_000_000_000L;
            AtomicReference<String> text = new AtomicReference<>("");
            do {
                Thread.sleep(80);
                SwingUtilities.invokeAndWait(() -> text.set(panel.get().reader.getText()));
            } while (!text.get().contains("Results for") && System.nanoTime() < deadline);
            assertTrue(text.get().contains("Results for")); assertTrue(text.get().contains("topic:customs-depot-licence-s77g#b"));
            capture(panel.get(), "search", 1120, 820);
            SwingUtilities.invokeAndWait(() -> {
                panel.get().activate("topic:aa-class-1-1#b2");
                panel.get().activate("action:bookmark:aa-class-1-1");
            });
            assertTrue(new UserStore(temp.getRoot().toPath().resolve("user.json")).isBookmarked("aa-class-1-1"));
            user.setTheme("Dark");
            SwingUtilities.invokeAndWait(() -> { panel.get().close(); panel.set(new GuidePanel(library, user)); panel.get().navigate("topic:aa-class-1-1"); });
            capture(panel.get(), "topic-dark", 1120, 820);
            capture(panel.get(), "topic-compact", 760, 700);
        } finally { SwingUtilities.invokeAndWait(() -> panel.get().close()); }
    }
    private void capture(GuidePanel panel, String name, int width, int height) throws Exception {
        Path directory = Paths.get(System.getProperty("screenshots.dir")); Files.createDirectories(directory);
        SwingUtilities.invokeAndWait(() -> {
            panel.setSize(width, height); layout(panel);
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics(); panel.printAll(graphics); graphics.dispose();
            try { ImageIO.write(image, "png", directory.resolve(name + ".png").toFile()); }
            catch (java.io.IOException e) { throw new RuntimeException(e); }
        });
        assertTrue(Files.size(directory.resolve(name + ".png")) > 10000);
    }
    private static void layout(Container parent) {
        parent.doLayout(); for (Component child : parent.getComponents()) if (child instanceof Container) layout((Container) child);
    }
}
