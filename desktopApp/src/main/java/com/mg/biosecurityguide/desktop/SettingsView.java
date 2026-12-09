package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.AppPalette;
import com.mg.biosecurityguide.data.UserStore;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Native preferences page. A custom colour draft belongs to this page until the user applies it. */
final class SettingsView extends Ui.Page {
    static final String THEME_MODE = "Theme mode", PALETTE = "Colour palette", TEXT_SIZE = "Text size";
    private final JComboBox<String> mode, palette, size;
    private final UserStore user;
    private final boolean dark;
    private final Consumer<String> changed;
    private final FlowColumn editor = new FlowColumn(12);
    private final JTextField accent = new JTextField(), background = new JTextField();
    private final JPanel preview = new JPanel(new BorderLayout(12, 0));
    private final JLabel sampleText = new JLabel("Guide text"), sampleLink = new JLabel("Guide link");
    private final JButton edit, apply;
    private final JLabel error;
    private boolean resettingPalette;

    SettingsView(UserStore user, boolean dark, Consumer<String> changed) {
        super(dark);
        this.user = user;
        this.dark = dark;
        this.changed = changed;
        getAccessibleContext().setAccessibleName("Settings");
        add(Ui.label("Settings", 30, true, Ui.foreground(dark)));
        add(Box.createVerticalStrut(22));

        Ui.Surface appearance = section("Appearance");
        mode = choice(appearance, THEME_MODE, List.of("System", "Light", "Dark"), user.theme);
        List<String> palettes = new ArrayList<>(AppPalette.PRESETS);
        palettes.add(AppPalette.CUSTOM);
        palette = choice(appearance, PALETTE, palettes, user.palette);
        edit = Ui.link("Edit custom colours", "settings", dark, this::openEditor);
        edit.setVisible(AppPalette.CUSTOM.equals(user.palette));
        appearance.add(edit);

        editor.add(colourField("Accent colour", accent, user.customAccent));
        editor.add(colourField("Background colour", background, user.customBackground));
        editor.add(Ui.label("Preview", 13, true, Ui.foreground(dark)));
        sampleText.setFont(Ui.font(Font.BOLD, 16));
        sampleLink.setFont(Ui.font(Font.BOLD, 14));
        preview.add(sampleText, BorderLayout.CENTER);
        preview.add(sampleLink, BorderLayout.LINE_END);
        editor.add(preview);

        error = Ui.label("Enter a six-digit hex colour, for example #175B82.", 13, false, Ui.amber(dark));
        editor.add(error);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        actions.setOpaque(false);
        apply = new Ui.Pill("Apply colours", null, Ui.Pill.Kind.PRIMARY, dark, this::applyCustom);
        actions.add(apply);
        actions.add(new Ui.Pill("Cancel", null, Ui.Pill.Kind.TONAL, dark, this::cancelCustom));
        editor.add(actions);
        editor.setVisible(false);
        appearance.add(editor);
        add(appearance);
        add(Box.createVerticalStrut(16));
        Ui.Surface reading = section("Reading");
        size = choice(reading, TEXT_SIZE, List.of("Default", "Large", "Larger"), user.textSize);
        add(reading);

        mode.addActionListener(e -> {
            String next = (String) mode.getSelectedItem();
            if (!user.theme.equals(next)) { user.setTheme(next); changed.accept(THEME_MODE); }
        });
        size.addActionListener(e -> {
            String next = (String) size.getSelectedItem();
            if (!user.textSize.equals(next)) { user.setTextSize(next); changed.accept(TEXT_SIZE); }
        });
        palette.addActionListener(e -> {
            if (resettingPalette) return;
            String next = (String) palette.getSelectedItem();
            if (AppPalette.CUSTOM.equals(next)) openEditor();
            else if (!user.palette.equals(next)) { user.setPalette(next); changed.accept(PALETTE); }
            else cancelCustom();
        });
        DocumentListener listener = new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { updatePreview(); }
            public void removeUpdate(DocumentEvent event) { updatePreview(); }
            public void changedUpdate(DocumentEvent event) { updatePreview(); }
        };
        accent.getDocument().addDocumentListener(listener);
        background.getDocument().addDocumentListener(listener);
        revealFocusedControls(this);
        updatePreview();
    }

    private static void revealFocusedControls(Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof JButton || child instanceof JTextField || child instanceof JComboBox<?>) {
                JComponent control = (JComponent) child;
                control.addFocusListener(new FocusAdapter() {
                    @Override public void focusGained(FocusEvent event) {
                        control.scrollRectToVisible(new Rectangle(0, -5, control.getWidth(), control.getHeight() + 10));
                    }
                });
            } else if (child instanceof Container) revealFocusedControls((Container) child);
        }
    }

    void restoreEditor(SettingsView before) {
        if (!before.editor.isVisible()) return;
        resettingPalette = true;
        try { palette.setSelectedItem(AppPalette.CUSTOM); }
        finally { resettingPalette = false; }
        editor.setVisible(true);
        edit.setVisible(false);
        accent.setText(before.accent.getText());
        background.setText(before.background.getText());
        updatePreview();
    }

    private Ui.Surface section(String title) {
        Ui.Surface card = new Ui.Surface(14, Ui.surface(dark), Ui.line(dark));
        card.add(Ui.label(title, 20, true, Ui.foreground(dark)));
        return card;
    }

    private JComboBox<String> choice(FlowColumn parent, String name, List<String> choices, String current) {
        JComboBox<String> combo = new JComboBox<>(choices.toArray(new String[0]));
        combo.setSelectedItem(current);
        combo.setFont(Ui.font(Font.PLAIN, 15));
        combo.getAccessibleContext().setAccessibleName(name);
        combo.setPreferredSize(new Dimension(196, 38));
        JPanel field = new JPanel(new BorderLayout(12, 0));
        field.setOpaque(false);
        JLabel label = Ui.label(name, 14, true, Ui.foreground(dark));
        label.setLabelFor(combo);
        field.add(label, BorderLayout.CENTER);
        field.add(combo, BorderLayout.LINE_END);
        parent.add(field);
        return combo;
    }

    private FlowColumn colourField(String name, JTextField input, String value) {
        FlowColumn field = new FlowColumn(5);
        JLabel label = Ui.label(name, 14, true, Ui.foreground(dark));
        label.setLabelFor(input);
        field.add(label);
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        input.setText(value);
        input.setColumns(9);
        input.getAccessibleContext().setAccessibleName(name);
        JButton choose = new JButton("Choose…");
        choose.getAccessibleContext().setAccessibleName("Choose " + name.toLowerCase(java.util.Locale.ROOT));
        choose.addActionListener(e -> {
            Color start = AppPalette.isHexColour(input.getText())
                    ? Color.decode(AppPalette.canonicalHex(input.getText())) : Ui.accent(dark);
            Color picked = JColorChooser.showDialog(this, name, start);
            if (picked != null) input.setText(Ui.hex(picked).toUpperCase(java.util.Locale.ROOT));
        });
        input.setPreferredSize(new Dimension(125, 36));
        row.add(input, BorderLayout.CENTER);
        row.add(choose, BorderLayout.LINE_END);
        field.add(row);
        return field;
    }

    private void openEditor() {
        editor.setVisible(true);
        edit.setVisible(false);
        updatePreview();
        revalidate();
        SwingUtilities.invokeLater(() -> {
            if (accent.isShowing()) {
                accent.scrollRectToVisible(new Rectangle(0, 0, accent.getWidth(), accent.getHeight()));
                accent.requestFocusInWindow();
            }
        });
    }

    private void cancelCustom() {
        resettingPalette = true;
        try { palette.setSelectedItem(user.palette); }
        finally { resettingPalette = false; }
        accent.setText(user.customAccent);
        background.setText(user.customBackground);
        editor.setVisible(false);
        edit.setVisible(AppPalette.CUSTOM.equals(user.palette));
        revalidate();
        repaint();
        palette.requestFocusInWindow();
    }

    private void updatePreview() {
        boolean valid = AppPalette.isHexColour(accent.getText()) && AppPalette.isHexColour(background.getText());
        error.setVisible(!valid);
        apply.setEnabled(valid);
        if (valid) {
            AppPalette draft = AppPalette.resolve(AppPalette.CUSTOM, accent.getText(), background.getText(), dark);
            preview.setBackground(new Color(draft.background));
            sampleText.setForeground(new Color(draft.foreground));
            sampleLink.setForeground(new Color(draft.accent));
            preview.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(draft.control)),
                    BorderFactory.createEmptyBorder(13, 15, 13, 15)));
        }
        editor.revalidate();
        editor.repaint();
    }

    private void applyCustom() {
        if (!apply.isEnabled()) return;
        user.setCustomColours(accent.getText(), background.getText());
        changed.accept(PALETTE);
    }

    void focusControl(String name) {
        JComboBox<String> target = THEME_MODE.equals(name) ? mode : TEXT_SIZE.equals(name) ? size : palette;
        target.requestFocusInWindow();
    }
}
