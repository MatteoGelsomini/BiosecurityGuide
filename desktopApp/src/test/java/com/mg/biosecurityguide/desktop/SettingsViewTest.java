package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.AppPalette;
import com.mg.biosecurityguide.data.Library;
import com.mg.biosecurityguide.data.UserStore;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import javax.swing.*;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class SettingsViewTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void customDraftCanBeCancelledOrAppliedAndSurvivesModeChanges() throws Exception {
        Path profile = temp.getRoot().toPath().resolve("prefs.json");
        UserStore user = new UserStore(profile);
        Library library = Library.load();
        SwingUtilities.invokeAndWait(() -> {
            GuidePanel panel = new GuidePanel(library, user);
            try {
                assertNull(named(panel, "Theme mode", JComboBox.class));
                named(panel, "Settings", AbstractButton.class).doClick();
                select(panel, "Colour palette", "Ocean");
                assertEquals("Ocean", user.palette);
                select(panel, "Colour palette", "Custom");
                named(panel, "Accent colour", JTextField.class).setText("broken");
                assertFalse(named(panel, "Apply colours", AbstractButton.class).isEnabled());
                assertEquals("Ocean", new UserStore(profile).palette);
                named(panel, "Cancel", AbstractButton.class).doClick();
                assertEquals("Ocean", named(panel, "Colour palette", JComboBox.class).getSelectedItem());

                select(panel, "Colour palette", "Custom");
                named(panel, "Accent colour", JTextField.class).setText("7d2264");
                named(panel, "Background colour", JTextField.class).setText("#eee1ff");
                select(panel, "Theme mode", "Dark");
                select(panel, "Text size", "Larger");
                assertEquals("7d2264", named(panel, "Accent colour", JTextField.class).getText());
                assertEquals("Ocean", new UserStore(profile).palette);
                named(panel, "Apply colours", AbstractButton.class).doClick();
                UserStore saved = new UserStore(profile);
                assertEquals(AppPalette.CUSTOM, saved.palette);
                assertEquals("#7D2264", saved.customAccent);
                assertEquals("#EEE1FF", saved.customBackground);
                assertEquals(new Color(saved.colours(true).accent), Ui.accent(true));
                assertEquals(new Color(saved.colours(true).background), panel.getBackground());

                named(panel, "Edit custom colours", AbstractButton.class).doClick();
                named(panel, "Background colour", JTextField.class).setText("#ffffff");
                named(panel, "Cancel", AbstractButton.class).doClick();
                assertEquals("#EEE1FF", new UserStore(profile).customBackground);
                select(panel, "Colour palette", "Plum");
                select(panel, "Theme mode", "System");
                assertEquals("Plum", new UserStore(profile).palette);
                panel.getActionMap().get("back").actionPerformed(null);
                assertNull(named(panel, "Text size", JComboBox.class));
            } finally { panel.close(); }
        });
    }

    static void select(Container root, String name, String value) {
        named(root, name, JComboBox.class).setSelectedItem(value);
    }

    static <T extends JComponent> T named(Container root, String name, Class<T> type) {
        for (Component child : root.getComponents()) {
            if (!child.isVisible()) continue;
            if (type.isInstance(child) && name.equals(child.getAccessibleContext().getAccessibleName())) return type.cast(child);
            if (child instanceof Container) {
                T result = named((Container) child, name, type);
                if (result != null) return result;
            }
        }
        return null;
    }
}
