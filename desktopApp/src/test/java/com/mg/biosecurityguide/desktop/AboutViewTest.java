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

public class AboutViewTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void privacyIsSelectableOfflineAndOnlyTheOnlineActionOpensItsUrl() throws Exception {
        Library library = Library.load();
        UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        String expected = PrivacyPolicy.read();
        for (boolean dark : new boolean[]{false, true}) {
            AtomicReference<String> opened = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> {
                AboutView view = new AboutView(library, user, dark, new LinkedHashSet<>(), opened::set);
                view.setSize(760, 1200); layout(view);
                JTextArea policy = findText(view, expected); assertNotNull(policy);
                assertFalse(policy.getParent().isVisible());
                AbstractButton read = button(view, "Read privacy policy"); assertNotNull(read);
                assertTrue(read.isFocusable()); read.doClick(); layout(view);
                assertTrue(policy.getParent().isVisible()); assertFalse(policy.isEditable());
                policy.selectAll(); assertEquals(expected, policy.getSelectedText());
                assertEquals(Ui.foreground(dark), policy.getForeground());
                assertNull("Offline reading must not open a browser", opened.get());
                assertNotNull(button(view, "MIT License")); assertFalse(view.isExpanded("mit"));
                button(view, "Close privacy policy").doClick(); layout(view);
                assertFalse(policy.getParent().isVisible());
                button(view, "Open privacy policy online").doClick();
                assertEquals(PrivacyPolicy.ONLINE_URL, opened.get());
            });
        }
    }

    @Test public void everyLicenceOpensInPlaceWithItsCompleteSelectableText() throws Exception {
        Library library = Library.load();
        UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        Map<String, String> expected = new LinkedHashMap<>();
        for (LicenceNotices.Notice notice : LicenceNotices.all()) expected.put(notice.id, notice.read());
        SwingUtilities.invokeAndWait(() -> {
            AboutView view = new AboutView(library, user, false, new LinkedHashSet<>(), target -> fail("Reading a licence must not navigate or open a browser"));
            view.setSize(820, 1200); layout(view);
            assertTrue("Collapsed page stays compact", view.getPreferredSize().height < 1600);
            for (LicenceNotices.Notice notice : LicenceNotices.all()) {
                AbstractButton header = button(view, notice.title);
                assertNotNull(header); assertFalse(header.getText().contains(".txt"));
                assertFalse(view.isExpanded(notice.id)); header.doClick(); layout(view);
                assertTrue(view.isExpanded(notice.id)); assertEquals(expected.get(notice.id), view.visibleText(notice.id));
                JTextArea text = findText(view, expected.get(notice.id));
                assertNotNull(text); assertFalse(text.isEditable());
                text.selectAll(); assertEquals(expected.get(notice.id), text.getSelectedText());
                int height = text.getHeight(); view.getPreferredSize();
                assertEquals("Measuring must not change text component bounds", height, text.getHeight());
                header.doClick(); layout(view);
                assertFalse(view.isExpanded(notice.id)); assertEquals("", view.visibleText(notice.id));
            }
            assertTrue("Collapsed page returns to its original size", view.getPreferredSize().height < 1600);
        });
    }

    @Test public void legacyLinkOpensEmbeddedLicenceAndCollapseSurvivesAppearanceAndBack() throws Exception {
        Library library = Library.load(); UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        AtomicReference<GuidePanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            panel.set(new GuidePanel(library, user)); panel.get().navigate("notice:LICENSE.txt");
        });
        try {
            SwingUtilities.invokeAndWait(() -> {
                AboutView view = find(panel.get(), AboutView.class); assertNotNull(view); assertTrue(view.isExpanded("mit"));
                button(view, "MIT License").doClick(); assertFalse(view.isExpanded("mit"));
                button(panel.get(), "Settings").doClick();
                combo(panel.get(), "Theme mode").setSelectedItem("Dark");
                combo(panel.get(), "Text size").setSelectedItem("Larger");
                panel.get().getActionMap().get("back").actionPerformed(null);
                view = find(panel.get(), AboutView.class); assertFalse(view.isExpanded("mit"));
                button(view, "Creative Commons Attribution 4.0").doClick();
                panel.get().navigate("sources"); panel.get().getActionMap().get("back").actionPerformed(null);
                view = find(panel.get(), AboutView.class);
                assertFalse(view.isExpanded("mit")); assertTrue(view.isExpanded("cc-by"));
            });
            for (int width : new int[]{1180,760,1180}) {
                for (int pass=0;pass<3;pass++) SwingUtilities.invokeAndWait(() -> {panel.get().setSize(width,820); layout(panel.get());});
                SwingUtilities.invokeAndWait(() -> {
                    AboutView view=find(panel.get(),AboutView.class);
                    JTextArea legal=findText(view,view.visibleText("cc-by"));assertNotNull(legal);
                    assertTrue(legal.getWidth()>100);assertTrue(legal.getHeight()>1000);
                    assertTrue(legal.getY()+legal.getHeight()<=legal.getParent().getHeight());
                    int height=legal.getHeight();view.getPreferredSize();assertEquals(height,legal.getHeight());
                });
            }
            capture(panel.get(),"about-cc-dark-compact",760,700);
            SwingUtilities.invokeAndWait(() -> {
                button(find(panel.get(),AboutView.class),"Creative Commons Attribution 4.0").doClick();
                button(panel.get(), "Settings").doClick();
                combo(panel.get(), "Theme mode").setSelectedItem("Light");
                combo(panel.get(), "Text size").setSelectedItem("Default");
                panel.get().getActionMap().get("back").actionPerformed(null);
                button(find(panel.get(),AboutView.class),"MIT License").doClick();
            });
            capture(panel.get(),"about-mit-light",1180,820);
        } finally { SwingUtilities.invokeAndWait(()->panel.get().close()); }
    }

    private static AbstractButton button(Container parent, String name) {
        for(Component child:parent.getComponents()) {
            if(child instanceof AbstractButton && name.equals(child.getAccessibleContext().getAccessibleName()))return (AbstractButton)child;
            if(child instanceof Container){AbstractButton value=button((Container)child,name);if(value!=null)return value;}
        }
        return null;
    }
    private static JComboBox<?> combo(Container parent, String name) {
        for(Component child:parent.getComponents()) {
            if(child instanceof JComboBox && name.equals(child.getAccessibleContext().getAccessibleName()))return (JComboBox<?>)child;
            if(child instanceof Container){JComboBox<?> value=combo((Container)child,name);if(value!=null)return value;}
        }
        return null;
    }
    private static JTextArea findText(Container parent, String text) {
        for(Component child:parent.getComponents()) {
            if(child instanceof JTextArea && text.equals(((JTextArea)child).getText()))return (JTextArea)child;
            if(child instanceof Container){JTextArea value=findText((Container)child,text);if(value!=null)return value;}
        }
        return null;
    }
    private static <T> T find(Container parent,Class<T> type) {
        for(Component child:parent.getComponents()) {
            if(type.isInstance(child))return type.cast(child);
            if(child instanceof Container){T value=find((Container)child,type);if(value!=null)return value;}
        }
        return null;
    }
    private static void layout(Container parent) {
        parent.doLayout();for(Component child:parent.getComponents())if(child instanceof Container)layout((Container)child);
    }
    private static void capture(GuidePanel panel,String name,int width,int height)throws Exception {
        Path directory=Paths.get(System.getProperty("screenshots.dir"));Files.createDirectories(directory);
        SwingUtilities.invokeAndWait(()->{
            panel.setSize(width,height);for(int i=0;i<3;i++)layout(panel);
            BufferedImage image=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=image.createGraphics();panel.printAll(g);g.dispose();
            try{ImageIO.write(image,"png",directory.resolve(name+".png").toFile());}catch(java.io.IOException e){throw new RuntimeException(e);}
        });
    }
}
