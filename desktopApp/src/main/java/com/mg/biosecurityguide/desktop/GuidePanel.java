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
    private final JPanel sidebar = new JPanel(new BorderLayout());
    private final JPanel content = new JPanel(new BorderLayout());
    private final Map<String, JButton> navigation = new LinkedHashMap<>();
    private final JPanel menu = Ui.column();
    private final JPanel settings = Ui.column();
    private final JPanel toolbar = new JPanel(new BorderLayout(12, 0));
    private final JButton backButton = new JButton();
    private final JButton clearSearch = new JButton();
    private final Set<String> expandedNotices = new LinkedHashSet<>();
    private String pendingNotice;
    private final JLabel status = new JLabel();
    private GlossaryView glossary;
    private QuizView quiz;
    private int readerWidth;
    private final boolean systemDark = Ui.systemDark();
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
    private final javax.swing.Timer resizeReader = new javax.swing.Timer(150, e -> {
        if (route.startsWith("topic:")) refresh(true);
    });

    public GuidePanel(Library library, UserStore user) {
        super(new BorderLayout()); this.library = library; this.user = user;
        index = new SearchIndex(library); renderer = new PageRenderer(library, user);
        dark = user.theme.equals("Dark") || user.theme.equals("System") && systemDark;
        Ui.theme(dark);
        setPreferredSize(new Dimension(1180, 820));
        sidebar.setBorder(BorderFactory.createEmptyBorder(24, 16, 18, 16)); sidebar.setPreferredSize(new Dimension(228, 600));
        JPanel brand = new JPanel(new BorderLayout(12, 0)); brand.setOpaque(false);
        brand.add(new JLabel(new GuideIcon("shield",32,Ui.accent(dark))),BorderLayout.WEST);
        JPanel name=Ui.column();Ui.add(name,Ui.label("Biosecurity",19,true,Ui.foreground(dark)),3);
        Ui.add(name,Ui.label("GUIDE / AUSTRALIA",10,true,Ui.muted(dark)),0);brand.add(name);
        brand.setBorder(BorderFactory.createEmptyBorder(0,4,24,0));sidebar.add(brand,BorderLayout.NORTH);
        navButton("Overview", "home", "home");navButton("Glossary", "glossary", "book");navButton("Saved guides", "bookmarks", "bookmark");navButton("Knowledge practice", "quiz", "quiz");
        menu.add(Box.createVerticalStrut(22)); Ui.add(menu,Ui.label("GUIDE LIBRARY",10,true,Ui.muted(dark)),12);
        Map<String,String> shortNames=Map.of("basics","Biosecurity basics","aa-program","Arrangements","aa-classes","AA classes","pests","Pests & seasons","treatments","Treatments","customs","Customs & storage","records","Forms & records");
        for(Category c:library.bundle.categories)navButton(shortNames.getOrDefault(c.id,c.title),"category:"+c.id,c.icon);
        menu.add(Box.createVerticalStrut(14));navButton("About & sources", "about", "info");
        JScrollPane menuScroll=Ui.scroll(menu,dark);menuScroll.setOpaque(false);menuScroll.getViewport().setOpaque(false);sidebar.add(menuScroll,BorderLayout.CENTER);
        settings.setBorder(BorderFactory.createEmptyBorder(16,4,0,4));
        Ui.add(settings,Ui.label("APPEARANCE",10,true,Ui.muted(dark)),6);
        theme = new JComboBox<>(new String[]{"System", "Light", "Dark"});theme.setSelectedItem(user.theme);
        theme.getAccessibleContext().setAccessibleName("Appearance");theme.setMaximumSize(new Dimension(Integer.MAX_VALUE,32));Ui.add(settings,theme,10);
        Ui.add(settings,Ui.label("TEXT SIZE",10,true,Ui.muted(dark)),6);
        textSize = new JComboBox<>(new String[]{"Default", "Large", "Larger"});textSize.setSelectedItem(user.textSize);
        textSize.getAccessibleContext().setAccessibleName("Reading size");textSize.setToolTipText("Reading size");textSize.setMaximumSize(new Dimension(Integer.MAX_VALUE,32));Ui.add(settings,textSize,14);
        Ui.add(settings,Ui.label("Available offline",12,true,Ui.accent(dark)),0);sidebar.add(settings,BorderLayout.SOUTH);
        add(sidebar, BorderLayout.WEST);
        JPanel main = new JPanel(new BorderLayout());
        backButton.setIcon(new GuideIcon("back",18,Ui.accent(dark)));backButton.setToolTipText("Back (Alt+Left)");backButton.getAccessibleContext().setAccessibleName("Back");backButton.setPreferredSize(new Dimension(42,42));backButton.addActionListener(e -> back());toolbar.add(backButton,BorderLayout.WEST);
        search.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        search.putClientProperty("JTextField.placeholderText","Search guides, AA classes and terms…");
        search.putClientProperty("JTextField.leadingIcon",new GuideIcon("search",18,Ui.muted(dark)));
        search.setToolTipText("Search the whole guide (Ctrl+F or Ctrl+K)");
        search.getAccessibleContext().setAccessibleName("Search the offline guide");toolbar.add(search,BorderLayout.CENTER);
        clearSearch.setIcon(new GuideIcon("close",18,Ui.accent(dark)));clearSearch.setPreferredSize(new Dimension(36,36));
        clearSearch.setToolTipText("Clear search");clearSearch.getAccessibleContext().setAccessibleName("Clear search");
        clearSearch.putClientProperty("JButton.buttonType","borderless");clearSearch.addActionListener(e->search.setText(""));toolbar.add(clearSearch,BorderLayout.EAST);
        main.add(toolbar,BorderLayout.NORTH);main.add(content,BorderLayout.CENTER);add(main,BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(6,12,6,12));status.setText(user.error());status.setVisible(user.error()!=null);main.add(status,BorderLayout.SOUTH);
        reader.setEditable(false);reader.setContentType("text/html");reader.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,true);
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
            private void changed() { clearSearch.setEnabled(!search.getText().isEmpty());if (!editingSearch) debounce.restart(); }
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
    private void navButton(String label, String destination, String icon) {
        JButton button = Ui.link(label,icon,dark,()->navigate(destination));
        button.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,13));button.setMargin(new Insets(10,10,10,10));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE,40));navigation.put(destination,button);Ui.add(menu,button,3);
    }
    private void applyTheme() {
        dark=user.theme.equals("Dark") || user.theme.equals("System") && systemDark;
        Ui.theme(dark);SwingUtilities.updateComponentTreeUI(this);SwingUtilities.updateComponentTreeUI(scroll);
        SwingUtilities.updateComponentTreeUI(glossary);
        sidebar.setBackground(Ui.surface(dark));sidebar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,0,0,1,Ui.line(dark)),BorderFactory.createEmptyBorder(24,16,18,16)));
        toolbar.setBackground(Ui.surface(dark));
        toolbar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,0,1,0,Ui.line(dark)),BorderFactory.createEmptyBorder(16,28,16,28)));
        search.setBackground(Ui.background(dark));
        recolorLabels(this);
        reader.setBackground(Ui.background(dark));reader.setForeground(Ui.foreground(dark));reader.setCaretColor(Ui.foreground(dark));
        search.putClientProperty("JTextField.leadingIcon",new GuideIcon("search",18,Ui.muted(dark)));
        glossary.restyle(dark);
    }
    private void recolorLabels(Container parent) {
        for(Component child:parent.getComponents()){
            if(child instanceof JLabel){
                child.setForeground(child.getFont().getSize()>=18?Ui.foreground(dark):Ui.muted(dark));
                JLabel label=(JLabel)child;if(label.getIcon() instanceof GuideIcon)label.setIcon(((GuideIcon)label.getIcon()).recolor(Ui.accent(dark)));
            }
            if(child instanceof AbstractButton){
                AbstractButton button=(AbstractButton)child;if(button.getIcon() instanceof GuideIcon)button.setIcon(((GuideIcon)button.getIcon()).recolor(Ui.accent(dark)));
            }
            if(child instanceof Container)recolorLabels((Container)child);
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
        if (target.startsWith("topic:") || target.startsWith("category:") || target.startsWith("notice:") || target.startsWith("about#licence:") || Arrays.asList("home", "sources", "glossary", "about", "bookmarks", "quiz").contains(target)) navigate(target);
    }
    private void refresh(boolean keepPosition) {
        int position=scroll.getVerticalScrollBar().getValue();
        content.removeAll();
        backButton.setEnabled(!history.isEmpty() || !route.equals("home"));
        clearSearch.setEnabled(!search.getText().isEmpty());
        for(Map.Entry<String,JButton> entry:navigation.entrySet()){
            boolean selected=route.equals(entry.getKey());
            if(entry.getKey().equals("about") && (route.equals("sources") || route.startsWith("about#licence:") || route.startsWith("notice:")))selected=true;
            if(route.startsWith("topic:") && entry.getKey().startsWith("category:")){
                Topic t=library.topic(route.substring(6).split("#")[0]);selected=t!=null && entry.getKey().equals("category:"+t.category);
            }
            JButton button=entry.getValue();button.setBackground(selected?(dark?new Color(0x28443f):new Color(0xe0f0e8)):Ui.surface(dark));
            button.setForeground(selected?Ui.accent(dark):Ui.foreground(dark));
            button.putClientProperty("JButton.buttonType",selected?null:"borderless");
            button.setFont(button.getFont().deriveFont(selected?Font.BOLD:Font.PLAIN));
        }
        if(route.equals("quiz")) {
            if (quiz == null) quiz = new QuizView(library, user, dark, this::activate);
            else quiz.restyle(dark);
            content.add(quiz);
        } else if(route.equals("about")) {
            scroll.setViewportView(new AboutView(library,user,dark,expandedNotices,this::activate));content.add(scroll);
        } else if(route.equals("glossary")){
            glossary.restyle(dark);content.add(glossary);
        } else if(route.equals("home") || route.startsWith("category:") || route.equals("bookmarks")) {
            scroll.setViewportView(BrowsePage.create(library,user,route,dark,this::activate));content.add(scroll);
        } else {
            scroll.setViewportView(reader);
            reader.setDocument(((HTMLEditorKit)reader.getEditorKit()).createDefaultDocument());
            reader.setText(renderer.render(route,results,dark,highlights,Math.max(180,scroll.getViewport().getWidth()-80)));reader.setCaretPosition(0);content.add(scroll);
        }
        status.setText(user.error());status.setVisible(user.error()!=null);
        content.revalidate();content.repaint();
        String noticeToReveal = pendingNotice;
        pendingNotice = null;
        SwingUtilities.invokeLater(()->{
            if(keepPosition)scroll.getVerticalScrollBar().setValue(position);
            else if(noticeToReveal != null && scroll.getViewport().getView() instanceof AboutView)
                ((AboutView)scroll.getViewport().getView()).reveal(noticeToReveal);
            else if(route.startsWith("topic:") && route.contains("#") && !route.endsWith("#b-1"))reader.scrollToReference(route.substring(route.indexOf('#')+1));
            else scroll.getVerticalScrollBar().setValue(0);
        });
    }
    public void close(){cancelSearch();resizeReader.stop();glossary.close();}
}
