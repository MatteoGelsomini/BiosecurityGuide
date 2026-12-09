package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.AppPalette;
import com.mg.biosecurityguide.data.Library;
import com.mg.biosecurityguide.data.UserStore;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleSelection;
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

    @Test public void colourSwatchesAreNamedChoicesInTheAccessibilityTree() throws Exception {
        UserStore user = new UserStore(temp.getRoot().toPath().resolve("swatches.json"));
        Library library = Library.load();
        SwingUtilities.invokeAndWait(() -> {
            GuidePanel panel = new GuidePanel(library, user);
            try {
                named(panel, "Settings", AbstractButton.class).doClick();
                select(panel, "Colour palette", "Custom");
                // Reached the way assistive technology reaches it: through accessible children only, from the form.
                AccessibleContext row = accessible(panel.getAccessibleContext(), "Accent colour swatches");
                assertNotNull("The swatch row is missing from the accessibility tree", row);
                assertEquals(AccessibleRole.LIST, row.getAccessibleRole());
                List<String> names = new ArrayList<>();
                for (int i = 0; i < row.getAccessibleChildrenCount(); i++) names.add(row.getAccessibleChild(i).getAccessibleContext().getAccessibleName());
                assertEquals(List.of("Eucalyptus", "Ocean", "Plum", "Ochre", "Teal", "Slate"), names);

                JTextField accent = named(panel, "Accent colour", JTextField.class);
                AccessibleSelection selection = row.getAccessibleSelection();
                assertEquals(AppPalette.DEFAULT_ACCENT, AppPalette.canonicalHex(accent.getText()));
                assertEquals("Eucalyptus", selection.getAccessibleSelection(0).getAccessibleContext().getAccessibleName());

                List<String> events = new ArrayList<>();
                row.addPropertyChangeListener(event -> events.add(event.getPropertyName()));
                JList<?> list = named(panel, "Accent colour swatches", JList.class);
                assertTrue("The row is one stop in the focus order", list.isFocusable());
                list.getActionMap().get("selectNextColumn").actionPerformed(new ActionEvent(list, ActionEvent.ACTION_PERFORMED, "Right"));
                assertEquals("#175B82", accent.getText());
                assertEquals(1, selection.getAccessibleSelectionCount());
                assertEquals("Ocean", selection.getAccessibleSelection(0).getAccessibleContext().getAccessibleName());
                assertTrue("Assistive technology is told the selection moved: " + events, events.contains(AccessibleContext.ACCESSIBLE_SELECTION_PROPERTY));
                assertTrue(events.contains(AccessibleContext.ACCESSIBLE_ACTIVE_DESCENDANT_PROPERTY));

                // A colour that is not a swatch leaves none selected; typing a swatch's value selects it.
                accent.setText("#123456");
                assertEquals(0, selection.getAccessibleSelectionCount());
                accent.setText("743d71");
                assertEquals("Plum", selection.getAccessibleSelection(0).getAccessibleContext().getAccessibleName());
                assertEquals("743d71", accent.getText());

                assertNotNull(accessible(panel.getAccessibleContext(), "Background colour swatches"));
                assertNotNull(accessible(panel.getAccessibleContext(), "Preview of the custom colours"));
            } finally { panel.close(); }
        });
    }

    /** Depth-first search of the accessibility tree, the only view of the interface a screen reader has. */
    static AccessibleContext accessible(AccessibleContext from, String name) {
        if (name.equals(from.getAccessibleName())) return from;
        for (int i = 0; i < from.getAccessibleChildrenCount(); i++) {
            Accessible child = from.getAccessibleChild(i);
            AccessibleContext found = child == null ? null : accessible(child.getAccessibleContext(), name);
            if (found != null) return found;
        }
        return null;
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
