package com.mg.biosecurityguide.android;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.text.*;
import android.text.method.LinkMovementMethod;
import android.text.style.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import com.mg.biosecurityguide.data.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

/** Java-only Android UI, using platform Views and local bundled resources. */
public final class MainActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private final Deque<String> history = new ArrayDeque<>();
    private final Map<String, View> anchors = new HashMap<>();
    private Library library;
    private SearchIndex index;
    private GlossaryIndex glossaryIndex;
    private QuizScreen quiz;
    private Bundle restoredQuiz;
    private GuideMedia media;
    private AlertDialog illustrationDialog;
    private UserStore user;
    private LinearLayout root, content, glossaryResults, globalSearchBar;
    private final Map<String, TextView> navigation = new LinkedHashMap<>();
    private ImageButton backButton;
    private ScrollView scroll;
    private EditText search;
    private String route = "home";
    private SearchIndex.Results results;
    private List<String> highlights = Collections.emptyList();
    private boolean dark, editingSearch, destroyed;
    private int bg, fg, surface, muted, primary, border, highlight;
    private long generation;
    private Runnable pendingSearch;
    private Future<?> searchTask;
    private int restoreScroll;
    private String restoreQuery = "", lastQuery = "";
    private String glossaryCategory = "", glossaryGroup = "", glossaryQuery = "";
    private boolean glossaryBrowseAll;
    private final Set<String> expandedLicences = new LinkedHashSet<>();
    private String licenceToReveal;


    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        user = new UserStore(getFilesDir().toPath().resolve("user.json"));
        if (state != null) {
            lastQuery = state.getString("lastQuery", "");
            restoredQuiz = state.getBundle("quiz");
            glossaryCategory = state.getString("glossaryCategory", "");
            glossaryGroup = state.getString("glossaryGroup", "");
            glossaryQuery = state.getString("glossaryQuery", "");
            glossaryBrowseAll = state.getBoolean("glossaryBrowseAll");
            route = state.getString("route", "home"); restoreQuery = state.getString("query", ""); restoreScroll = state.getInt("scroll");
            ArrayList<String> stack = state.getStringArrayList("history"); if (stack != null) history.addAll(stack);
            ArrayList<String> licences = state.getStringArrayList("expandedLicences");
            if (licences != null) expandedLicences.addAll(licences);
        }
        buildChrome(); text(content, "Loading the offline guide…", 18, false);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        background.execute(() -> {
            try {
                Library loaded = Library.load(); SearchIndex loadedIndex = new SearchIndex(loaded);
                QuizBank loadedQuiz;
                try { loadedQuiz = QuizBank.load(loaded); } catch (IOException unavailable) { loadedQuiz = null; }
                final QuizBank quizBank = loadedQuiz;
                GuideMedia loadedMedia;
                try { loadedMedia = GuideMedia.load(); } catch (IOException unavailable) { loadedMedia = null; }
                final GuideMedia guideMedia = loadedMedia;
                SearchIndex.Results restoredResults = lastQuery.isEmpty() ? null : loadedIndex.search(lastQuery);
                main.post(() -> {
                    if (destroyed) return;
                    library = loaded; index = loadedIndex; glossaryIndex = new GlossaryIndex(loaded); results = restoredResults;
                    media = guideMedia;
                    quiz = new QuizScreen(this, library, user, quizBank, this::render, this::navigate, restoredQuiz);
                    if (results != null && route.startsWith("topic:")) highlights = results.terms;
                    if (route.equals("search") && !restoreQuery.isEmpty()) startSearch();
                    else { render(); scroll.post(() -> scroll.scrollTo(0, restoreScroll)); }
                });
            } catch (Exception e) {
                main.post(() -> { if (!destroyed) { content.removeAllViews(); text(content, "The bundled guide could not be loaded. Reinstall the application without clearing its data.", 18, false); } });
            }
        });
    }
    private void palette() {
        boolean systemDark = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        dark = user.theme.equals("Dark") || user.theme.equals("System") && systemDark;
        bg = color(dark ? "#101a18" : "#f2f6f4"); fg = color(dark ? "#e6eeeb" : "#17332b");
        surface = color(dark ? "#192723" : "#ffffff"); muted = color(dark ? "#a4b8b0" : "#5b7067");
        primary = color(dark ? "#8bdcc2" : "#16654e"); border = color(dark ? "#30463e" : "#dce7e1"); highlight = color(dark ? "#6b5200" : "#ffe08a");
    }
    private void buildChrome() {
        palette(); root = vertical(); root.setBackgroundColor(bg); setContentView(root);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets size = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                view.setPadding(size.left, size.top, size.right, size.bottom);
                WindowInsetsController controller = getWindow().getInsetsController();
                if (controller != null) controller.setSystemBarsAppearance(dark ? 0 : WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            } else applyLegacyInsets(view, insets);
            return insets;
        });
        root.requestApplyInsets();
        LinearLayout titlebar = horizontal(); titlebar.setPadding(dp(8), dp(8), dp(20), dp(6));
        backButton = iconButton("back", "Go back", this::goBack); titlebar.addView(backButton, new LinearLayout.LayoutParams(dp(44), dp(48)));
        ImageView brand = iconView("shield", primary, 27); titlebar.addView(brand, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView name = text(titlebar, "Biosecurity Guide", 18, true); name.setTextColor(fg); name.setPadding(dp(10), 0, 0, 0); name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1)); root.addView(titlebar);
        LinearLayout searchbar = horizontal(); globalSearchBar = searchbar; searchbar.setPadding(dp(16), dp(4), dp(16), dp(10));
        search = searchField("Search the guide…", "Search the offline guide");
        searchbar.addView(search, new LinearLayout.LayoutParams(0, dp(50), 1));
        ImageButton clear = iconButton("close", "Clear search", () -> search.setText(""));
        searchbar.addView(clear, new LinearLayout.LayoutParams(dp(48), dp(50))); root.addView(searchbar);
        scroll = new ScrollView(this); scroll.setFillViewport(true); content = vertical(); content.setPadding(dp(20), dp(16), dp(20), dp(28)); scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout nav = horizontal(); nav.setPadding(dp(8), dp(6), dp(8), dp(6)); nav.setBackgroundColor(surface); navigation.clear();
        navItem(nav, "home", "Home", "home", () -> navigate("home"));
        navItem(nav, "bookmarks", "Saved", "bookmark", () -> navigate("bookmarks"));
        navItem(nav, "glossary", "Glossary", "book", () -> navigate("glossary"));
        navItem(nav, "quiz", "Quiz", "quiz", () -> navigate("quiz"));
        navItem(nav, "more", "More", "more", this::more); root.addView(nav);
        search.setText(restoreQuery);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (editingSearch || library == null) return;
                cancelSearch(); pendingSearch = MainActivity.this::startSearch; main.postDelayed(pendingSearch, 100);
            }
            public void afterTextChanged(Editable e) { }
        });
        search.setOnEditorActionListener((view, action, event) -> {
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) { startSearch(); hideKeyboard(); return true; } return false;
        });
    }
    /** Platform fallback only for Android 8–10, before WindowInsets.Type existed. */
    @SuppressWarnings("deprecation") private void applyLegacyInsets(View view, WindowInsets insets) {
        view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
        view.setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
    private void more() {
        new AlertDialog.Builder(this).setTitle("Biosecurity Guide").setItems(new String[]{"Appearance: " + user.theme, "Text size: " + user.textSize, "About & licences", "Source documents", "Clear recent history"}, (dialog, which) -> {
            if (which == 0) choose("Appearance", new String[]{"System", "Light", "Dark"}, true);
            if (which == 1) choose("Text size", new String[]{"Default", "Large", "Larger"}, false);
            if (which == 2) navigate("about");
            if (which == 3) navigate("sources");
            if (which == 4) { user.clearRecents(); render(); }
        }).show();
    }
    private void choose(String title, String[] options, boolean theme) {
        int selected = Arrays.asList(options).indexOf(theme ? user.theme : user.textSize);
        new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(options, selected, (dialog, which) -> {
            if (theme) user.setTheme(options[which]); else user.setTextSize(options[which]); dialog.dismiss();
            int y = scroll.getScrollY(); restoreQuery = search.getText().toString(); buildChrome(); render(); scroll.post(() -> scroll.scrollTo(0, y));
        }).setNegativeButton("Cancel", null).show();
    }
    private void cancelSearch() {
        generation++; if (pendingSearch != null) main.removeCallbacks(pendingSearch);
        if (searchTask != null) searchTask.cancel(true);
    }
    private void startSearch() {
        if (index == null) return;
        cancelSearch(); String query = search.getText().toString();
        if (query.trim().isEmpty()) { if (route.equals("search")) navigate("home"); return; }
        if (!route.equals("search")) history.push(route); route = "search"; results = null; highlights = Collections.emptyList(); render();
        lastQuery = query; long current = generation;
        searchTask = background.submit(() -> {
            SearchIndex.Results found = index.search(query);
            main.post(() -> { if (!destroyed && current == generation && route.equals("search")) { results = found; highlights = found.terms; render(); } });
        });
    }
    private void navigate(String destination) {
        if (library == null) return;
        if (destination.startsWith("notice:")) {
            LicenceNotices.Notice notice = LicenceNotices.forLegacyFile(destination.substring(7));
            if (notice == null) return;
            expandedLicences.add(notice.id); licenceToReveal = notice.id; destination = "about";
        }
        cancelSearch(); if (!destination.equals(route)) history.push(route); route = destination;
        if (route.startsWith("topic:")) user.addRecent(route.substring(6).split("#")[0]);
        else if (!route.equals("search")) highlights = Collections.emptyList();
        editingSearch = true; search.setText(""); editingSearch = false; hideKeyboard(); render();
    }
    private void goBack() {
        if (route.equals("quiz") && quiz != null && quiz.handleBack()) return;
        if (route.equals("glossary") && (!glossaryCategory.isEmpty() || glossaryBrowseAll || !glossaryQuery.isEmpty())) {
            glossaryCategory = ""; glossaryGroup = ""; glossaryQuery = ""; glossaryBrowseAll = false; hideKeyboard(); render(); return;
        }
        if (history.isEmpty()) { if (route.equals("home")) finish(); else navigate("home"); return; }
        cancelSearch(); route = history.pop();
        editingSearch = true; search.setText(route.equals("search") && results != null ? results.query : ""); editingSearch = false;
        if (route.equals("search") && results != null) highlights = results.terms;
        hideKeyboard(); render();
    }
    // API 33+ uses the platform OnBackInvokedDispatcher registered in onCreate.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override @SuppressWarnings("deprecation") public void onBackPressed() { goBack(); } // Android 8–12 fallback.
    private void hideKeyboard() {
        InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (manager != null) manager.hideSoftInputFromWindow(search.getWindowToken(), 0);
        View focused = getCurrentFocus(); if (focused != null) focused.clearFocus();
    }
    private void render() {
        if (library == null) return;
        content.removeAllViews(); anchors.clear(); glossaryResults = null; scroll.scrollTo(0, 0); updateNavigation();
        if (route.equals("home")) home();
        else if (route.startsWith("category:")) category(route.substring(9));
        else if (route.startsWith("topic:")) topic(route.substring(6).split("#")[0]);
        else if (route.equals("search")) searchResults();
        else if (route.equals("bookmarks")) {
            title("Saved for later", "Your bookmarks are kept on this device.");
            if (user.bookmarks.isEmpty()) paragraph("No bookmarks yet. Open a topic and choose Save topic.");
            for (String id : user.bookmarks) topicCard(library.topic(id));
        } else if (route.equals("glossary")) {
            glossaryScreen();
        } else if (route.equals("quiz")) {
            content.addView(quiz.view(fg, muted, surface, primary, border));
        } else if (route.equals("sources")) {
            title("Source documents", "Editions cited by this guide. External links open in your browser.");
            for (Map.Entry<Source, List<Topic>> entry : library.sources().entrySet()) {
                source(entry.getKey());
                for (Topic t : entry.getValue()) link(content, t.title, "topic:" + t.id);
            }
        } else if (route.startsWith("notice:")) {
            // Preserve older saved routes while presenting licences as part of About.
            LicenceNotices.Notice notice = LicenceNotices.forLegacyFile(route.substring(7));
            if (notice != null) { expandedLicences.add(notice.id); licenceToReveal = notice.id; }
            route = "about"; about();
        } else about();
        if (user.error() != null) paragraph(user.error());
        if (route.contains("#")) jump(route.substring(route.indexOf('#') + 1));
    }
    private void home() {
        title("Your field guide to biosecurity.", "Australian biosecurity, approved arrangements and customs storage — ready whenever you need it.");
        TextView stats = text(content, library.bundle.topics.size() + " GUIDES  ·  " + library.bundle.glossary.size() + " TERMS  ·  OFFLINE", 11, true);
        stats.setTextColor(primary); stats.setPadding(0, dp(8), 0, dp(12)); heading("Browse by category");
        for (Category c : library.bundle.categories) card(c.title, c.description, library.topicsIn(c.id).size() + " guides", "category:" + c.id, c.icon);
        if (!user.recents.isEmpty()) { heading("Recently viewed"); for (String id : user.recents) topicCard(library.topic(id)); }
        paragraph("Independent reference. Check the applicable directions and source edition before acting.");
    }
    private void category(String id) {
        Category c = library.category(id); if (c == null) { title("Category not found", "Return to the guide."); return; }
        title(c.title, c.description); String group = null;
        for (Topic t : library.topicsIn(id)) { if (!t.group.equals(group)) { group = t.group; heading(group); } topicCard(t); }
    }
    private void topic(String id) {
        Topic t = library.topic(id); if (t == null) { title("Topic not found", "This topic is not in this edition."); return; }
        title(t.title, t.summary); Category c = library.category(t.category);
        if (c != null) link(content, c.title, "category:" + c.id);
        Button bookmark = button(user.isBookmarked(id) ? "Remove bookmark" : "Save topic", () -> { user.toggleBookmark(id); int y = scroll.getScrollY(); render(); scroll.post(() -> scroll.scrollTo(0, y)); }); content.addView(bookmark);
        List<Markdown.Block> blocks = Markdown.parse(t.body); heading("On this page");
        for (int i = 0; i < blocks.size(); i++) if (blocks.get(i).kind == Markdown.Kind.HEADING) link(content, Markdown.stripInline(blocks.get(i).text), "#b" + i);
        renderBlocks(content, blocks, true);
        if (!t.related.isEmpty()) { heading("Related topics"); for (String related : t.related) topicCard(library.topic(related)); }
        heading("Sources and attribution"); for (Source s : t.sources) source(s);
    }
    private void source(Source source) {
        text(content, source.title, 19, true);
        paragraph(source.publisher + "\n" + source.edition() + "\n" + source.licence);
        TextView file = text(content, source.file, 13, false); file.setTextColor(muted);
        if (!source.url.isEmpty()) link(content, "Open official source ↗", source.url);
    }
    private void glossaryScreen() {
        title("Glossary", "Find a definition, then follow it into the guide.");
        EditText glossarySearch = searchField("Search terms…", "Search glossary terms and definitions");
        glossarySearch.setText(glossaryQuery);
        LinearLayout searchRow = horizontal(); searchRow.addView(glossarySearch, new LinearLayout.LayoutParams(0, dp(52), 1));
        searchRow.addView(iconButton("close", "Clear glossary search", () -> glossarySearch.setText("")), new LinearLayout.LayoutParams(dp(48), dp(52)));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, -2); searchParams.topMargin = dp(6); searchParams.bottomMargin = dp(14); content.addView(searchRow, searchParams);
        LinearLayout choices = horizontal(); choices.setPadding(0, 0, 0, dp(8)); content.addView(choices);
        categoryChip(choices, "All terms", "book", "", glossaryBrowseAll && glossaryCategory.isEmpty());
        int choiceCount = 1;
        for (Category category : glossaryIndex.categories()) {
            if (choiceCount++ % 2 == 0) { choices = horizontal(); choices.setPadding(0, 0, 0, dp(8)); content.addView(choices); }
            categoryChip(choices, shortCategory(category), category.icon, category.id, category.id.equals(glossaryCategory));
        }
        if (!glossaryCategory.isEmpty()) {
            TextView groupLabel = text(content, "TOPIC GROUP", 11, true); groupLabel.setTextColor(muted); groupLabel.setPadding(0, dp(18), 0, dp(6));
            List<String> groups = new ArrayList<>(); groups.add("All topic groups"); groups.addAll(glossaryIndex.groups(glossaryCategory));
            Spinner group = new Spinner(this); group.setBackground(box(surface, border)); group.setPadding(dp(10), 0, dp(10), 0);
            ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, groups) {
                @Override public View getView(int position, View convert, android.view.ViewGroup parent) {
                    TextView view = (TextView) super.getView(position, convert, parent); view.setTextColor(fg); view.setTextSize(14 * user.scale()); view.setCompoundDrawablesWithIntrinsicBounds(null, null, new GuideIcon("down", primary, dp(18)), null); view.setCompoundDrawablePadding(dp(8)); return view;
                }
                @Override public View getDropDownView(int position, View convert, android.view.ViewGroup parent) {
                    TextView view = (TextView) super.getDropDownView(position, convert, parent); view.setTextColor(fg); view.setBackgroundColor(surface); view.setPadding(dp(16), dp(16), dp(16), dp(16)); return view;
                }
            };
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); group.setAdapter(adapter);
            group.setContentDescription("Filter glossary by topic group"); group.setSelection(glossaryGroup.isEmpty() ? 0 : Math.max(0, groups.indexOf(glossaryGroup)));
            content.addView(group, new LinearLayout.LayoutParams(-1, dp(52)));
            group.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                public void onItemSelected(AdapterView<?> parent, View selected, int position, long id) {
                    String value = position == 0 ? "" : groups.get(position);
                    if (!value.equals(glossaryGroup)) { glossaryGroup = value; refreshGlossaryResults(); }
                }
                public void onNothingSelected(AdapterView<?> parent) { }
            });
        }
        glossaryResults = vertical(); content.addView(glossaryResults); refreshGlossaryResults();
        glossarySearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            public void onTextChanged(CharSequence value, int start, int before, int count) { glossaryQuery = value.toString(); refreshGlossaryResults(); }
            public void afterTextChanged(Editable value) { }
        });
        glossarySearch.setOnEditorActionListener((view, action, event) -> {
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) { hideKeyboard(); return true; } return false;
        });
    }
    private void categoryChip(LinearLayout parent, String label, String icon, String category, boolean selected) {
        TextView chip = makeText(label, 13, true); chip.setTextIsSelectable(false); chip.setMovementMethod(null);
        chip.setPadding(dp(13), dp(12), dp(13), dp(12)); chip.setMinHeight(dp(48)); chip.setGravity(Gravity.CENTER);
        chip.setTextColor(selected ? surface : primary); chip.setBackground(ripple(selected ? primary : surface, selected ? primary : border));
        chip.setCompoundDrawablesWithIntrinsicBounds(new GuideIcon(icon, selected ? surface : primary, dp(18)), null, null, null); chip.setCompoundDrawablePadding(dp(7));
        chip.setContentDescription(category.isEmpty() ? "All terms" : library.category(category).title);
        chip.setFocusable(true); chip.setSelected(selected); chip.setOnClickListener(view -> {
            glossaryCategory = category; glossaryGroup = ""; glossaryBrowseAll = true; hideKeyboard(); render();
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1); params.rightMargin = dp(4); params.leftMargin = dp(4); parent.addView(chip, params);
    }
    private String shortCategory(Category category) {
        if (category.id.equals("aa-program")) return "AA program";
        if (category.id.equals("customs")) return "Customs";
        return category.title;
    }
    private void refreshGlossaryResults() {
        if (glossaryResults == null) return;
        glossaryResults.removeAllViews();
        if (!glossaryBrowseAll && glossaryCategory.isEmpty() && glossaryQuery.trim().isEmpty()) {
            TextView label = text(glossaryResults, "Explore by category", 21, true); label.setPadding(0, dp(24), 0, dp(6));
            text(glossaryResults, library.bundle.glossary.size() + " terms linked to the subjects they explain.", 14, false).setTextColor(muted);
            for (Category category : glossaryIndex.categories()) {
                addCard(glossaryResults, category.title, category.description, glossaryIndex.count(category.id) + " linked terms", category.icon, () -> {
                    glossaryCategory = category.id; glossaryGroup = ""; glossaryBrowseAll = true; render();
                });
            }
            text(glossaryResults, "A term may appear in more than one category. Choose All terms for the complete A–Z list.", 13, false).setTextColor(muted);
            return;
        }
        List<GlossaryEntry> entries = glossaryIndex.entries(glossaryCategory, glossaryGroup, glossaryQuery);
        Category selected = library.category(glossaryCategory);
        TextView count = text(glossaryResults, entries.size() + (entries.size() == 1 ? " term" : " terms") + " · " + (selected == null ? "All categories" : selected.title), 13, true);
        count.setTextColor(muted); count.setPadding(0, dp(20), 0, dp(12)); count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (entries.isEmpty()) {
            text(glossaryResults, "No matching terms", 20, true);
            text(glossaryResults, "Try a shorter term or abbreviation, or choose another category or topic group.", 15, false).setTextColor(muted);
        }
        String letter = "";
        for (GlossaryEntry entry : entries) {
            String first = entry.term.isEmpty() ? "#" : entry.term.substring(0, 1).toUpperCase(Locale.ROOT);
            if (!letter.equals(first)) {
                letter = first; TextView heading = text(glossaryResults, letter, 20, true); heading.setTextColor(primary); heading.setPadding(0, dp(12), 0, dp(8));
                if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
            }
            glossary(glossaryResults, entry);
        }
    }
    private void glossary(GlossaryEntry entry) { glossary(content, entry); }
    private void glossary(LinearLayout parent, GlossaryEntry entry) {
        LinearLayout card = vertical(); card.setPadding(dp(16), dp(12), dp(16), dp(12)); card.setBackground(box(surface, border));
        TextView term = text(card, entry.term, 19, true); term.setTextColor(fg); if (Build.VERSION.SDK_INT >= 28) term.setAccessibilityHeading(true);
        if (!entry.abbr.isEmpty()) { TextView abbr = text(card, entry.abbr, 12, true); abbr.setTextColor(primary); abbr.setPadding(0, 0, 0, dp(7)); }
        text(card, entry.definition, 15, false);
        if (!entry.source.isEmpty()) text(card, entry.source, 12, false).setTextColor(muted);
        for (String id : entry.topics) {
            Topic topic = library.topic(id);
            if (topic != null) { TextView guide = link(card, topic.title, "topic:" + id); guide.setCompoundDrawablesWithIntrinsicBounds(new GuideIcon("book", primary, dp(18)), null, null, null); guide.setCompoundDrawablePadding(dp(9)); }
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.bottomMargin = dp(12); parent.addView(card, params);
    }
    private void searchResults() {
        title("Search the guide", results == null ? "Searching…" : "Results for “" + results.query + "”");
        if (results == null) return;
        if (results.terms.isEmpty()) { paragraph("Enter a topic, class number or term, such as s77g, fumigation or class 2.4.1."); return; }
        if (results.isEmpty()) { paragraph("No matches. Try fewer words or another abbreviation."); return; }
        for (SearchIndex.Hit hit : results.topics) card(hit.topic.title, hit.snippet, hit.sectionTitle == null ? hit.topic.group : "Section: " + hit.sectionTitle, "topic:" + hit.topic.id + "#b" + hit.blockIndex);
        if (!results.glossary.isEmpty()) { heading("Glossary matches"); for (GlossaryEntry e : results.glossary) glossary(e); }
    }
    private void about() {
        TextView eyebrow = text(content, "ABOUT THE APP", 11, true);
        eyebrow.setTextColor(primary); eyebrow.setLetterSpacing(0.12f);
        TextView title = text(content, "About this guide", 27, true);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        TextView introduction = text(content, "An independent Australian biosecurity reference by MatteoGelsomini.", 15, false);
        introduction.setTextColor(muted); introduction.setPadding(0, dp(2), 0, dp(20));

        LinearLayout identity = informationCard("Biosecurity Guide", "shield");
        TextView version = text(identity, "Version " + library.bundle.version + "  ·  Available offline", 13, true);
        version.setTextColor(primary);
        text(identity, library.bundle.topics.size() + " guides  ·  " + library.bundle.glossary.size()
            + " terms  ·  " + library.bundle.categories.size() + " categories", 14, false).setTextColor(muted);
        TextView edition = text(identity, "Content assembled " + library.bundle.snapshotDate, 12, false);
        edition.setTextColor(muted); edition.setPadding(0, dp(3), 0, dp(2));
        String build = library.bundle.commit.equals("development") ? "Development build" : "Build " + library.bundle.commit;
        TextView buildLabel = text(identity, build, 12, false);
        buildLabel.setTextColor(muted); buildLabel.setPadding(0, dp(3), 0, 0);

        heading("Licences & credits");
        TextView description = text(content, "Read the complete licence texts here. Everything is included for offline use.", 14, false);
        description.setTextColor(muted); description.setPadding(0, 0, 0, dp(16));
        for (LicenceNotices.Notice notice : LicenceNotices.all()) licenceCard(notice);

        LinearLayout privacy = informationCard("Offline and private", "shield");
        text(privacy, "No account, server, telemetry or background updates. Bookmarks and preferences stay on this device.", 14, false);
        text(privacy, "Install a newer version to update the guide. External source links open in your browser.", 14, false).setTextColor(muted);

        LinearLayout scope = informationCard("Sources and scope", "book");
        text(scope, "This is not an official government product. Some AA pages are scope overviews, not complete operational checklists.", 14, false);
        text(scope, "Source editions vary, including older customs manuals. The assembly date does not establish that every rule is current. Follow the applicable directions and approval conditions.", 14, false).setTextColor(muted);
        text(scope, "Original code: MIT. Original guide text: CC BY 4.0. Source documents retain their own licences and exclusions.", 13, false).setTextColor(muted);
        TextView sources = link(scope, "Browse source documents", "sources");
        sources.setCompoundDrawablesWithIntrinsicBounds(new GuideIcon("book", primary, dp(18)), null, null, null);
        sources.setCompoundDrawablePadding(dp(9));
    }
    private LinearLayout informationCard(String title, String icon) {
        LinearLayout card = vertical(); card.setPadding(dp(18), dp(17), dp(18), dp(16));
        card.setBackground(box(surface, border));
        LinearLayout heading = horizontal();
        ImageView image = iconView(icon, primary, 22);
        heading.addView(image, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView label = makeText(title, 18, true); label.setPadding(dp(10), 0, 0, 0);
        if (Build.VERSION.SDK_INT >= 28) label.setAccessibilityHeading(true);
        heading.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, -2);
        headingParams.bottomMargin = dp(8); card.addView(heading, headingParams);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(4); params.bottomMargin = dp(12); content.addView(card, params); return card;
    }
    private void licenceCard(LicenceNotices.Notice notice) {
        LinearLayout card = vertical(); card.setPadding(dp(16), dp(16), dp(16), dp(14));
        card.setBackground(box(surface, border));
        LinearLayout header = horizontal(); header.setMinimumHeight(dp(56));
        ImageView image = iconView(notice.icon, primary, 23); image.setPadding(dp(9), dp(9), dp(9), dp(9));
        image.setBackground(box(tint(), tint())); header.addView(image, new LinearLayout.LayoutParams(dp(43), dp(43)));
        LinearLayout labels = vertical(); labels.setPadding(dp(12), 0, dp(10), 0);
        TextView title = text(labels, notice.title, 17, true); title.setPadding(0, 0, 0, dp(5));
        TextView subtitle = text(labels, notice.description, 13, false); subtitle.setTextColor(muted); subtitle.setPadding(0, 0, 0, dp(6));
        TextView action = text(labels, "", 12, true); action.setTextColor(primary); action.setPadding(0, 0, 0, 0);
        header.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView arrow = iconView("down", primary, 18); header.addView(arrow, new LinearLayout.LayoutParams(dp(20), dp(20)));
        card.addView(header);
        LinearLayout body = vertical(); body.setVisibility(View.GONE); card.addView(body);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.bottomMargin = dp(12);
        content.addView(card, params);
        accessibleCardChildren(header); header.setFocusable(true); header.setClickable(true);
        header.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View view, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(view, info); info.setClassName(Button.class.getName());
            }
        });
        Runnable update = () -> {
            boolean expanded = expandedLicences.contains(notice.id);
            if (expanded && body.getChildCount() == 0) {
                TextView legal = new TextView(this); legal.setTextSize(14 * user.scale()); legal.setTextColor(fg);
                legal.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL)); legal.setLineSpacing(dp(3), 1.1f);
                legal.setPadding(0, dp(18), 0, dp(14)); legal.setTextIsSelectable(true);
                // Licence punctuation is literal; never interpret it as guide Markdown or auto-open links.
                try { legal.setText(notice.read()); }
                catch (IOException error) { legal.setText(R.string.licence_load_error); }
                legal.setContentDescription(notice.title + ". Full text. " + legal.getText());
                body.addView(legal);
                Button close = button("Close licence text", () -> {
                    expandedLicences.remove(notice.id); body.setVisibility(View.GONE);
                    updateLicenceHeader(header, arrow, action, notice, false);
                    scroll.post(() -> scroll.smoothScrollTo(0, card.getTop()));
                });
                body.addView(close, new LinearLayout.LayoutParams(-1, -2));
            }
            body.setVisibility(expanded ? View.VISIBLE : View.GONE);
            updateLicenceHeader(header, arrow, action, notice, expanded);
        };
        header.setOnClickListener(view -> {
            if (!expandedLicences.remove(notice.id)) expandedLicences.add(notice.id);
            update.run();
        });
        update.run();
        if (notice.id.equals(licenceToReveal)) {
            licenceToReveal = null; scroll.post(() -> scroll.scrollTo(0, card.getTop()));
        }
    }
    private void updateLicenceHeader(LinearLayout header, ImageView arrow, TextView action, LicenceNotices.Notice notice, boolean expanded) {
        action.setText(expanded ? "Hide full text" : "Read full text");
        arrow.setImageDrawable(new GuideIcon(expanded ? "up" : "down", primary, dp(18)));
        header.setContentDescription(notice.title + ". " + notice.description + ". " + (expanded ? "Expanded. Hide full text." : "Collapsed. Read full text."));
        if (Build.VERSION.SDK_INT >= 30) header.setStateDescription(expanded ? "Expanded" : "Collapsed");
    }
    private void renderBlocks(LinearLayout parent, List<Markdown.Block> blocks, boolean trackAnchors) {
        for (int i = 0; i < blocks.size(); i++) {
            Markdown.Block b = blocks.get(i);
            switch (b.kind) {
                case HEADING:
                    TextView h = text(parent, b.text, b.level == 2 ? 24 : 20, true); h.setPadding(0, dp(20), 0, dp(8)); if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
                    if (trackAnchors) anchors.put("b" + i, h); break;
                case PARAGRAPH: text(parent, b.text, 16, false); break;
                case LIST:
                    for (Markdown.Item item : b.items) {
                        text(parent, (item.number == null ? "• " : item.number + ". ") + item.text, 16, false);
                        for (Markdown.Item child : item.children) text(parent, (child.number == null ? "• " : child.number + ". ") + child.text, 16, false).setPadding(dp(22), dp(4), 0, dp(8));
                    }
                    break;
                case IMAGE:
                    illustration(parent, b); break;
                case TABLE:
                    HorizontalScrollView horizontal = new HorizontalScrollView(this); TableLayout table = new TableLayout(this); table.setBackground(box(surface, border));
                    for (int row = 0; row < b.rows.size(); row++) {
                        TableRow line = new TableRow(this);
                        for (String cell : b.rows.get(row)) {
                            TextView view = makeText(cell, 15, row == 0); view.setPadding(dp(12), dp(10), dp(12), dp(10)); view.setMaxWidth(dp(250)); view.setMinWidth(dp(120)); line.addView(view);
                        }
                        table.addView(line);
                    }
                    horizontal.addView(table); parent.addView(horizontal); break;
                case CALLOUT:
                    LinearLayout callout = vertical(); callout.setPadding(dp(14), dp(10), dp(14), dp(10)); callout.setBackground(box(surface, primary));
                    text(callout, b.label, 16, true); renderBlocks(callout, b.children, false); parent.addView(callout); break;
            }
        }
    }
    private void illustration(LinearLayout parent, Markdown.Block block) {
        MediaAsset asset = media == null ? null : media.find(block.target);
        if (asset == null) { text(parent, "Illustration unavailable: " + block.text, 14, false); return; }
        try (java.io.InputStream input = media.open(asset.id)) {
            android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
            int width = getResources().getDisplayMetrics().widthPixels;
            options.inSampleSize = 1;
            while (asset.width / options.inSampleSize > width * 2) options.inSampleSize *= 2;
            android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeStream(input, null, options);
            if (bitmap == null) throw new IOException("Invalid bundled image");
            LinearLayout figure = vertical(); figure.setPadding(0, dp(12), 0, dp(14));
            ImageView image = new ImageView(this); image.setImageBitmap(bitmap); image.setAdjustViewBounds(true);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER); image.setContentDescription(block.text);
            figure.addView(image, new LinearLayout.LayoutParams(-1, -2));
            text(figure, asset.caption, 13, false).setTextColor(muted);
            text(figure, asset.credit + " · " + asset.licence, 11, false).setTextColor(muted);
            figure.addView(button("View full-size illustration", () -> openIllustration(asset, block.text)));
            parent.addView(figure);
        } catch (IOException error) { text(parent, "The bundled illustration could not be loaded.", 14, false); }
    }
    private void openIllustration(MediaAsset asset, String alt) {
        try (java.io.InputStream input = media.open(asset.id)) {
            android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeStream(input);
            if (bitmap == null) throw new IOException("Invalid bundled image");
            ImageView image = new ImageView(this); image.setImageBitmap(bitmap); image.setContentDescription(alt);
            HorizontalScrollView horizontal = new HorizontalScrollView(this);
            horizontal.addView(image, new android.view.ViewGroup.LayoutParams(bitmap.getWidth(), bitmap.getHeight()));
            ScrollView vertical = new ScrollView(this); vertical.addView(horizontal);
            LinearLayout viewport = vertical();
            int imageHeight = Math.min(bitmap.getHeight(), Math.round(getResources().getDisplayMetrics().heightPixels * 0.4f));
            viewport.addView(vertical, new LinearLayout.LayoutParams(-1, imageHeight));
            illustrationDialog = new AlertDialog.Builder(this).setTitle(asset.title).setMessage("Swipe to inspect the full-size illustration.")
                .setView(viewport).setPositiveButton("Close", null).create();
            illustrationDialog.setOnDismissListener(dialog -> illustrationDialog = null); illustrationDialog.show();
        } catch (IOException error) { new AlertDialog.Builder(this).setMessage("The bundled illustration could not be loaded.").setPositiveButton("OK", null).show(); }
    }
    private void activate(String target) {
        if (target.startsWith("#")) { jump(target.substring(1)); return; }
        if (target.startsWith("https://") || target.startsWith("http://")) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(target))); }
            catch (ActivityNotFoundException e) { new AlertDialog.Builder(this).setMessage("No browser is available.\n" + target).setPositiveButton("OK", null).show(); }
        } else if (target.startsWith("topic:") || target.startsWith("category:") || target.startsWith("notice:") || Arrays.asList("sources", "about", "home", "glossary", "bookmarks", "quiz").contains(target)) navigate(target);
    }
    private void jump(String anchor) { View view = anchors.get(anchor); if (view != null) scroll.post(() -> scroll.scrollTo(0, view.getTop())); }
    private SpannableStringBuilder rich(String value) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        for (Markdown.Inline part : Markdown.inline(value)) {
            int start = out.length(); out.append(part.text); int end = out.length(); if (start == end) continue;
            if (part.bold || part.italic) out.setSpan(new StyleSpan(part.bold && part.italic ? Typeface.BOLD_ITALIC : part.bold ? Typeface.BOLD : Typeface.ITALIC), start, end, 0);
            if (part.code) out.setSpan(new TypefaceSpan("monospace"), start, end, 0);
            if (part.target != null) out.setSpan(new ClickableSpan() {
                @Override public void onClick(View widget) { activate(part.target); }
                @Override public void updateDrawState(TextPaint paint) { paint.setColor(primary); paint.setUnderlineText(true); }
            }, start, end, 0);
        }
        String normal = SearchIndex.normalize(out.toString());
        for (String term : highlights) for (int i = SearchIndex.findWord(normal, term, 0); i >= 0; i = SearchIndex.findWord(normal, term, i + 1)) out.setSpan(new BackgroundColorSpan(highlight), i, Math.min(out.length(), i + term.length()), 0);
        return out;
    }
    private TextView makeText(String value, int size, boolean bold) {
        TextView text = new TextView(this); text.setText(rich(value)); text.setTextSize(size * user.scale()); text.setTextColor(fg);
        text.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL)); text.setLineSpacing(dp(3), 1f);
        text.setPadding(0, dp(6), 0, dp(10)); text.setTextIsSelectable(true); text.setMovementMethod(LinkMovementMethod.getInstance()); return text;
    }
    private TextView text(LinearLayout parent, String value, int size, boolean bold) { TextView view = makeText(value, size, bold); parent.addView(view); return view; }
    private void title(String title, String subtitle) {
        TextView label = text(content, "OFFLINE REFERENCE / AUSTRALIA", 11, true); label.setTextColor(primary); label.setLetterSpacing(0.12f);
        TextView h = text(content, title, 28, true); if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
        TextView sub = text(content, subtitle, 16, false); sub.setTextColor(muted);
    }
    private void heading(String value) { TextView h = text(content, value, 23, true); h.setPadding(0, dp(20), 0, dp(8)); if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true); }
    private void paragraph(String value) { text(content, value, 16, false); }
    private TextView link(LinearLayout parent, String label, String target) {
        TextView view = text(parent, label, 15, false); view.setTextColor(primary); view.setTextIsSelectable(false);
        view.setMinHeight(dp(48)); view.setGravity(Gravity.CENTER_VERTICAL); view.setOnClickListener(v -> activate(target)); view.setFocusable(true);
        view.setContentDescription(label); return view;
    }
    private void topicCard(Topic topic) { if (topic != null) card(topic.title, topic.summary, topic.group, "topic:" + topic.id, "book"); }
    private void card(String title, String summary, String detail, String target) { card(title, summary, detail, target, "book"); }
    private void card(String title, String summary, String detail, String target, String icon) { addCard(content, title, summary, detail, icon, () -> activate(target)); }
    private void addCard(LinearLayout parent, String title, String summary, String detail, String icon, Runnable action) {
        LinearLayout card = vertical(); card.setPadding(dp(16), dp(16), dp(16), dp(14)); card.setBackground(ripple(surface, border));
        LinearLayout top = horizontal();
        ImageView image = iconView(icon, primary, 24); image.setPadding(dp(9), dp(9), dp(9), dp(9)); image.setBackground(box(tint(), tint()));
        top.addView(image, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView heading = makeText(title, 18, true); heading.setPadding(dp(12), 0, dp(8), 0); top.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(iconView("arrow", muted, 17), new LinearLayout.LayoutParams(dp(20), dp(20))); card.addView(top);
        TextView description = text(card, summary, 14, false); description.setTextColor(muted); description.setPadding(0, dp(12), 0, dp(8));
        if (!detail.isEmpty()) { TextView metadata = text(card, detail, 12, true); metadata.setTextColor(primary); metadata.setPadding(0, dp(3), 0, 0); }
        // One card is one action, including its full accessible label.
        accessibleCardChildren(card); card.setContentDescription(title + ". " + summary + ". " + detail); card.setFocusable(true); card.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.bottomMargin = dp(12); parent.addView(card, params);
    }
    private void accessibleCardChildren(android.view.ViewGroup parent) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i); child.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); child.setFocusable(false); child.setClickable(false);
            if (child instanceof TextView) { ((TextView) child).setTextIsSelectable(false); ((TextView) child).setMovementMethod(null); }
            if (child instanceof android.view.ViewGroup) accessibleCardChildren((android.view.ViewGroup) child);
        }
    }
    private EditText searchField(String hint, String description) {
        EditText field = new EditText(this); field.setSingleLine(); field.setTextSize(15 * user.scale()); field.setTextColor(fg); field.setHintTextColor(muted);
        field.setHint(hint); field.setContentDescription(description); field.setInputType(InputType.TYPE_CLASS_TEXT); field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        field.setPadding(dp(14), dp(10), dp(14), dp(10)); field.setBackground(box(surface, border));
        field.setCompoundDrawablesWithIntrinsicBounds(new GuideIcon("search", muted, dp(20)), null, null, null); field.setCompoundDrawablePadding(dp(10)); return field;
    }
    private ImageView iconView(String name, int color, int size) {
        ImageView icon = new ImageView(this); icon.setImageDrawable(new GuideIcon(name, color, dp(size))); icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return icon;
    }
    private ImageButton iconButton(String icon, String label, Runnable action) {
        ImageButton button = new ImageButton(this); button.setImageDrawable(new GuideIcon(icon, primary, dp(22))); button.setContentDescription(label);
        button.setPadding(dp(12), dp(12), dp(12), dp(12)); button.setBackground(ripple(bg, bg)); button.setOnClickListener(view -> action.run()); return button;
    }
    private void navItem(LinearLayout parent, String key, String label, String icon, Runnable action) {
        TextView item = new TextView(this); item.setText(label); item.setTextSize(11); item.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); item.setGravity(Gravity.CENTER);
        item.setPadding(dp(4), dp(7), dp(4), dp(5)); item.setCompoundDrawablePadding(dp(4)); item.setTag(icon); item.setContentDescription(label); item.setFocusable(true); item.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(62), 1); params.leftMargin = dp(3); params.rightMargin = dp(3); parent.addView(item, params); navigation.put(key, item);
    }
    private void updateNavigation() {
        globalSearchBar.setVisibility(route.equals("glossary") || route.equals("quiz") || route.equals("about") || route.startsWith("notice:") ? View.GONE : View.VISIBLE);
        String selected = route.equals("bookmarks") || route.equals("glossary") || route.equals("quiz") ? route : route.equals("about") || route.equals("sources") || route.startsWith("notice:") ? "more" : "home";
        for (Map.Entry<String, TextView> entry : navigation.entrySet()) {
            boolean active = selected.equals(entry.getKey()); TextView item = entry.getValue(); int ink = active ? primary : muted;
            item.setTextColor(ink); item.setSelected(active); item.setBackground(ripple(active ? tint() : surface, active ? tint() : surface));
            item.setCompoundDrawablesWithIntrinsicBounds(null, new GuideIcon((String) item.getTag(), ink, dp(22)), null, null);
        }
        backButton.setEnabled(!history.isEmpty() || !route.equals("home")); backButton.setAlpha(backButton.isEnabled() ? 1 : 0.3f);
    }
    private int tint() { return color(dark ? "#243e34" : "#e7f2ec"); }
    private RippleDrawable ripple(int fill, int stroke) { return new RippleDrawable(ColorStateList.valueOf(tint()), box(fill, stroke), null); }
    private Button button(String label, Runnable action) {
        Button button = new Button(this); button.setText(label); button.setAllCaps(false); button.setTextSize(14); button.setTextColor(primary); button.setBackgroundTintList(ColorStateList.valueOf(surface)); button.setOnClickListener(v -> action.run()); return button;
    }
    private LinearLayout vertical() { LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); return layout; }
    private LinearLayout horizontal() { LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.HORIZONTAL); layout.setGravity(Gravity.CENTER_VERTICAL); layout.setBaselineAligned(false); return layout; }
    private GradientDrawable box(int fill, int stroke) { GradientDrawable drawable = new GradientDrawable(); drawable.setColor(fill); drawable.setCornerRadius(dp(12)); drawable.setStroke(dp(1), stroke); return drawable; }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private static int color(String value) { return android.graphics.Color.parseColor(value); }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state); state.putString("route", route); state.putString("query", search.getText().toString());
        state.putString("lastQuery", lastQuery);
        state.putString("glossaryCategory", glossaryCategory); state.putString("glossaryGroup", glossaryGroup); state.putString("glossaryQuery", glossaryQuery); state.putBoolean("glossaryBrowseAll", glossaryBrowseAll);
        state.putStringArrayList("history", new ArrayList<>(history)); state.putInt("scroll", scroll.getScrollY());
        state.putStringArrayList("expandedLicences", new ArrayList<>(expandedLicences));
        if (quiz != null) state.putBundle("quiz", quiz.save()); else if (restoredQuiz != null) state.putBundle("quiz", restoredQuiz);
    }
    @Override protected void onDestroy() {
        destroyed = true; cancelSearch(); background.shutdownNow(); main.removeCallbacksAndMessages(null);
        if (illustrationDialog != null) illustrationDialog.dismiss();
        super.onDestroy();
    }
}
