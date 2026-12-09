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
    /** The reading column is centred by the pane's own margins, so resizing needs no new document. */
    final JEditorPane reader = new JEditorPane() {
        @Override public Insets getInsets() { return Ui.columnInsets(this); }
    };
    private final JScrollPane scroll = new JScrollPane(reader);
    private final JPanel sidebar = new JPanel(new BorderLayout());
    private final JPanel content = new JPanel(new BorderLayout());
    private final ContentsRail rail = new ContentsRail();
    private final Map<String, Integer> anchorTops = new HashMap<>();
    /** Holds the pages and, above their right margin, the section list of the guide being read. */
    private final JPanel stage = new JPanel(null) {
        @Override public boolean isOptimizedDrawingEnabled() { return !rail.isVisible(); }
        @Override public void doLayout() {
            content.setBounds(0, 0, getWidth(), getHeight());
            if (rail.isVisible()) rail.setBounds(getWidth() - Ui.pageInsets(getWidth()).right + ContentsRail.GAP, 34, ContentsRail.RAIL_WIDTH,
                Math.min(rail.getPreferredSize().height, Math.max(0, getHeight() - 60)));
        }
    };
    private final Map<String, NavButton> navigation = new LinkedHashMap<>();
    private final JPanel menu = Ui.column();
    private final JPanel toolbar = new JPanel(new BorderLayout(10, 0)) {
        @Override public Insets getInsets() {
            Insets page = Ui.pageInsets(getWidth() > 0 ? getWidth() : 880);
            return new Insets(14, Math.max(14, page.left - 52), 13, page.right);
        }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g); g.setColor(Ui.line(dark)); g.fillRect(0, getHeight() - 1, getWidth(), 1);
        }
    };
    private final JButton backButton = new JButton();
    private final JButton clearSearch = new JButton();
    private final JLabel brandMark = new JLabel(new Ui.Mark(38));
    private JScrollPane menuScroll;
    private final Set<String> expandedNotices = new LinkedHashSet<>();
    private String pendingNotice;
    private final JLabel status = new JLabel();
    private GlossaryView glossary;
    private QuizView quiz;
    private int readerWidth;
    private final Deque<String> history = new ArrayDeque<>();
    private final javax.swing.Timer debounce;
    private SwingWorker<SearchIndex.Results, Void> worker;
    private long searchGeneration;
    private String route = "home";
    private SearchIndex.Results results;
    private List<String> highlights = Collections.emptyList();
    private SettingsView settingsView;
    private final java.beans.PropertyChangeListener systemAppearance = event -> SwingUtilities.invokeLater(() -> {
        if (isDisplayable()) updateSystemAppearance();
    });
    private boolean editingSearch;
    private boolean dark;
    private final javax.swing.Timer resizeReader = new javax.swing.Timer(150, e -> {
        if (route.startsWith("topic:")) refresh(true);
    });

    public GuidePanel(Library library, UserStore user) {
        super(new BorderLayout()); this.library = library; this.user = user;
        index = new SearchIndex(library); renderer = new PageRenderer(library, user);
        dark = user.theme.equals("Dark") || user.theme.equals("System") && Ui.systemDark();
        Ui.theme(dark, user);
        setPreferredSize(new Dimension(1180, 820));
        sidebar.setPreferredSize(new Dimension(236, 600));
        JPanel brand = new JPanel(new BorderLayout(12, 0)); brand.setOpaque(false);
        brand.add(brandMark, BorderLayout.WEST);
        JPanel name = Ui.column(); name.add(Box.createVerticalGlue());
        Ui.add(name, Ui.role(Ui.label("Biosecurity Guide AU", 14, true, Ui.foreground(dark)), "fg"), 3);
        Ui.add(name, Ui.role(Ui.overline("AUSTRALIA", Ui.muted(dark)), "muted"), 0);
        name.add(Box.createVerticalGlue()); brand.add(name);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 6, 22, 0)); sidebar.add(brand, BorderLayout.NORTH);
        navButton("Home", "home", "home"); navButton("Glossary", "glossary", "book");
        navButton("Saved guides", "bookmarks", "bookmark"); navButton("Quiz", "quiz", "quiz");
        menu.add(Box.createVerticalStrut(20));
        JLabel libraryLabel = Ui.role(Ui.overline("GUIDE LIBRARY", Ui.muted(dark)), "muted");
        libraryLabel.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0)); Ui.add(menu, libraryLabel, 8);
        Map<String,String> shortNames=Map.of("basics","Biosecurity basics","aa-program","Arrangements","aa-classes","AA classes","pests","Pests & seasons","treatments","Treatments","customs","Customs & storage","records","Forms & records");
        for (Category c : library.bundle.categories) navButton(shortNames.getOrDefault(c.id, c.title), "category:" + c.id, c.icon);
        menu.add(Box.createVerticalStrut(20)); navButton("Settings", "settings", "settings");
        navButton("About & sources", "about", "info");
        menuScroll = Ui.scroll(menu, dark); menuScroll.setOpaque(false); menuScroll.getViewport().setOpaque(false);
        sidebar.add(menuScroll, BorderLayout.CENTER);
        JLabel offline = Ui.role(Ui.label("Available offline", 12, true, Ui.accent(dark)), "accent");
        offline.setIcon(new GuideIcon("dot", 14, Ui.accent(dark))); offline.setIconTextGap(8);
        offline.setBorder(BorderFactory.createEmptyBorder(14, 6, 0, 6)); sidebar.add(offline, BorderLayout.SOUTH);
        add(sidebar, BorderLayout.WEST);
        JPanel main = new JPanel(new BorderLayout());
        backButton.setToolTipText("Back (Alt+Left)"); backButton.getAccessibleContext().setAccessibleName("Back");
        backButton.setIcon(new GuideIcon("back", 18, Ui.accent(dark)));
        backButton.putClientProperty("JButton.buttonType", "borderless"); backButton.setPreferredSize(new Dimension(42, 44));
        backButton.addActionListener(e -> back()); toolbar.add(backButton, BorderLayout.WEST);
        search.setFont(Ui.font(Font.PLAIN, 15)); search.setPreferredSize(new Dimension(100, 44));
        search.putClientProperty("JComponent.roundRect", true);
        search.putClientProperty("JTextField.placeholderText", "Search guides, AA classes and terms…");
        search.putClientProperty("JTextField.padding", new Insets(0, 8, 0, 6));
        search.setToolTipText("Search the whole guide (Ctrl+F or Ctrl+K)");
        search.getAccessibleContext().setAccessibleName("Search the offline guide"); toolbar.add(search, BorderLayout.CENTER);
        clearSearch.setIcon(new GuideIcon("close", 16, Ui.muted(dark))); clearSearch.setPreferredSize(new Dimension(32, 32));
        clearSearch.setToolTipText("Clear search"); clearSearch.getAccessibleContext().setAccessibleName("Clear search");
        clearSearch.putClientProperty("JButton.buttonType", "toolBarButton"); clearSearch.setCursor(Cursor.getDefaultCursor());
        clearSearch.addActionListener(e -> { search.setText(""); search.requestFocusInWindow(); });
        search.putClientProperty("JTextField.trailingComponent", clearSearch);
        stage.add(rail); stage.add(content);
        stage.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent event) { if (route.startsWith("topic:") && railFits() != rail.isVisible()) resizeReader.restart(); }
        });
        scroll.getViewport().addChangeListener(e -> followReading());
        main.add(toolbar, BorderLayout.NORTH); main.add(stage, BorderLayout.CENTER); add(main, BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(6,12,6,12));status.setText(user.error());status.setVisible(user.error()!=null);main.add(status,BorderLayout.SOUTH);
        reader.setEditable(false);reader.setEditorKit(new GuideKit(() -> dark));reader.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,true);
        reader.getAccessibleContext().setAccessibleName("Guide content");
        reader.addHyperlinkListener(e->{if(e.getEventType()==HyperlinkEvent.EventType.ACTIVATED)activate(e.getDescription());});
        scroll.setBorder(BorderFactory.createEmptyBorder());scroll.getVerticalScrollBar().setUnitIncrement(24);
        resizeReader.setRepeats(false);
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent event) { int width = scroll.getViewport().getWidth(); if (width != readerWidth) { readerWidth = width; if(route.startsWith("topic:"))resizeReader.restart(); } }
        });
        glossary=new GlossaryView(library,user,dark,this::activate);
        debounce = new javax.swing.Timer(100, e -> startSearch()); debounce.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { changed(); }
            private void changed() { clearSearch.setVisible(!search.getText().isEmpty());if (!editingSearch) debounce.restart(); }
        });
        InputMap keys = getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT); ActionMap actions = getActionMap();
        keys.put(KeyStroke.getKeyStroke("control F"), "search"); keys.put(KeyStroke.getKeyStroke("control K"), "search");
        keys.put(KeyStroke.getKeyStroke("ESCAPE"), "back"); keys.put(KeyStroke.getKeyStroke("alt LEFT"), "back");
        actions.put("search", new AbstractAction() { public void actionPerformed(ActionEvent e) { search.requestFocusInWindow(); search.selectAll(); } });
        actions.put("back", new AbstractAction() { public void actionPerformed(ActionEvent e) { back(); } });
        applyTheme(); refresh(false);
    }
    private void settingsChanged(String focus) {
        SettingsView previous = settingsView;
        if (!focus.equals(SettingsView.TEXT_SIZE)) applyTheme();
        refresh(true);
        SettingsView page = settingsView;
        if (!focus.equals(SettingsView.PALETTE)) page.restoreEditor(previous);
        SwingUtilities.invokeLater(() -> { if (settingsView == page) page.focusControl(focus); });
    }
    @Override public void addNotify() {
        super.addNotify();
        Toolkit toolkit = Toolkit.getDefaultToolkit();
        toolkit.addPropertyChangeListener("win.lightTheme.on", systemAppearance);
        toolkit.addPropertyChangeListener("gnome.Net/ThemeName", systemAppearance);
    }

    @Override public void removeNotify() {
        Toolkit toolkit = Toolkit.getDefaultToolkit();
        toolkit.removePropertyChangeListener("win.lightTheme.on", systemAppearance);
        toolkit.removePropertyChangeListener("gnome.Net/ThemeName", systemAppearance);
        super.removeNotify();
    }

    private void updateSystemAppearance() {
        if (!user.theme.equals("System") || dark == Ui.systemDark()) return;
        SettingsView previous = settingsView;
        applyTheme();
        refresh(true);
        if (previous != null) settingsView.restoreEditor(previous);
    }

    private void navButton(String label, String destination, String icon) {
        NavButton button = new NavButton(label, icon, () -> navigate(destination));
        navigation.put(destination, button); Ui.add(menu, button, 2);
    }
    private void applyTheme() {
        dark=user.theme.equals("Dark") || user.theme.equals("System") && Ui.systemDark();
        Ui.theme(dark, user);SwingUtilities.updateComponentTreeUI(this);SwingUtilities.updateComponentTreeUI(scroll);
        SwingUtilities.updateComponentTreeUI(glossary);
        setBackground(Ui.background(dark)); content.setBackground(Ui.background(dark));
        sidebar.setBackground(Ui.sidebar(dark));sidebar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,0,0,1,Ui.line(dark)),BorderFactory.createEmptyBorder(22,12,18,12)));
        menuScroll.getVerticalScrollBar().putClientProperty("FlatLaf.style", "track: " + Ui.hex(Ui.sidebar(dark)));
        toolbar.setBackground(Ui.background(dark));
        search.setBackground(Ui.surface(dark));
        Ui.recolor(sidebar, dark);
        backButton.setIcon(new GuideIcon("back", 18, Ui.accent(dark)));
        clearSearch.setIcon(new GuideIcon("close", 16, Ui.muted(dark)));
        scroll.getViewport().setBackground(Ui.background(dark));
        reader.setBackground(Ui.background(dark));reader.setForeground(Ui.foreground(dark));reader.setCaretColor(Ui.foreground(dark));
        search.putClientProperty("JTextField.leadingIcon",Ui.inset(new GuideIcon("search",18,Ui.muted(dark)),8));
        glossary.restyle(dark);
        MediaViewer.refreshOwned(this, dark);
    }
    /** Sidebar destination: a quiet row that becomes a tinted pill for the current section. */
    private final class NavButton extends JButton {
        private final String icon;
        private boolean current;
        NavButton(String label, String icon, Runnable action) {
            super(label); this.icon = icon;
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false); setRolloverEnabled(true);
            setHorizontalAlignment(SwingConstants.LEFT); setBorder(BorderFactory.createEmptyBorder(0, 44, 0, 8));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); addActionListener(e -> action.run()); current(false);
        }
        void current(boolean value) {
            current = value; setFont(Ui.font(value ? Font.BOLD : Font.PLAIN, 13));
            setForeground(value ? Ui.accent(dark) : Ui.foreground(dark));
            getAccessibleContext().setAccessibleDescription(value ? "Current section" : null); repaint();
        }
        @Override public Dimension getPreferredSize() { return new Dimension(super.getPreferredSize().width, 38); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 38); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = Ui.smooth(graphics); int w = getWidth(), h = getHeight();
            boolean over = getModel().isRollover() || getModel().isPressed();
            if (current || over) { g.setColor(current ? Ui.tint(dark) : Ui.hover(dark)); g.fillRoundRect(0, 1, w, h - 2, 12, 12); }
            if (isFocusOwner()) { g.setColor(Ui.accent(dark)); g.setStroke(new BasicStroke(2f)); g.drawRoundRect(1, 2, w - 2, h - 4, 12, 12); }
            new GuideIcon(icon, 18, current ? Ui.accent(dark) : Ui.muted(dark)).paintIcon(this, g, 14, (h - 18) / 2);
            g.dispose(); super.paintComponent(graphics);
        }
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
        if (destination.startsWith("notice:")) {
            LicenceNotices.Notice notice = LicenceNotices.forLegacyFile(destination.substring(7));
            if (notice != null) destination = "about#licence:" + notice.id;
        }
        if (destination.startsWith("about#licence:")) {
            LicenceNotices.Notice notice = LicenceNotices.find(destination.substring("about#licence:".length()));
            if (notice != null) { expandedNotices.add(notice.id); pendingNotice = notice.id; }
            destination = "about";
        }
        cancelSearch(); if (!destination.equals(route)) history.push(route);
        route = destination;
        if (route.startsWith("topic:")) user.addRecent(route.substring(6).split("#")[0]);
        else if (!route.equals("search")) highlights = Collections.emptyList();
        if (!route.equals("search")) { editingSearch = true; search.setText(""); editingSearch = false; }
        refresh(false);
        if (settingsView != null) {
            SettingsView page = settingsView;
            SwingUtilities.invokeLater(() -> { if (settingsView == page) page.focusControl(SettingsView.THEME_MODE); });
        }
    }
    private void back() {
        if (history.isEmpty()) { if (!route.equals("home")) navigate("home"); return; }
        cancelSearch(); route = history.pop();
        editingSearch = true; search.setText(route.equals("search") && results != null ? results.query : ""); editingSearch = false;
        if (route.equals("search") && results != null) highlights = results.terms;
        refresh(false);
    }
    void activate(String target) {
        if (target.startsWith("media:")) { MediaViewer.show(this, target.substring(6)); return; }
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
        if (target.startsWith("topic:") || target.startsWith("category:") || target.startsWith("notice:") || target.startsWith("about#licence:") || Arrays.asList("home", "sources", "glossary", "about", "bookmarks", "quiz", "settings").contains(target)) navigate(target);
    }
    private void refresh(boolean keepPosition) {
        int position=scroll.getVerticalScrollBar().getValue();
        content.removeAll();
        settingsView = null;
        backButton.setEnabled(!history.isEmpty() || !route.equals("home"));
        clearSearch.setVisible(!search.getText().isEmpty());
        for(Map.Entry<String,NavButton> entry:navigation.entrySet()){
            boolean selected=route.equals(entry.getKey());
            if(entry.getKey().equals("about") && (route.equals("sources") || route.startsWith("about#licence:") || route.startsWith("notice:")))selected=true;
            if(route.startsWith("topic:") && entry.getKey().startsWith("category:")){
                Topic t=library.topic(route.substring(6).split("#")[0]);selected=t!=null && entry.getKey().equals("category:"+t.category);
            }
            entry.getValue().current(selected);
        }
        prepareRail();
        if(route.equals("quiz")) {
            if (quiz == null) quiz = new QuizView(library, user, dark, target -> {
                activate(target);
                SwingUtilities.invokeLater(() -> { if (route.equals(target)) reader.requestFocusInWindow(); });
            });
            else quiz.restyle(dark);
            content.add(quiz);
        } else if (route.equals("settings")) {
            settingsView = new SettingsView(user, dark, this::settingsChanged);
            scroll.setViewportView(settingsView); content.add(scroll);
        } else if(route.equals("about")) {
            scroll.setViewportView(new AboutView(library,user,dark,expandedNotices,this::activate));content.add(scroll);
        } else if(route.equals("glossary")){
            glossary.restyle(dark);content.add(glossary);
        } else if(route.equals("home") || route.startsWith("category:") || route.equals("bookmarks")) {
            scroll.setViewportView(BrowsePage.create(library,user,route,dark,this::activate));content.add(scroll);
        } else {
            scroll.setViewportView(reader);
            reader.setDocument(((HTMLEditorKit)reader.getEditorKit()).createDefaultDocument());
            reader.setText(renderer.render(route,results,dark,highlights,columnWidth()));reader.setCaretPosition(0);content.add(scroll);
        }
        status.setText(user.error());status.setVisible(user.error()!=null);
        stage.revalidate();content.revalidate();stage.repaint();
        String noticeToReveal = pendingNotice;
        pendingNotice = null;
        SwingUtilities.invokeLater(()->{
            if(keepPosition)scroll.getVerticalScrollBar().setValue(position);
            else if(noticeToReveal != null && scroll.getViewport().getView() instanceof AboutView)
                ((AboutView)scroll.getViewport().getView()).reveal(noticeToReveal);
            else if(route.startsWith("topic:") && route.contains("#") && !route.endsWith("#b-1"))reader.scrollToReference(route.substring(route.indexOf('#')+1));
            else scroll.getVerticalScrollBar().setValue(0);
            followReading();
        });
    }
    /** Lists the guide's sections beside the column when the margin and the window height allow it. */
    private void prepareRail() {
        rail.clear(); rail.restyle(dark); anchorTops.clear(); boolean show = false;
        Topic topic = route.startsWith("topic:") ? library.topic(route.substring(6).split("#")[0]) : null;
        if (topic != null && ContentsRail.fits(stage.getWidth())) {
            List<Markdown.Block> blocks = Markdown.parse(topic.body);
            for (int i = 0; i < blocks.size(); i++) if (blocks.get(i).kind == Markdown.Kind.HEADING)
                rail.add("b" + i, Markdown.stripInline(blocks.get(i).text), blocks.get(i).level > 2, user.scale(), anchor -> activate("#" + anchor));
            show = rail.count() >= 3 && rail.getPreferredSize().height <= stage.getHeight() - 60;
        }
        rail.setVisible(show); renderer.inlineContents = !show;
    }
    private boolean railFits() { return ContentsRail.fits(stage.getWidth()) && (!rail.isVisible() || rail.getPreferredSize().height <= stage.getHeight() - 60); }
    /** Marks in the rail the section whose heading has most recently passed the top of the window. */
    private void followReading() {
        if (!rail.isVisible() || scroll.getViewport().getView() != reader || reader.getHeight() == 0) return;
        if (anchorTops.isEmpty() && reader.getDocument() instanceof HTMLDocument) {
            for (HTMLDocument.Iterator link = ((HTMLDocument) reader.getDocument()).getIterator(HTML.Tag.A); link.isValid(); link.next()) {
                Object name = link.getAttributes().getAttribute(HTML.Attribute.NAME); if (name == null) continue;
                try { java.awt.geom.Rectangle2D spot = reader.modelToView2D(link.getStartOffset()); if (spot != null) anchorTops.put(name.toString(), (int) spot.getY()); }
                catch (javax.swing.text.BadLocationException ignored) { }
            }
        }
        Rectangle view = scroll.getViewport().getViewRect(); String reading = rail.first();
        for (String anchor : rail.anchors()) {
            Integer top = anchorTops.get(anchor);
            if (top != null && (top <= view.y + 96 || view.y > 0 && view.y + view.height >= reader.getHeight() - 2)) reading = anchor;
        }
        rail.current(reading);
    }
    private int columnWidth() {
        // Native scrollbar widths differ. Use the actual reading area and the
        // same clamped insets as the pane, so fixed-size illustrations fit it.
        int width = scroll.getViewport().getWidth();
        if (width <= 0) width = scroll.getWidth();
        Insets page = reader.getInsets();
        return Math.max(180, width - page.left - page.right);
    }
    public void close(){cancelSearch();resizeReader.stop();glossary.close();}
}
