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
        Source source = library.topic("aa-class-1-1").sources.get(0);
        assertFalse(source.currentUrl.isEmpty());
        assertNotEquals(source.url, source.currentUrl);
        for (String route : Arrays.asList("topic:aa-class-1-1", "sources")) {
            String page = renderer.render(route, null, false, Collections.emptyList());
            assertTrue(page.contains(Html.action(source.url, "Open cited edition")));
            assertTrue(page.contains(Html.action(source.currentUrl, "Check current official information")));
        }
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
    @Test public void glossaryFiltersCombineAndSurviveGuideNavigation() throws Exception {
        Library library = Library.load(); UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        AtomicReference<GuidePanel> panel = new AtomicReference<>();
        AtomicReference<GlossaryView> glossary = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            panel.set(new GuidePanel(library, user)); panel.get().navigate("glossary");
            glossary.set(find(panel.get(), GlossaryView.class));
            assertEquals(new GlossaryIndex(library).groups("").size()+1, glossary.get().groups.getItemCount());
            glossary.get().select("aa-program"); assertEquals("59 terms · A–Z", glossary.get().count.getText());
            glossary.get().groups.setSelectedItem("Audits and compliance");
            assertEquals("16 terms · A–Z", glossary.get().count.getText());
            glossary.get().query.setText("audit");
        });
        try {
            awaitCount(glossary.get(), "8 terms · A–Z");
            capture(panel.get(), "glossary-filtered", 1120, 820);
            SwingUtilities.invokeAndWait(() -> {
                panel.get().activate("topic:aa-class-1-1");
                panel.get().getActionMap().get("back").actionPerformed(null);
                assertSame(glossary.get(), find(panel.get(), GlossaryView.class));
                assertEquals("audit", glossary.get().query.getText());
                assertEquals("Audits and compliance", glossary.get().groups.getSelectedItem());
                assertEquals("8 terms · A–Z", glossary.get().count.getText());
                glossary.get().query.setText("no-such-term-xyz");
            });
            awaitCount(glossary.get(), "0 terms · A–Z");
            SwingUtilities.invokeAndWait(() -> {
                assertTrue(glossary.get().definitions.getText().contains("No matching terms"));
                glossary.get().query.setText(""); glossary.get().select("");
                assertEquals("194 terms · A–Z", glossary.get().count.getText());
                user.setTextSize("Larger"); panel.get().navigate("home");
            });
            capture(panel.get(), "home-compact-large", 760, 700);
        } finally { SwingUtilities.invokeAndWait(() -> panel.get().close()); }
    }
    private static void awaitCount(GlossaryView glossary, String expected) throws Exception {
        AtomicReference<String> actual = new AtomicReference<>(); long deadline = System.nanoTime() + 10_000_000_000L;
        do {
            Thread.sleep(80); SwingUtilities.invokeAndWait(() -> actual.set(glossary.count.getText()));
        } while (!expected.equals(actual.get()) && System.nanoTime() < deadline);
        assertEquals(expected, actual.get());
    }
    @Test public void resizingKeepsEveryCardReachableAndHiddenGlossaryFollowsTheme() throws Exception {
        Library library=Library.load();UserStore user=new UserStore(temp.getRoot().toPath().resolve("user.json"));
        AtomicReference<GuidePanel> panel=new AtomicReference<>();
        SwingUtilities.invokeAndWait(()->panel.set(new GuidePanel(library,user)));
        try {
            for(int width:new int[]{1180,760,1180}){
                for(int pass=0;pass<3;pass++)SwingUtilities.invokeAndWait(()->{panel.get().setSize(width,820);layout(panel.get());});
                SwingUtilities.invokeAndWait(()->{
                    BrowseCard.Grid grid=find(panel.get(),BrowseCard.Grid.class);assertNotNull(grid);
                    assertEquals(7,grid.getComponentCount());
                    for(Component card:grid.getComponents())assertTrue("Card must be reachable after resize",card.getY()+card.getHeight()<=grid.getHeight());
                });
            }
            SwingUtilities.invokeAndWait(()->{
                panel.get().navigate("settings");
                JComboBox<?> appearance=findNamedCombo(panel.get(),"Theme mode");assertNotNull(appearance);appearance.setSelectedItem("Dark");
                panel.get().navigate("glossary");GlossaryView glossary=find(panel.get(),GlossaryView.class);
                assertEquals(UIManager.getColor("TextField.background"),glossary.query.getBackground());
                assertEquals(UIManager.getColor("ComboBox.background"),glossary.groups.getBackground());
                glossary.select("customs");assertEquals("58 terms · A–Z",glossary.count.getText());
            });
            capture(panel.get(),"glossary-dark",1120,820);
        } finally { SwingUtilities.invokeAndWait(()->panel.get().close()); }
    }
    private static JComboBox<?> findNamedCombo(Container parent,String name){
        for(Component child:parent.getComponents()){
            if(child instanceof JComboBox<?> && name.equals(child.getAccessibleContext().getAccessibleName()))return (JComboBox<?>)child;
            if(child instanceof Container){JComboBox<?> result=findNamedCombo((Container)child,name);if(result!=null)return result;}
        }
        return null;
    }
    private static <T> T find(Container parent, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container) { T result = find((Container) child, type); if (result != null) return result; }
        }
        return null;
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
