package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.AppPalette;
import com.mg.biosecurityguide.data.UserStore;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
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
    private final Preview preview = new Preview();
    private final JButton edit, apply;
    private final JLabel error;
    private boolean resettingPalette;

    SettingsView(UserStore user, boolean dark, Consumer<String> changed) {
        super(dark);
        this.user = user;
        this.dark = dark;
        this.changed = changed;
        getAccessibleContext().setAccessibleName("Settings");
        add(Ui.overline("APPEARANCE & READING", Ui.accent(dark)));
        add(Box.createVerticalStrut(8));
        add(Ui.label("Settings", 30, true, Ui.foreground(dark)));
        add(Box.createVerticalStrut(6));
        add(Ui.text("Preferences are saved on this device.", 15, false, Ui.muted(dark)));
        add(Box.createVerticalStrut(20));

        Ui.Surface appearance = section("Appearance");
        mode = choice(appearance, THEME_MODE, List.of("System", "Light", "Dark"), user.theme);
        List<String> palettes = new ArrayList<>(AppPalette.PRESETS);
        palettes.add(AppPalette.CUSTOM);
        palette = choice(appearance, PALETTE, palettes, user.palette);
        // Each palette is listed with the colour that stands for it.
        ListCellRenderer<? super String> plain = palette.getRenderer();
        palette.setRenderer((list, value, index, selected, focused) -> {
            Component cell = plain.getListCellRendererComponent(list, value, index, selected, focused);
            if (cell instanceof JLabel && value != null) {
                ((JLabel) cell).setIcon(new Dot(14, () -> Color.decode(AppPalette.emblem(value, user.customAccent))));
                ((JLabel) cell).setIconTextGap(9);
            }
            return cell;
        });
        edit = Ui.link("Edit custom colours", "settings", dark, this::openEditor);
        edit.setVisible(AppPalette.CUSTOM.equals(user.palette));
        appearance.add(edit);

        editor.add(colourField("Accent colour", accent, user.customAccent, AppPalette.ACCENT_SWATCHES));
        editor.add(colourField("Background colour", background, user.customBackground, AppPalette.BACKGROUND_SWATCHES));
        editor.add(Ui.label("Preview", 14, true, Ui.foreground(dark)));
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
            if (child instanceof JButton || child instanceof JTextField || child instanceof JComboBox<?> || child instanceof Swatches) {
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

    private FlowColumn colourField(String name, JTextField input, String value, List<String[]> swatches) {
        FlowColumn field = new FlowColumn(6);
        JLabel label = Ui.label(name, 14, true, Ui.foreground(dark));
        label.setLabelFor(input);
        field.add(label);
        input.setText(value);
        input.setColumns(9);
        input.setFont(Ui.font(Font.PLAIN, 15));
        input.getAccessibleContext().setAccessibleName(name);
        input.setPreferredSize(new Dimension(150, 38));
        // The field shows the colour it holds, or an empty ring while the value is not a colour.
        input.putClientProperty("JTextField.leadingIcon", Ui.inset(new Dot(18, () -> colour(input)), 9));
        JButton choose = new JButton("More colours\u2026");
        choose.putClientProperty("JButton.buttonType", "borderless");
        choose.setForeground(Ui.accent(dark));
        choose.setFont(Ui.font(Font.BOLD, 13));
        choose.setMargin(new Insets(8, 10, 8, 10));
        choose.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        choose.getAccessibleContext().setAccessibleName("Choose " + name.toLowerCase(java.util.Locale.ROOT));
        choose.addActionListener(e -> {
            Color start = colour(input) != null ? colour(input) : Ui.accent(dark);
            Color picked = JColorChooser.showDialog(this, name, start);
            if (picked != null) input.setText(Ui.hex(picked).toUpperCase(java.util.Locale.ROOT));
        });
        Wrap row = new Wrap(14, 8);
        row.add(input);
        row.add(new Swatches(name, swatches, input));
        row.add(choose);
        field.add(row);
        return field;
    }

    private static Color colour(JTextField input) {
        return AppPalette.isHexColour(input.getText()) ? Color.decode(AppPalette.canonicalHex(input.getText())) : null;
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
        if (valid) preview.draft = AppPalette.resolve(AppPalette.CUSTOM, accent.getText(), background.getText(), dark);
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

    /** A filled circle of a colour that may change, or an empty ring when there is none. */
    private final class Dot implements Icon {
        private final int size;
        private final java.util.function.Supplier<Color> colour;
        Dot(int size, java.util.function.Supplier<Color> colour) { this.size = size; this.colour = colour; }
        public int getIconWidth() { return size; }
        public int getIconHeight() { return size; }
        public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = Ui.smooth(graphics); Color fill = colour.get();
            Ellipse2D shape = new Ellipse2D.Float(x + .5f, y + .5f, size - 1, size - 1);
            if (fill != null) { g.setColor(fill); g.fill(shape); }
            g.setColor(Ui.control(dark)); g.draw(shape); g.dispose();
        }
    }

    /** Lays children out left to right and continues on a new line when the width runs out. */
    private static final class Wrap extends JPanel implements FlowColumn.WidthAware {
        private final int across, down;
        Wrap(int across, int down) { super(null); this.across = across; this.down = down; setOpaque(false); }
        public int heightForWidth(int width) { return arrange(width, false); }
        @Override public Dimension getPreferredSize() { return new Dimension(400, arrange(getWidth() > 0 ? getWidth() : 400, false)); }
        @Override public void doLayout() { arrange(getWidth(), true); }
        private int arrange(int width, boolean apply) {
            int x = 0, y = 0, line = 0, first = 0; Component[] children = getComponents();
            for (int i = 0; i <= children.length; i++) {
                Dimension size = i < children.length ? children[i].getPreferredSize() : null;
                boolean breaks = size == null || x > 0 && x + size.width > width;
                if (breaks) {
                    // Centre the finished line's children on its tallest one.
                    if (apply) for (int k = first, at = 0; k < i; k++) {
                        Dimension d = children[k].getPreferredSize();
                        children[k].setBounds(at, y + (line - d.height) / 2, Math.min(d.width, width), d.height); at += d.width + across;
                    }
                    if (size == null) return y + line;
                    y += line + down; x = 0; line = 0; first = i;
                }
                x += size.width + across; line = Math.max(line, size.height);
            }
            return y + line;
        }
    }

    /** A row of ready-made colours that is one stop in the focus order: arrow keys move, Space or Enter chooses. */
    private final class Swatches extends JComponent {
        private static final int DOT = 24, STEP = 36, EDGE = 6;
        private final List<String[]> options;
        private final JTextField target;
        private final String name;
        private int cursor;
        Swatches(String name, List<String[]> options, JTextField target) {
            this.name = name; this.options = options; this.target = target;
            setFocusable(true); setOpaque(false); setToolTipText(name);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            cursor = Math.max(0, chosen());
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent event) {
                    int index = at(event.getX()); requestFocusInWindow();
                    if (index >= 0) { cursor = index; choose(); }
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent event) { if (chosen() >= 0) cursor = chosen(); repaint(); }
                @Override public void focusLost(FocusEvent event) { repaint(); }
            });
            bind("LEFT", -1); bind("RIGHT", 1); bind("UP", -1); bind("DOWN", 1);
            for (String key : new String[]{"SPACE", "ENTER"}) {
                getInputMap().put(KeyStroke.getKeyStroke(key), "choose");
            }
            getActionMap().put("choose", new AbstractAction() { public void actionPerformed(ActionEvent event) { choose(); } });
            target.getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent event) { repaint(); }
                public void removeUpdate(DocumentEvent event) { repaint(); }
                public void changedUpdate(DocumentEvent event) { repaint(); }
            });
        }
        private void bind(String key, int step) {
            getInputMap().put(KeyStroke.getKeyStroke(key), key);
            getActionMap().put(key, new AbstractAction() {
                public void actionPerformed(ActionEvent event) { cursor = Math.floorMod(cursor + step, options.size()); repaint(); }
            });
        }
        private int at(int x) {
            int index = (x - EDGE + (STEP - DOT) / 2) / STEP;
            return x >= 0 && index >= 0 && index < options.size() ? index : -1;
        }
        /** Index of the swatch the field currently holds, or -1 for any other colour. */
        private int chosen() {
            if (!AppPalette.isHexColour(target.getText())) return -1;
            String current = AppPalette.canonicalHex(target.getText());
            for (int i = 0; i < options.size(); i++) if (options.get(i)[1].equals(current)) return i;
            return -1;
        }
        private void choose() { target.setText(options.get(cursor)[1]); repaint(); }
        @Override public Dimension getPreferredSize() { return new Dimension(2 * EDGE + STEP * (options.size() - 1) + DOT, DOT + 2 * EDGE); }
        @Override public String getToolTipText(MouseEvent event) { int index = at(event.getX()); return index < 0 ? null : options.get(index)[0]; }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = Ui.smooth(graphics); int chosen = chosen();
            for (int i = 0; i < options.size(); i++) {
                int x = EDGE + i * STEP, y = EDGE;
                g.setColor(Color.decode(options.get(i)[1])); g.fill(new Ellipse2D.Float(x, y, DOT, DOT));
                g.setColor(Ui.control(dark)); g.setStroke(new BasicStroke(1f)); g.draw(new Ellipse2D.Float(x + .5f, y + .5f, DOT - 1, DOT - 1));
                boolean focused = isFocusOwner() && i == cursor;
                if (i == chosen || focused) {
                    // The chosen colour wears the accent ring; the keyboard position wears the text colour.
                    g.setColor(focused ? Ui.foreground(dark) : Ui.accent(dark)); g.setStroke(new BasicStroke(2f));
                    g.draw(new Ellipse2D.Float(x - 4, y - 4, DOT + 8, DOT + 8));
                }
            }
            g.dispose();
        }
        @Override public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() {
                    @Override public AccessibleRole getAccessibleRole() { return AccessibleRole.LIST; }
                    @Override public String getAccessibleDescription() {
                        return options.get(cursor)[0] + (chosen() == cursor ? ", selected" : "") + ". Arrow keys move, Space chooses.";
                    }
                };
                accessibleContext.setAccessibleName(name + " swatches");
            }
            return accessibleContext;
        }
    }

    /** Shows guide text, a link and both kinds of action in the colours being edited. */
    private final class Preview extends JComponent implements FlowColumn.WidthAware {
        private AppPalette draft;
        Preview() { setOpaque(false); getAccessibleContext(); }
        public int heightForWidth(int width) { return 126; }
        @Override public Dimension getPreferredSize() { return new Dimension(400, 126); }
        @Override protected void paintComponent(Graphics graphics) {
            if (draft == null) return;
            Graphics2D g = Ui.smooth(graphics); int w = getWidth(), h = getHeight(), x = 18;
            g.setColor(new Color(draft.background)); g.fill(new RoundRectangle2D.Float(0, 0, w, h, 28, 28));
            g.setColor(new Color(draft.control)); g.draw(new RoundRectangle2D.Float(.5f, .5f, w - 1, h - 1, 28, 28));
            g.setFont(Ui.font(Font.BOLD, 16)); g.setColor(new Color(draft.foreground)); g.drawString("Guide text", x, 30);
            g.setFont(Ui.font(Font.PLAIN, 13)); g.setColor(new Color(draft.muted)); String note = "Supporting text  \u00b7  ";
            g.drawString(note, x, 52); int after = x + g.getFontMetrics().stringWidth(note);
            g.setFont(Ui.font(Font.BOLD, 13)); g.setColor(new Color(draft.accent)); g.drawString("Guide link", after, 52);
            int across = sample(g, "Main action", x, 72, draft.accent, draft.onAccent);
            sample(g, "Other action", across + 10, 72, draft.tint, draft.accent);
            g.dispose();
        }
        private int sample(Graphics2D g, String label, int x, int y, int fill, int ink) {
            g.setFont(Ui.font(Font.BOLD, 13)); int width = g.getFontMetrics().stringWidth(label) + 36;
            g.setColor(new Color(fill)); g.fill(new RoundRectangle2D.Float(x, y, width, 36, 36, 36));
            g.setColor(new Color(ink)); g.drawString(label, x + 18, y + 23); return x + width;
        }
        @Override public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() { };
                accessibleContext.setAccessibleName("Preview of the custom colours");
            }
            return accessibleContext;
        }
    }
}
