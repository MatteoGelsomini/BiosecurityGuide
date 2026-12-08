package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.text.html.*;
import java.awt.*;
import java.awt.event.*;
import java.net.URI;
import java.util.*;
import java.util.List;
import java.util.concurrent.CancellationException;

/** Desktop navigation and asynchronous search; all Swing mutations stay on the EDT. */
public final class GuidePanel extends JPanel {
    private final Library library;
    private final UserStore user;
    private final SearchIndex index;
    private final PageRenderer renderer;
    final JTextField search = new JTextField();
    final JEditorPane reader = new JEditorPane();
    private final JScrollPane scroll = new JScrollPane(reader);
    private final JPanel sidebar = new JPanel();
    private final Deque<String> history = new ArrayDeque<>();
    private final javax.swing.Timer debounce;
    private SwingWorker<SearchIndex.Results, Void> worker;
    private long searchGeneration;
    private String route = "home";
    private SearchIndex.Results results;
    private List<String> highlights = Collections.emptyList();
    private final JComboBox<String> theme, textSize;
    private boolean editingSearch;
    private boolean dark;

    public GuidePanel(Library library, UserStore user) {
        super(new BorderLayout()); this.library = library; this.user = user;
        index = new SearchIndex(library); renderer = new PageRenderer(library, user);
        setPreferredSize(new Dimension(1120, 800));
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(BorderFactory.createEmptyBorder(24, 18, 24, 18)); sidebar.setPreferredSize(new Dimension(210, 600));
        JLabel brand = new JLabel("BIOSECURITY"); brand.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18)); sidebar.add(brand);
        sidebar.add(new JLabel("GUIDE  /  AUSTRALIA")); sidebar.add(Box.createVerticalStrut(30));
        navButton("Home", "home"); navButton("Bookmarks", "bookmarks"); navButton("Glossary", "glossary"); navButton("About & sources", "about");
        sidebar.add(Box.createVerticalGlue());
        sidebar.add(new JLabel("Appearance")); theme = new JComboBox<>(new String[]{"System", "Light", "Dark"});
        theme.setSelectedItem(user.theme); theme.setMaximumSize(new Dimension(174, 36)); theme.setAlignmentX(LEFT_ALIGNMENT); sidebar.add(theme);
        sidebar.add(Box.createVerticalStrut(16)); sidebar.add(new JLabel("Reading size"));
        textSize = new JComboBox<>(new String[]{"Default", "Large", "Larger"}); textSize.setSelectedItem(user.textSize);
        textSize.setMaximumSize(new Dimension(174, 36)); textSize.setAlignmentX(LEFT_ALIGNMENT); sidebar.add(textSize);
        sidebar.add(Box.createVerticalStrut(24)); JLabel offline = new JLabel("● Available offline"); offline.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); sidebar.add(offline);
        add(sidebar, BorderLayout.WEST);
        JPanel main = new JPanel(new BorderLayout()); JPanel toolbar = new JPanel(new BorderLayout(12, 0)); toolbar.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        JButton back = new JButton("← Back"); back.addActionListener(e -> back()); toolbar.add(back, BorderLayout.WEST);
        search.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        search.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0x8a908c)), BorderFactory.createEmptyBorder(9, 12, 9, 12))); search.setToolTipText("Search topics, AA classes and terms (Ctrl+F)");
        search.getAccessibleContext().setAccessibleName("Search the offline guide"); toolbar.add(search, BorderLayout.CENTER);
        JButton clear = new JButton("Clear"); clear.addActionListener(e -> search.setText("")); toolbar.add(clear, BorderLayout.EAST);
        main.add(toolbar, BorderLayout.NORTH); main.add(scroll, BorderLayout.CENTER); add(main, BorderLayout.CENTER);
        reader.setEditable(false); reader.setContentType("text/html"); reader.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        reader.getAccessibleContext().setAccessibleName("Guide content");
        reader.addHyperlinkListener(e -> { if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) activate(e.getDescription()); });
        scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.getVerticalScrollBar().setUnitIncrement(22);
        debounce = new javax.swing.Timer(100, e -> startSearch()); debounce.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { changed(); }
            private void changed() { if (!editingSearch) debounce.restart(); }
        });
        theme.addActionListener(e -> { user.setTheme((String) theme.getSelectedItem()); applyTheme(); refresh(true); });
        textSize.addActionListener(e -> { user.setTextSize((String) textSize.getSelectedItem()); refresh(true); });
        InputMap keys = getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT); ActionMap actions = getActionMap();
        keys.put(KeyStroke.getKeyStroke("control F"), "search"); keys.put(KeyStroke.getKeyStroke("control K"), "search");
        keys.put(KeyStroke.getKeyStroke("ESCAPE"), "back"); keys.put(KeyStroke.getKeyStroke("alt LEFT"), "back");
        actions.put("search", new AbstractAction() { public void actionPerformed(ActionEvent e) { search.requestFocusInWindow(); search.selectAll(); } });
        actions.put("back", new AbstractAction() { public void actionPerformed(ActionEvent e) { back(); } });
        applyTheme(); refresh(false);
    }
    private void navButton(String label, String destination) {
        JButton button = new JButton(label); button.setAlignmentX(LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(174, 42)); button.setHorizontalAlignment(SwingConstants.LEFT);
        button.addActionListener(e -> navigate(destination)); sidebar.add(button); sidebar.add(Box.createVerticalStrut(8));
    }
    private void applyTheme() {
        Object system = Toolkit.getDefaultToolkit().getDesktopProperty("win.lightTheme.on");
        boolean systemDark = Boolean.FALSE.equals(system);
        Color base = UIManager.getColor("Panel.background");
        if (system == null && base != null) systemDark = base.getRed() + base.getGreen() + base.getBlue() < 384;
        dark = user.theme.equals("Dark") || user.theme.equals("System") && systemDark;
        Color bg = Color.decode(dark ? "#0f1412" : "#f6f4ee"), fg = Color.decode(dark ? "#e4e9e6" : "#1a1e1c");
        style(this, bg, fg);
        sidebar.setBackground(Color.decode(dark ? "#1b211f" : "#e6eee8"));
        for (Component child : sidebar.getComponents()) if (child instanceof JLabel) child.setForeground(fg);
        reader.setBackground(bg); reader.setForeground(fg); reader.setCaretColor(fg); search.setCaretColor(fg);
        search.setSelectionColor(Color.decode(dark ? "#1b4a40" : "#d3ebe2"));
    }
    private static void style(Component component, Color bg, Color fg) {
        component.setBackground(bg); component.setForeground(fg);
        if (component instanceof Container) for (Component child : ((Container) component).getComponents()) style(child, bg, fg);
    }
    private void cancelSearch() { debounce.stop(); searchGeneration++; if (worker != null) worker.cancel(true); }
    private void startSearch() {
        cancelSearch(); final String query = search.getText();
        if (query.trim().isEmpty()) { if (route.equals("search")) navigate("home"); return; }
        if (!route.equals("search")) history.push(route);
        route = "search"; results = null; highlights = Collections.emptyList(); refresh(false);
        final long generation = searchGeneration;
        worker = new SwingWorker<>() {
            protected SearchIndex.Results doInBackground() { return index.search(query); }
            protected void done() {
                if (isCancelled() || generation != searchGeneration || !route.equals("search")) return;
                try { results = get(); highlights = results.terms; refresh(false); }
                catch (CancellationException ignored) { }
                catch (Exception e) { reader.setText("<html><body>Search could not be completed. Please try again.</body></html>"); }
            }
        }; worker.execute();
    }
    public void navigate(String destination) {
        cancelSearch(); if (!destination.equals(route)) history.push(route);
        route = destination;
        if (route.startsWith("topic:")) user.addRecent(route.substring(6).split("#")[0]);
        else if (!route.equals("search")) highlights = Collections.emptyList();
        if (!route.equals("search")) { editingSearch = true; search.setText(""); editingSearch = false; }
        refresh(false);
    }
    private void back() {
        if (history.isEmpty()) { if (!route.equals("home")) navigate("home"); return; }
        cancelSearch(); route = history.pop();
        editingSearch = true; search.setText(route.equals("search") && results != null ? results.query : ""); editingSearch = false;
        if (route.equals("search") && results != null) highlights = results.terms;
        refresh(false);
    }
    void activate(String target) {
        if (target.startsWith("#")) { reader.scrollToReference(target.substring(1)); return; }
        if (target.startsWith("action:bookmark:")) { user.toggleBookmark(target.substring(16)); refresh(true); return; }
        if (target.equals("action:clear-recents")) { user.clearRecents(); refresh(true); return; }
        if (target.startsWith("https://") || target.startsWith("http://")) {
            try {
                URI uri = URI.create(target);
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) Desktop.getDesktop().browse(uri);
                else new ProcessBuilder("xdg-open", uri.toASCIIString()).start();
            } catch (Exception e) { JOptionPane.showMessageDialog(this, "Could not open your browser.\n" + target); }
            return;
        }
        if (target.startsWith("topic:") || target.startsWith("category:") || target.startsWith("notice:") || Arrays.asList("home", "sources", "glossary", "about", "bookmarks").contains(target)) navigate(target);
    }
    private void refresh(boolean keepPosition) {
        int position = scroll.getVerticalScrollBar().getValue();
        // A fresh document avoids accumulating CSS and anchors between pages.
        reader.setDocument(((HTMLEditorKit) reader.getEditorKit()).createDefaultDocument());
        reader.setText(renderer.render(route, results, dark, highlights)); reader.setCaretPosition(0);
        SwingUtilities.invokeLater(() -> {
            if (keepPosition) scroll.getVerticalScrollBar().setValue(position);
            else if (route.contains("#") && !route.endsWith("#b-1")) reader.scrollToReference(route.substring(route.indexOf('#') + 1));
        });
    }
    public void close() { cancelSearch(); }
}
