package com.mg.biosecurityguide.android;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
    private UserStore user;
    private LinearLayout root, content;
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

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        user = new UserStore(getFilesDir().toPath().resolve("user.json"));
        if (state != null) {
            lastQuery = state.getString("lastQuery", "");
            route = state.getString("route", "home"); restoreQuery = state.getString("query", ""); restoreScroll = state.getInt("scroll");
            ArrayList<String> stack = state.getStringArrayList("history"); if (stack != null) history.addAll(stack);
        }
        buildChrome(); text(content, "Loading the offline guide…", 18, false);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        background.execute(() -> {
            try {
                Library loaded = Library.load(); SearchIndex loadedIndex = new SearchIndex(loaded);
                SearchIndex.Results restoredResults = lastQuery.isEmpty() ? null : loadedIndex.search(lastQuery);
                main.post(() -> {
                    if (destroyed) return;
                    library = loaded; index = loadedIndex; results = restoredResults;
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
        bg = color(dark ? "#0f1412" : "#f6f4ee"); fg = color(dark ? "#e4e9e6" : "#1a1e1c");
        surface = color(dark ? "#171c1a" : "#ffffff"); muted = color(dark ? "#a5afaa" : "#545c58");
        primary = color(dark ? "#86d5c0" : "#0f5c4d"); border = color(dark ? "#323a37" : "#dad6cc"); highlight = color(dark ? "#6b5200" : "#ffe08a");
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
        LinearLayout titlebar = horizontal(); titlebar.setPadding(dp(8), dp(6), dp(12), 0);
        Button back = button("‹ Back", this::goBack); titlebar.addView(back);
        TextView name = text(titlebar, "Biosecurity Guide", 20, true); name.setTextColor(primary); root.addView(titlebar);
        LinearLayout searchbar = horizontal(); searchbar.setPadding(dp(12), dp(4), dp(12), dp(8));
        search = new EditText(this); search.setSingleLine(); search.setTextSize(16); search.setTextColor(fg); search.setHintTextColor(muted);
        search.setHint("Search topics, AA classes, terms…"); search.setContentDescription("Search the offline guide");
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT); search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(dp(14), dp(10), dp(14), dp(10)); search.setBackground(box(surface, border));
        searchbar.addView(search, new LinearLayout.LayoutParams(0, dp(50), 1));
        Button clear = button("×", () -> search.setText("")); clear.setContentDescription("Clear search"); searchbar.addView(clear, new LinearLayout.LayoutParams(dp(48), dp(50))); root.addView(searchbar);
        scroll = new ScrollView(this); scroll.setFillViewport(true); content = vertical(); content.setPadding(dp(20), dp(18), dp(20), dp(32)); scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout nav = horizontal();
        nav.addView(button("Home", () -> navigate("home")), new LinearLayout.LayoutParams(0, dp(54), 1));
        nav.addView(button("Saved", () -> navigate("bookmarks")), new LinearLayout.LayoutParams(0, dp(54), 1));
        nav.addView(button("Glossary", () -> navigate("glossary")), new LinearLayout.LayoutParams(0, dp(54), 1));
        nav.addView(button("More", this::more), new LinearLayout.LayoutParams(0, dp(54), 1)); root.addView(nav);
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
        cancelSearch(); if (!destination.equals(route)) history.push(route); route = destination;
        if (route.startsWith("topic:")) user.addRecent(route.substring(6).split("#")[0]);
        else if (!route.equals("search")) highlights = Collections.emptyList();
        editingSearch = true; search.setText(""); editingSearch = false; hideKeyboard(); render();
    }
    private void goBack() {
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
        search.clearFocus();
    }
    private void render() {
        if (library == null) return;
        content.removeAllViews(); anchors.clear(); scroll.scrollTo(0, 0);
        if (route.equals("home")) home();
        else if (route.startsWith("category:")) category(route.substring(9));
        else if (route.startsWith("topic:")) topic(route.substring(6).split("#")[0]);
        else if (route.equals("search")) searchResults();
        else if (route.equals("bookmarks")) {
            title("Saved for later", "Your bookmarks are kept on this device.");
            if (user.bookmarks.isEmpty()) paragraph("No bookmarks yet. Open a topic and choose Save topic.");
            for (String id : user.bookmarks) topicCard(library.topic(id));
        } else if (route.equals("glossary")) {
            title("Glossary", library.bundle.glossary.size() + " terms and abbreviations. Use search to find a term.");
            for (GlossaryEntry e : library.bundle.glossary) glossary(e);
        } else if (route.equals("sources")) {
            title("Source documents", "Editions cited by this guide. External links open in your browser.");
            for (Map.Entry<Source, List<Topic>> entry : library.sources().entrySet()) {
                source(entry.getKey());
                for (Topic t : entry.getValue()) link(content, t.title, "topic:" + t.id);
            }
        } else if (route.startsWith("notice:")) {
            title(route.substring(7), "Bundled licence notice");
            try { text(content, Library.notice(route.substring(7)), 15, false).setTextIsSelectable(true); }
            catch (IOException e) { paragraph("Notice could not be loaded."); }
        } else about();
        if (user.error() != null) paragraph(user.error());
        if (route.contains("#")) jump(route.substring(route.indexOf('#') + 1));
    }
    private void home() {
        title("Know what moves with your goods.", "A practical reference for Australian biosecurity, approved arrangements and customs storage.");
        paragraph("Search an issue, class number or abbreviation above. The entire guide is available offline."); heading("Browse the guide");
        for (Category c : library.bundle.categories) card(c.title, c.description, library.topicsIn(c.id).size() + " topics", "category:" + c.id);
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
    private void glossary(GlossaryEntry e) {
        text(content, e.term + (e.abbr.isEmpty() ? "" : " (" + e.abbr + ")"), 19, true);
        paragraph(e.definition); TextView source = text(content, e.source, 13, false); source.setTextColor(muted);
        for (String id : e.topics) { Topic t = library.topic(id); if (t != null) link(content, t.title, "topic:" + id); }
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
        title("About this guide", "An independent, offline reference by MatteoGelsomini.");
        paragraph("Version " + library.bundle.version + " · Content assembled " + library.bundle.snapshotDate + "\nBuild " + library.bundle.commit);
        paragraph(library.bundle.topics.size() + " topics · " + library.bundle.glossary.size() + " glossary entries · " + library.bundle.categories.size() + " categories.");
        heading("Scope and source editions");
        paragraph("This is not an official government product. Some AA pages are scope overviews, not complete operational checklists. Source editions vary, including older customs manuals. The assembly date does not establish that every rule is current. Follow the applicable directions and approval conditions.");
        link(content, "All source documents", "sources"); heading("Offline and private");
        paragraph("No account, server, telemetry or background updates. External source links open in your browser. Install a newer version to update the guide; bookmarks and preferences stay local.");
        heading("Licences"); paragraph("Original code: MIT. Original guide text: CC BY 4.0. Source documents retain their own licences and exclusions.");
        for (String file : Arrays.asList("LICENSE.txt", "CONTENT-LICENSE.txt", "THIRD_PARTY_NOTICES.txt", "APACHE-2.0.txt")) link(content, file, "notice:" + file);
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
    private void activate(String target) {
        if (target.startsWith("#")) { jump(target.substring(1)); return; }
        if (target.startsWith("https://") || target.startsWith("http://")) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(target))); }
            catch (ActivityNotFoundException e) { new AlertDialog.Builder(this).setMessage("No browser is available.\n" + target).setPositiveButton("OK", null).show(); }
        } else if (target.startsWith("topic:") || target.startsWith("category:") || target.startsWith("notice:") || Arrays.asList("sources", "about", "home", "glossary", "bookmarks").contains(target)) navigate(target);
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
        TextView label = text(content, "OFFLINE REFERENCE / AUSTRALIA", 11, true); label.setTextColor(primary);
        TextView h = text(content, title, 29, true); if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
        TextView sub = text(content, subtitle, 16, false); sub.setTextColor(muted);
    }
    private void heading(String value) { TextView h = text(content, value, 23, true); h.setPadding(0, dp(20), 0, dp(8)); if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true); }
    private void paragraph(String value) { text(content, value, 16, false); }
    private void link(LinearLayout parent, String label, String target) {
        TextView view = text(parent, label, 15, false); view.setTextColor(primary); view.setTextIsSelectable(false);
        view.setMinHeight(dp(48)); view.setGravity(Gravity.CENTER_VERTICAL); view.setOnClickListener(v -> activate(target)); view.setFocusable(true);
        view.setContentDescription(label);
    }
    private void topicCard(Topic topic) { if (topic != null) card(topic.title, topic.summary, topic.group, "topic:" + topic.id); }
    private void card(String title, String summary, String detail, String target) {
        LinearLayout card = vertical(); card.setPadding(dp(16), dp(10), dp(16), dp(10)); card.setBackground(box(surface, border));
        TextView heading = text(card, title, 18, true); heading.setTextColor(primary); text(card, summary, 15, false);
        if (!detail.isEmpty()) text(card, detail, 12, false).setTextColor(muted);
        // The entire card is one accessible action; child text does not intercept taps.
        for (int i = 0; i < card.getChildCount(); i++) { TextView child = (TextView) card.getChildAt(i); child.setTextIsSelectable(false); child.setMovementMethod(null); child.setFocusable(false); child.setClickable(false); child.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); }
        card.setContentDescription(title + ". " + summary + ". " + detail); card.setFocusable(true); card.setOnClickListener(v -> activate(target));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.bottomMargin = dp(12); content.addView(card, params);
    }
    private Button button(String label, Runnable action) {
        Button button = new Button(this); button.setText(label); button.setAllCaps(false); button.setTextSize(14); button.setTextColor(primary); button.setBackgroundTintList(ColorStateList.valueOf(surface)); button.setOnClickListener(v -> action.run()); return button;
    }
    private LinearLayout vertical() { LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); return layout; }
    private LinearLayout horizontal() { LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.HORIZONTAL); layout.setGravity(Gravity.CENTER_VERTICAL); return layout; }
    private GradientDrawable box(int fill, int stroke) { GradientDrawable drawable = new GradientDrawable(); drawable.setColor(fill); drawable.setCornerRadius(dp(12)); drawable.setStroke(dp(1), stroke); return drawable; }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private static int color(String value) { return android.graphics.Color.parseColor(value); }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state); state.putString("route", route); state.putString("query", search.getText().toString());
        state.putString("lastQuery", lastQuery);
        state.putStringArrayList("history", new ArrayList<>(history)); state.putInt("scroll", scroll.getScrollY());
    }
    @Override protected void onDestroy() { destroyed = true; cancelSearch(); background.shutdownNow(); main.removeCallbacksAndMessages(null); super.onDestroy(); }
}
