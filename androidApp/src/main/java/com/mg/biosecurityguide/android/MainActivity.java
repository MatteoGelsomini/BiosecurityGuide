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
    private boolean dark, compact, editingSearch, destroyed;
    private Skin skin;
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
    private String draftAccent, draftBackground;


    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        user = new UserStore(getFilesDir().toPath().resolve("user.json"));
        if (state != null) {
            draftAccent = state.getString("draftAccent"); draftBackground = state.getString("draftBackground");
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
        skin = new Skin(this, dark, user.colours(dark));
        bg = skin.bg; fg = skin.fg; surface = skin.surface; muted = skin.muted; primary = skin.primary; border = skin.border; highlight = skin.highlight;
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
        // The three-button bar otherwise gets a system scrim that does not match the page.
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        root.requestApplyInsets();
        android.content.res.Configuration config = getResources().getConfiguration();
        // A phone on its side has little height: the search field joins the title row instead of taking its own.
        compact = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE && config.screenHeightDp < 480;
        LinearLayout titlebar = horizontal(); titlebar.setPadding(dp(8), dp(compact ? 4 : 8), dp(compact ? 8 : 20), dp(compact ? 4 : 6));
        backButton = iconButton("back", "Go back", this::goBack); titlebar.addView(backButton, new LinearLayout.LayoutParams(dp(44), dp(48)));
        ImageView brand = new ImageView(this); brand.setImageDrawable(skin.mark(34)); brand.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        titlebar.addView(brand, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView name = text(titlebar, "Biosecurity Guide AU", 18, true); name.setTextColor(fg); name.setPadding(dp(12), 0, 0, 0);
        name.setTextIsSelectable(false); name.setMovementMethod(null);
        name.setLayoutParams(new LinearLayout.LayoutParams(compact ? -2 : 0, -2, compact ? 0 : 1)); root.addView(titlebar);
        // In the compact row the search field needs the width more than the name does; the mark still identifies the app.
        if (compact) { name.setTextSize(16); if (config.screenWidthDp < 640) name.setVisibility(View.GONE); }
        LinearLayout searchbar = horizontal(); globalSearchBar = searchbar; searchbar.setPadding(dp(16), dp(compact ? 0 : 4), dp(compact ? 4 : 16), dp(compact ? 0 : 10));
        search = searchField("Search the guide…", "Search the offline guide");
        searchbar.addView(searchBox(search, "Clear search"), new LinearLayout.LayoutParams(0, dp(compact ? 46 : 52), 1));
        if (compact) titlebar.addView(searchbar, new LinearLayout.LayoutParams(0, -2, 1)); else root.addView(searchbar);
        scroll = new ScrollView(this); scroll.setFillViewport(true); content = vertical(); content.setPadding(dp(20), dp(16), dp(20), dp(28)); scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        View divider = new View(this); divider.setBackgroundColor(border); root.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        LinearLayout nav = horizontal(); nav.setPadding(dp(8), dp(compact ? 2 : 6), dp(8), dp(compact ? 2 : 4)); nav.setBackgroundColor(bg); navigation.clear();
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
        String[] icons = {"settings", "info", "book", "close"};
        android.graphics.drawable.Drawable[] leading = new android.graphics.drawable.Drawable[icons.length];
        for (int i = 0; i < icons.length; i++) leading[i] = new GuideIcon(icons[i], primary, dp(22));
        menu("More", new String[]{"Settings", "About & licences", "Source documents", "Clear recent history"}, -1, leading, which -> {
            if (which == 0) navigate("settings");
            if (which == 1) navigate("about");
            if (which == 2) navigate("sources");
            if (which == 3) {
                user.clearRecents(); render();
                android.widget.Toast.makeText(this, "Recent history cleared", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }
    private AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
    }
    /** Shows a dialog on the application's own surface, with its actions in the application's colour. */
    private AlertDialog present(AlertDialog dialog) {
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(skin.shape(surface, border, 24), dp(20)));
        for (int which : new int[]{DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE}) {
            Button action = dialog.getButton(which); if (action != null) { action.setTextColor(primary); action.setAllCaps(false); }
        }
        return dialog;
    }
    /** A list of choices in the application's own style; {@code selected} is -1 for a plain menu. */
    private void menu(String title, String[] labels, int selected, java.util.function.IntConsumer pick) {
        menu(title, labels, selected, (android.graphics.drawable.Drawable[]) null, pick);
    }
    /** A list of choices that each show a colour. */
    private void menu(String title, String[] labels, int selected, String[] colours, java.util.function.IntConsumer pick) {
        android.graphics.drawable.Drawable[] dots = new android.graphics.drawable.Drawable[colours.length];
        for (int i = 0; i < dots.length; i++) {
            GradientDrawable dot = skin.shape(Skin.color(colours[i]), skin.control, Skin.PILL); dot.setSize(dp(24), dp(24)); dots[i] = dot;
        }
        menu(title, labels, selected, dots, pick);
    }
    /** {@code leading} is what each row shows before its label, or null for text alone. */
    private void menu(String title, String[] labels, int selected, android.graphics.drawable.Drawable[] leading, java.util.function.IntConsumer pick) {
        LinearLayout list = vertical(); list.setPadding(dp(8), dp(18), dp(8), dp(10));
        TextView heading = makeText(title, 19, true); heading.setTextIsSelectable(false); heading.setMovementMethod(null);
        heading.setPadding(dp(16), 0, dp(16), dp(10)); if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true); list.addView(heading);
        ScrollView scroller = new ScrollView(this); scroller.addView(list);
        AlertDialog dialog = dialog().setView(scroller).create();
        for (int i = 0; i < labels.length; i++) {
            final int index = i; boolean current = i == selected;
            TextView row = makeText(labels[i], 16, current); row.setTextIsSelectable(false); row.setMovementMethod(null);
            row.setMinHeight(dp(52)); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(16), dp(8), dp(16), dp(8)); row.setFocusable(true);
            row.setBackground(skin.pressable(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT, Skin.CONTROL));
            if (leading != null) row.setCompoundDrawablePadding(dp(14));
            if (current) row.setTextColor(primary);
            row.setCompoundDrawablesRelativeWithIntrinsicBounds(leading == null ? null : leading[i], null, current ? new GuideIcon("check", primary, dp(20)) : null, null);
            if (selected >= 0) row.setContentDescription(labels[i] + (current ? ", selected" : ""));
            row.setOnClickListener(view -> { dialog.dismiss(); pick.accept(index); });
            list.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        present(dialog);
    }
    private void settings() {
        title("APPEARANCE & READING", "Settings", "Preferences are saved on this device.");
        LinearLayout appearance = informationCard("Appearance", "settings");
        String[] modes = {"System", "Light", "Dark"};
        setting(appearance, "Theme mode", user.theme, () ->
            menu("Theme mode", modes, Arrays.asList(modes).indexOf(user.theme), which -> {
                user.setTheme(modes[which]); refreshAppearance();
            }));
        List<String> palettes = new ArrayList<>(AppPalette.PRESETS);
        palettes.add(AppPalette.CUSTOM);
        // Each palette is listed with the colour that stands for it, as the swatches are.
        String[] emblems = new String[palettes.size()];
        for (int i = 0; i < emblems.length; i++) emblems[i] = AppPalette.emblem(palettes.get(i), user.customAccent);
        setting(appearance, "Colour palette", user.palette, () ->
            menu("Colour palette", palettes.toArray(new String[0]), palettes.indexOf(user.palette), emblems, which -> {
                String palette = palettes.get(which);
                if (AppPalette.CUSTOM.equals(palette)) {
                    draftAccent = user.customAccent; draftBackground = user.customBackground;
                    navigate("custom-colours");
                } else { user.setPalette(palette); refreshAppearance(); }
            }));
        LinearLayout reading = informationCard("Reading", "book");
        String[] sizes = {"Default", "Large", "Larger"};
        setting(reading, "Text size", user.textSize, () ->
            menu("Text size", sizes, Arrays.asList(sizes).indexOf(user.textSize), which -> {
                user.setTextSize(sizes[which]); refreshAppearance();
            }));
    }

    private void setting(LinearLayout parent, String label, String value, Runnable choose) {
        Button row = skin.pill(label + " · " + value, false, choose);
        row.setTextSize(15 * user.scale()); row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        row.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, new GuideIcon("chevron", primary, dp(18)), null);
        parent.addView(row);
    }

    private void refreshAppearance() {
        int y = scroll.getScrollY(); restoreQuery = search.getText().toString();
        buildChrome(); render(); scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void customColours() {
        title("COLOUR PALETTE", "Custom colours", "Choose a swatch or enter a six-digit hex colour, for example #245C83.");
        LinearLayout editor = informationCard("Colours", "layers");
        EditText accent = colourField(editor, "Accent colour", draftAccent == null ? user.customAccent : draftAccent, AppPalette.ACCENT_SWATCHES);
        EditText background = colourField(editor, "Background colour", draftBackground == null ? user.customBackground : draftBackground, AppPalette.BACKGROUND_SWATCHES);
        background.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        LinearLayout preview = vertical(); preview.setPadding(dp(18), dp(15), dp(18), dp(15)); editor.addView(preview);
        TextView sample = text(preview, "Guide preview", 18, true);
        TextView sampleLink = text(preview, "Related guides", 15, true);
        TextView hint = text(editor, "", 13, false); hint.setTextColor(muted);
        hint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Button apply = skin.pill("Apply colours", true, () -> {
            user.setCustomColours(draftAccent, draftBackground); hideKeyboard(); goBack(); refreshAppearance();
        });
        editor.addView(apply);
        editor.addView(skin.pill("Cancel", false, () -> { hideKeyboard(); goBack(); }));
        Runnable update = () -> {
            draftAccent = accent.getText().toString(); draftBackground = background.getText().toString();
            boolean accentValid = AppPalette.isHexColour(draftAccent);
            boolean backgroundValid = AppPalette.isHexColour(draftBackground);
            boolean valid = accentValid && backgroundValid;
            apply.setEnabled(valid); apply.setAlpha(valid ? 1f : 0.5f);
            hint.setVisibility(valid ? View.GONE : View.VISIBLE);
            hint.setText(valid ? "" : (accentValid ? "Background colour" : "Accent colour") + " needs six hexadecimal digits.");
            preview.setVisibility(valid ? View.VISIBLE : View.GONE);
            if (valid) {
                AppPalette colours = AppPalette.resolve(AppPalette.CUSTOM, draftAccent, draftBackground, dark);
                preview.setBackground(box(colours.background, colours.control));
                sample.setTextColor(colours.foreground); sampleLink.setTextColor(colours.accent);
            }
        };
        TextWatcher watcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { update.run(); }
            public void afterTextChanged(Editable s) { }
        };
        accent.addTextChangedListener(watcher); background.addTextChangedListener(watcher); update.run();
    }

    private EditText colourField(LinearLayout parent, String label, String value, List<String[]> swatches) {
        String[] names = new String[swatches.size()], colours = new String[swatches.size()];
        for (int i = 0; i < names.length; i++) { names[i] = swatches.get(i)[0]; colours[i] = swatches.get(i)[1]; }
        TextView caption = text(parent, label, 15, true);
        EditText field = new EditText(this); field.setId(View.generateViewId()); caption.setLabelFor(field.getId());
        field.setSingleLine(true); field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        field.setTextSize(16 * user.scale()); field.setTextColor(fg); field.setHintTextColor(muted);
        field.setText(value); field.setSelectAllOnFocus(true); field.setMinHeight(dp(48));
        field.setPadding(dp(14), dp(8), dp(14), dp(8)); field.setBackground(skin.shape(surface, skin.control, Skin.CONTROL));
        parent.addView(field, new LinearLayout.LayoutParams(-1, -2));
        String pickerTitle = "Choose " + label.toLowerCase(Locale.ROOT);
        Button picker = skin.pill(pickerTitle, false, () -> {
            hideKeyboard();
            String current = field.getText().toString();
            int selected = AppPalette.isHexColour(current) ? Arrays.asList(colours).indexOf(AppPalette.canonicalHex(current)) : -1;
            menu(pickerTitle, names, selected, colours, index -> field.setText(colours[index]));
        });
        picker.setTextSize(15 * user.scale()); parent.addView(picker);
        return field;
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
        else if (route.equals("settings")) settings();
        else if (route.equals("custom-colours")) customColours();
        else if (route.startsWith("category:")) category(route.substring(9));
        else if (route.startsWith("topic:")) topic(route.substring(6).split("#")[0]);
        else if (route.equals("search")) searchResults();
        else if (route.equals("bookmarks")) {
            title("YOUR LIBRARY", "Saved guides", "Saved guides stay on this device, ready when you need them.");
            if (user.bookmarks.isEmpty()) {
                LinearLayout empty = informationCard("No saved guides yet", "bookmark");
                text(empty, "Open a guide and choose Save guide to keep it here.", 14, false).setTextColor(muted);
            }
            for (String id : user.bookmarks) topicCard(library.topic(id));
        } else if (route.equals("glossary")) {
            glossaryScreen();
        } else if (route.equals("quiz")) {
            content.addView(quiz.view(skin));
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
        // Kept short so the first categories are visible without scrolling; the wording matches the desktop banner.
        LinearLayout hero = vertical(); hero.setPadding(dp(20), dp(14), dp(20), dp(16)); hero.setBackground(skin.hero());
        TextView eyebrow = text(hero, "AUSTRALIA · OFFLINE REFERENCE", 11, true); eyebrow.setTextColor(0xfff3c98b); eyebrow.setLetterSpacing(0.12f);
        TextView welcome = text(hero, "Your offline field guide", 22, true); welcome.setPadding(0, dp(2), 0, dp(4)); welcome.setTextColor(0xffffffff);
        if (Build.VERSION.SDK_INT >= 28) welcome.setAccessibilityHeading(true);
        TextView summary = text(hero, "Find the guidance you need for the goods you move.", 14, false); summary.setTextColor(0xe6ffffff);
        content.addView(hero, new LinearLayout.LayoutParams(-1, -2));
        heading("Browse by category");
        TextView stats = text(content, library.bundle.categories.size() + " categories  ·  " + library.bundle.topics.size() + " guides  ·  " + library.bundle.glossary.size() + " terms", 13, false);
        stats.setTextColor(muted); stats.setPadding(0, 0, 0, dp(10));
        for (Category c : library.bundle.categories) card(c.title, c.description, library.topicsIn(c.id).size() + " guides", "category:" + c.id, c.icon);
        if (!user.recents.isEmpty()) { heading("Recently viewed"); for (String id : user.recents) topicCard(library.topic(id)); }
        TextView edition = text(content, "Guide content assembled " + library.bundle.snapshotDate + "  ·  Version " + library.bundle.version + ". Install a newer version to update the guide.", 13, false);
        edition.setTextColor(muted); edition.setPadding(0, dp(12), 0, dp(4));
        text(content, "Independent reference. Check the applicable directions and source edition before acting.", 13, false).setTextColor(muted);
    }
    private void category(String id) {
        Category c = library.category(id); if (c == null) { title("GUIDE", "Category not found", "Return to the guide."); return; }
        int guides = library.topicsIn(id).size();
        title("GUIDE LIBRARY · " + guides + (guides == 1 ? " GUIDE" : " GUIDES"), c.title, c.description); String group = null;
        for (Topic topic : library.topicsIn(id)) {
            if (!topic.group.equals(group)) {
                group = topic.group;
                heading(group);
            }
            topicCard(topic, false);
        }
    }
    private void topic(String id) {
        Topic t = library.topic(id); if (t == null) { title("GUIDE", "Guide not found", "This guide is not in this edition."); return; }
        Category c = library.category(t.category);
        title((c == null ? "" : c.title + " · ").toUpperCase(Locale.ROOT) + t.group.toUpperCase(Locale.ROOT), t.title, t.summary);
        if (c != null) link(content, c.title, "category:" + c.id);
        Button bookmark = button(user.isBookmarked(id) ? "Remove from saved" : "Save guide", () -> { user.toggleBookmark(id); int y = scroll.getScrollY(); render(); scroll.post(() -> scroll.scrollTo(0, y)); }); content.addView(bookmark);
        List<Markdown.Block> blocks = Markdown.parse(t.body);
        LinearLayout contents = vertical(); contents.setPadding(dp(18), dp(12), dp(18), dp(6)); contents.setBackground(box(surface, border));
        TextView contentsLabel = text(contents, "ON THIS PAGE", 11, true); contentsLabel.setTextColor(primary); contentsLabel.setLetterSpacing(0.12f);
        contentsLabel.setTextIsSelectable(false); if (Build.VERSION.SDK_INT >= 28) contentsLabel.setAccessibilityHeading(true);
        for (int i = 0; i < blocks.size(); i++) if (blocks.get(i).kind == Markdown.Kind.HEADING) {
            TextView entry = link(contents, Markdown.stripInline(blocks.get(i).text), "#b" + i);
            if (blocks.get(i).level > 2) entry.setPadding(dp(16), entry.getPaddingTop(), 0, entry.getPaddingBottom());
        }
        LinearLayout.LayoutParams contentsParams = new LinearLayout.LayoutParams(-1, -2); contentsParams.topMargin = dp(10); contentsParams.bottomMargin = dp(6);
        content.addView(contents, contentsParams);
        renderBlocks(content, blocks, true);
        if (!t.related.isEmpty()) { heading("Related guides"); for (String related : t.related) topicCard(library.topic(related)); }
        heading("Sources and attribution"); for (Source s : t.sources) source(s);
        paragraph(Feedback.REPORT_HINT); external(content, Feedback.REPORT_LABEL, Feedback.REPORT_URL);
    }
    private void source(Source source) {
        LinearLayout card = vertical(); card.setPadding(dp(18), dp(12), dp(18), dp(8)); card.setBackground(box(surface, border));
        text(card, source.title, 17, true);
        text(card, source.publisher + "\n" + source.edition() + "\n" + source.licence, 14, false);
        TextView file = text(card, source.file, 12, false); file.setTextColor(muted);
        if (!source.url.isEmpty()) external(card, "Open cited edition", source.url);
        if (!source.currentUrl.isEmpty()) external(card, "Check current official information", source.currentUrl);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = dp(4); params.bottomMargin = dp(8); content.addView(card, params);
    }
    private void glossaryScreen() {
        title("TERMS & ABBREVIATIONS", "Glossary", "Find a definition, then follow it into the guide.");
        EditText glossarySearch = searchField("Search terms…", "Search glossary terms and definitions");
        glossarySearch.setText(glossaryQuery);
        LinearLayout searchRow = horizontal(); searchRow.addView(searchBox(glossarySearch, "Clear glossary search"), new LinearLayout.LayoutParams(0, dp(52), 1));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, -2); searchParams.topMargin = dp(6); searchParams.bottomMargin = dp(14); content.addView(searchRow, searchParams);
        LinearLayout choices = horizontal(); choices.setPadding(0, 0, 0, dp(8)); content.addView(choices);
        categoryChip(choices, "All terms", "book", "", glossaryBrowseAll && glossaryCategory.isEmpty());
        int choiceCount = 1;
        for (Category category : glossaryIndex.categories()) {
            if (choiceCount++ % 2 == 0) { choices = horizontal(); choices.setPadding(0, 0, 0, dp(8)); content.addView(choices); }
            categoryChip(choices, shortCategory(category), category.icon, category.id, category.id.equals(glossaryCategory));
        }
        if (choiceCount % 2 == 1) {
            // An odd last chip keeps the width of the others instead of stretching across the row.
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(0, -1, 1); gap.leftMargin = dp(4); gap.rightMargin = dp(4); choices.addView(new View(this), gap);
        }
        if (!glossaryCategory.isEmpty()) {
            TextView groupLabel = text(content, "TOPIC GROUP", 11, true); groupLabel.setTextColor(muted); groupLabel.setLetterSpacing(0.12f); groupLabel.setPadding(0, dp(18), 0, dp(6));
            List<String> groups = new ArrayList<>(); groups.add("All topic groups"); groups.addAll(glossaryIndex.groups(glossaryCategory));
            Spinner group = new Spinner(this); group.setBackground(box(surface, skin.control)); group.setPadding(dp(10), 0, dp(10), 0);
            ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, groups) {
                @Override public View getView(int position, View convert, android.view.ViewGroup parent) {
                    TextView view = (TextView) super.getView(position, convert, parent); view.setTextColor(fg); view.setTextSize(14 * user.scale()); view.setCompoundDrawablesWithIntrinsicBounds(null, null, new GuideIcon("down", primary, dp(18)), null); view.setCompoundDrawablePadding(dp(8)); return view;
                }
                @Override public View getDropDownView(int position, View convert, android.view.ViewGroup parent) {
                    TextView view = (TextView) super.getDropDownView(position, convert, parent); view.setTextColor(fg); view.setBackgroundColor(surface);
                    // The platform row has a fixed height: vertical padding would clip the text, so the row is made taller instead.
                    view.setPadding(dp(16), 0, dp(16), 0); if (view.getLayoutParams() != null) view.getLayoutParams().height = dp(52); return view;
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
        // The icon and its label stay together in the middle of the chip; both chips of a row take the taller one's height.
        int ink = selected ? skin.onPrimary : primary;
        LinearLayout chip = horizontal(); chip.setGravity(Gravity.CENTER); chip.setPadding(dp(12), dp(8), dp(12), dp(8)); chip.setMinimumHeight(dp(48));
        chip.setBackground(skin.pressable(selected ? primary : surface, selected ? primary : skin.control, Skin.PILL));
        chip.addView(iconView(icon, ink, 18), new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView name = makeText(label, 13, true); name.setTextIsSelectable(false); name.setMovementMethod(null); name.setTextColor(ink);
        name.setPadding(dp(8), 0, 0, 0); name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        chip.addView(name, new LinearLayout.LayoutParams(-2, -2));
        chip.setContentDescription(category.isEmpty() ? "All terms" : library.category(category).title);
        chip.setFocusable(true); chip.setSelected(selected); chip.setOnClickListener(view -> {
            glossaryCategory = category; glossaryGroup = ""; glossaryBrowseAll = true; hideKeyboard(); render();
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1); params.rightMargin = dp(4); params.leftMargin = dp(4); parent.addView(chip, params);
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
        // The query is not a match of itself: the header is written without the search highlight.
        List<String> found = highlights; highlights = Collections.emptyList();
        title("Search the guide", results == null ? "Searching…" : results.corrected == null ? "Results for “" + results.query + "”"
            : "No results for “" + results.query + "”. Showing results for “" + results.corrected + "”.");
        highlights = found;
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
        TextView introduction = text(content, "An independent Australian biosecurity reference by Matteo Gelsomini.", 15, false);
        introduction.setTextColor(muted); introduction.setPadding(0, dp(2), 0, dp(20));

        LinearLayout identity = informationCard("Biosecurity Guide AU", "mark");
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

        LinearLayout feedback = informationCard("Corrections", "clipboard");
        text(feedback, Feedback.REPORT_HINT, 14, false);
        external(feedback, Feedback.REPORT_LABEL, Feedback.REPORT_URL);

        LinearLayout privacy = informationCard("Offline and private", "shield");
        text(privacy, "No account, server, telemetry or background updates. Bookmarks and preferences stay on this device.", 14, false);
        text(privacy, "Install a newer version to update the guide. External source links open in your browser.", 14, false).setTextColor(muted);
        LinearLayout policyBody = vertical(); policyBody.setVisibility(View.GONE);
        TextView policyText = new TextView(this); policyText.setTextSize(14 * user.scale()); policyText.setTextColor(fg);
        policyText.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL)); policyText.setLineSpacing(dp(3), 1.1f);
        policyText.setPadding(0, dp(14), 0, dp(14)); policyText.setTextIsSelectable(true);
        // Keep the reviewed policy literal; its links open only through an explicit action below.
        try { policyText.setText(PrivacyPolicy.read()); }
        catch (IOException error) { policyText.setText(PrivacyPolicy.LOAD_ERROR); }
        policyBody.addView(policyText);
        Button readPolicy = button("Read privacy policy", () -> {
            policyBody.setVisibility(View.VISIBLE); policyText.requestFocus();
        });
        readPolicy.setContentDescription("Read the full privacy policy offline");
        privacy.addView(readPolicy, new LinearLayout.LayoutParams(-1, -2));
        privacy.addView(policyBody);
        policyBody.addView(button("Close privacy policy", () -> {
            policyBody.setVisibility(View.GONE); readPolicy.requestFocus();
            scroll.post(() -> scroll.smoothScrollTo(0, privacy.getTop()));
        }), new LinearLayout.LayoutParams(-1, -2));
        external(privacy, "Open privacy policy online", PrivacyPolicy.ONLINE_URL);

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
        if (icon.equals("mark")) { image.setImageDrawable(skin.mark(34)); heading.addView(image, new LinearLayout.LayoutParams(dp(34), dp(34))); }
        else heading.addView(image, new LinearLayout.LayoutParams(dp(26), dp(26)));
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
        image.setBackground(skin.shape(skin.tint, android.graphics.Color.TRANSPARENT, Skin.CONTROL)); header.addView(image, new LinearLayout.LayoutParams(dp(43), dp(43)));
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
                        hang(text(parent, (item.number == null ? "•  " : item.number + ".  ") + item.text, 16, false), item.number == null ? "•  " : item.number + ".  ");
                        for (Markdown.Item child : item.children) {
                            String marker = child.number == null ? "–  " : child.number + ".  ";
                            TextView nested = text(parent, marker + child.text, 16, false); nested.setPadding(dp(22), dp(2), 0, dp(8)); hang(nested, marker);
                        }
                    }
                    break;
                case IMAGE:
                    illustration(parent, b); break;
                case TABLE:
                    table(parent, b); break;
                case CALLOUT:
                    boolean caution = b.label.equalsIgnoreCase("Important"), example = b.label.equalsIgnoreCase("Example");
                    LinearLayout callout = vertical(); callout.setPadding(dp(16), dp(10), dp(16), dp(8));
                    callout.setBackground(skin.shape(caution ? skin.amberTint : example ? surface : skin.tint, example ? skin.control : android.graphics.Color.TRANSPARENT, Skin.CONTROL));
                    TextView calloutLabel = text(callout, b.label.toUpperCase(Locale.ROOT), 11, true); calloutLabel.setLetterSpacing(0.12f);
                    calloutLabel.setTextColor(caution ? skin.amber : example ? muted : primary); calloutLabel.setPadding(0, dp(4), 0, 0);
                    renderBlocks(callout, b.children, false); LinearLayout.LayoutParams calloutParams = new LinearLayout.LayoutParams(-1, -2);
                    calloutParams.topMargin = dp(8); calloutParams.bottomMargin = dp(10); parent.addView(callout, calloutParams); break;
            }
        }
    }
    /**
     * A table never scrolls sideways, because nothing on a phone shows that more columns are hidden.
     * Where its columns have room it is drawn as a table across the full width; otherwise each row
     * becomes a short record: the first cell as its title, the others under their column headings.
     */
    private void table(LinearLayout parent, Markdown.Block b) {
        if (b.rows.isEmpty()) return;
        List<String> headings = b.rows.get(0); int columns = Math.max(1, headings.size());
        int available = getResources().getConfiguration().screenWidthDp - 40 - (parent == content ? 0 : 32);
        GradientDrawable rule = new GradientDrawable(); rule.setColor(border); rule.setSize(0, dp(1));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = dp(6); params.bottomMargin = dp(10);
        if (available / columns >= 130) {
            // Columns share the width in proportion to their longest cell, within limits, and line up because every row uses the same weights.
            float[] weights = new float[columns];
            for (List<String> row : b.rows) for (int column = 0; column < columns && column < row.size(); column++)
                weights[column] = Math.max(weights[column], Math.max(10, Math.min(36, Markdown.stripInline(row.get(column)).length())));
            LinearLayout table = vertical(); table.setBackground(box(surface, border)); table.setClipToOutline(true); table.setPadding(dp(1), dp(1), dp(1), dp(1));
            table.setDividerDrawable(rule); table.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
            for (int row = 0; row < b.rows.size(); row++) {
                LinearLayout line = new LinearLayout(this); line.setOrientation(LinearLayout.HORIZONTAL); line.setBaselineAligned(false);
                if (row == 0) line.setBackgroundColor(skin.tint);
                List<String> cells = b.rows.get(row);
                for (int column = 0; column < columns; column++) {
                    TextView view = makeText(column < cells.size() ? cells.get(column) : "", row == 0 ? 13 : 15, row == 0); view.setPadding(dp(12), dp(10), dp(12), dp(10));
                    line.addView(view, new LinearLayout.LayoutParams(0, -2, weights[column]));
                }
                table.addView(line);
            }
            parent.addView(table, params); return;
        }
        LinearLayout records = vertical(); records.setBackground(box(surface, border)); records.setClipToOutline(true); records.setPadding(dp(1), dp(1), dp(1), dp(1));
        records.setDividerDrawable(rule); records.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        TextView first = makeText(headings.get(0), 13, true); first.setBackgroundColor(skin.tint); first.setPadding(dp(14), dp(9), dp(14), dp(9)); records.addView(first);
        for (int row = 1; row < b.rows.size(); row++) {
            List<String> cells = b.rows.get(row); LinearLayout record = vertical(); record.setPadding(dp(14), dp(10), dp(14), dp(6));
            for (int column = 0; column < cells.size(); column++) {
                if (cells.get(column).trim().isEmpty()) continue;
                if (column > 0 && column < headings.size()) {
                    TextView label = makeText(Markdown.stripInline(headings.get(column)).toUpperCase(Locale.ROOT), 11, true); label.setTextColor(muted); label.setLetterSpacing(0.08f);
                    label.setPadding(0, dp(6), 0, 0); label.setTextIsSelectable(false); record.addView(label);
                }
                TextView value = makeText(cells.get(column), column == 0 ? 16 : 15, column == 0); value.setPadding(0, 0, 0, dp(4)); record.addView(value);
            }
            records.addView(record);
        }
        parent.addView(records, params);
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
            LinearLayout figure = vertical(); figure.setPadding(dp(14), dp(14), dp(14), dp(8)); figure.setBackground(box(surface, border));
            ImageView image = new ImageView(this); image.setImageBitmap(bitmap); image.setAdjustViewBounds(true);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER); image.setContentDescription(block.text);
            figure.addView(image, new LinearLayout.LayoutParams(-1, -2));
            text(figure, asset.caption, 13, false).setTextColor(muted);
            text(figure, asset.credit + " · " + asset.licence, 11, false).setTextColor(muted);
            figure.addView(button("View full-size illustration", () -> openIllustration(asset, block.text)));
            LinearLayout.LayoutParams figureParams = new LinearLayout.LayoutParams(-1, -2); figureParams.topMargin = dp(8); figureParams.bottomMargin = dp(12);
            parent.addView(figure, figureParams);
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
            illustrationDialog = dialog().setTitle(asset.title).setMessage("Swipe to inspect the full-size illustration.")
                .setView(viewport).setPositiveButton("Close", null).create();
            illustrationDialog.setOnDismissListener(dialog -> illustrationDialog = null); present(illustrationDialog);
        } catch (IOException error) { present(dialog().setMessage("The bundled illustration could not be loaded.").setPositiveButton("OK", null).create()); }
    }
    private void activate(String target) {
        if (target.startsWith("#")) { jump(target.substring(1)); return; }
        if (target.startsWith("https://") || target.startsWith("http://")) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(target))); }
            catch (ActivityNotFoundException e) { present(dialog().setMessage("No browser is available.\n" + target).setPositiveButton("OK", null).create()); }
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
    /** Wrapped lines of a list item align with its text rather than with the marker. */
    private void hang(TextView item, String marker) {
        SpannableStringBuilder value = new SpannableStringBuilder(item.getText());
        value.setSpan(new LeadingMarginSpan.Standard(0, Math.round(item.getPaint().measureText(marker))), 0, value.length(), 0); item.setText(value);
    }
    private TextView text(LinearLayout parent, String value, int size, boolean bold) { TextView view = makeText(value, size, bold); parent.addView(view); return view; }
    private void title(String title, String subtitle) { title("AUSTRALIA · OFFLINE REFERENCE", title, subtitle); }
    private void title(String overline, String title, String subtitle) {
        TextView label = text(content, overline, 11, true); label.setTextColor(primary); label.setLetterSpacing(0.12f);
        TextView h = text(content, title, 28, true); if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
        TextView sub = text(content, subtitle, 16, false); sub.setTextColor(muted);
    }
    private void heading(String value) { TextView h = text(content, value, 22, true); h.setPadding(0, dp(22), 0, dp(10)); if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true); }
    private void paragraph(String value) { text(content, value, 16, false); }
    private TextView link(LinearLayout parent, String label, String target) {
        TextView view = text(parent, label, 15, false); view.setTextColor(primary); view.setTextIsSelectable(false);
        view.setMinHeight(dp(48)); view.setGravity(Gravity.CENTER_VERTICAL); view.setOnClickListener(v -> activate(target)); view.setFocusable(true);
        view.setContentDescription(label); return view;
    }
    /** A link that leaves the app: the arrow follows the label, and the spoken label says where it opens. */
    private TextView external(LinearLayout parent, String label, String url) {
        TextView view = link(parent, label, url); view.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, new GuideIcon("external", primary, dp(16)), null); view.setCompoundDrawablePadding(dp(6));
        view.setContentDescription(label + ", opens in your browser"); return view;
    }
    private void topicCard(Topic topic) { topicCard(topic, true); }
    private void topicCard(Topic topic, boolean includeGroup) {
        if (topic == null) return;
        String detail = includeGroup ? topic.group : "";
        if (topic.isScopeOverview()) detail = detail.isEmpty() ? "Overview" : detail + "  ·  Overview";
        card(topic.title, topic.summary, detail, "topic:" + topic.id, null);
    }
    private void card(String title, String summary, String detail, String target) { card(title, summary, detail, target, null); }
    private void card(String title, String summary, String detail, String target, String icon) { addCard(content, title, summary, detail, icon, () -> activate(target)); }
    /** With an icon this is a category card; without one, a compact guide row. */
    private void addCard(LinearLayout parent, String title, String summary, String detail, String icon, Runnable action) {
        LinearLayout card = vertical(); card.setPadding(dp(18), dp(16), dp(14), dp(14)); card.setBackground(ripple(surface, border));
        LinearLayout top = horizontal();
        if (icon != null) {
            ImageView image = iconView(icon, primary, 24); image.setPadding(dp(10), dp(10), dp(10), dp(10)); image.setBackground(skin.shape(skin.tint, android.graphics.Color.TRANSPARENT, Skin.CONTROL));
            top.addView(image, new LinearLayout.LayoutParams(dp(44), dp(44)));
        }
        TextView heading = makeText(title, icon == null ? 16 : 18, true); heading.setPadding(icon == null ? 0 : dp(14), 0, dp(8), 0); top.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(iconView("arrow", muted, 18), new LinearLayout.LayoutParams(dp(20), dp(20))); card.addView(top);
        TextView description = text(card, summary, 14, false); description.setTextColor(muted); description.setPadding(0, dp(icon == null ? 6 : 12), dp(4), dp(6));
        if (!detail.isEmpty()) {
            TextView metadata = text(card, icon == null ? detail : detail.toUpperCase(Locale.ROOT), icon == null ? 12 : 11, true);
            metadata.setTextColor(primary); metadata.setPadding(0, dp(3), 0, 0); if (icon != null) metadata.setLetterSpacing(0.1f);
        }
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
        field.setPadding(dp(18), dp(10), dp(16), dp(10)); field.setBackground(skin.shape(surface, skin.control, Skin.PILL));
        field.setHighlightColor(skin.tint);
        if (Build.VERSION.SDK_INT >= 29) { GradientDrawable caret = new GradientDrawable(); caret.setColor(primary); caret.setSize(dp(2), 0); field.setTextCursorDrawable(caret); }
        field.setCompoundDrawablesWithIntrinsicBounds(new GuideIcon("search", muted, dp(20)), null, null, null); field.setCompoundDrawablePadding(dp(10)); return field;
    }
    /** A search field with its clear action inside the pill, shown only while there is text to clear. */
    private FrameLayout searchBox(EditText field, String clearLabel) {
        FrameLayout box = new FrameLayout(this);
        field.setPadding(field.getPaddingLeft(), field.getPaddingTop(), dp(50), field.getPaddingBottom());
        box.addView(field, new FrameLayout.LayoutParams(-1, -1));
        ImageButton clear = iconButton("close", clearLabel, () -> field.setText(""));
        clear.setImageDrawable(new GuideIcon("close", muted, dp(20))); clear.setPadding(dp(14), dp(14), dp(14), dp(14));
        box.addView(clear, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.CENTER_VERTICAL));
        clear.setVisibility(field.length() == 0 ? View.GONE : View.VISIBLE);
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            public void onTextChanged(CharSequence value, int start, int before, int count) { }
            public void afterTextChanged(Editable value) { clear.setVisibility(value.length() == 0 ? View.GONE : View.VISIBLE); }
        });
        return box;
    }
    private ImageView iconView(String name, int color, int size) {
        ImageView icon = new ImageView(this); icon.setImageDrawable(new GuideIcon(name, color, dp(size))); icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return icon;
    }
    private ImageButton iconButton(String icon, String label, Runnable action) {
        ImageButton button = new ImageButton(this); button.setImageDrawable(new GuideIcon(icon, primary, dp(22))); button.setContentDescription(label);
        button.setPadding(dp(12), dp(12), dp(12), dp(12)); button.setBackground(skin.pressable(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT, 24)); button.setOnClickListener(view -> action.run()); return button;
    }
    private void navItem(LinearLayout parent, String key, String label, String icon, Runnable action) {
        TextView item = new TextView(this); item.setText(label); item.setTextSize(11); item.setMaxLines(1);
        // Narrow phones and large system fonts shrink the label instead of clipping it.
        item.setAutoSizeTextTypeUniformWithConfiguration(8, 11, 1, android.util.TypedValue.COMPLEX_UNIT_SP); item.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); item.setGravity(Gravity.CENTER);
        item.setPadding(dp(2), dp(7), dp(2), dp(5)); item.setCompoundDrawablePadding(dp(4)); item.setTag(icon); item.setContentDescription(label); item.setFocusable(true); item.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(compact ? 44 : 62), 1); params.leftMargin = dp(1); params.rightMargin = dp(1); parent.addView(item, params); navigation.put(key, item);
    }
    private void updateNavigation() {
        boolean inSettings = route.equals("settings") || route.equals("custom-colours");
        globalSearchBar.setVisibility(inSettings || route.equals("glossary") || route.equals("quiz") || route.equals("about") || route.startsWith("notice:") ? View.GONE : View.VISIBLE);
        String selected = route.equals("bookmarks") || route.equals("glossary") || route.equals("quiz") ? route : inSettings || route.equals("about") || route.equals("sources") || route.startsWith("notice:") ? "more" : "home";
        for (Map.Entry<String, TextView> entry : navigation.entrySet()) {
            boolean active = selected.equals(entry.getKey()); TextView item = entry.getValue();
            item.setTextColor(active ? fg : muted); item.setSelected(active);
            item.setTypeface(Typeface.create(active ? "sans-serif" : "sans-serif-medium", active ? Typeface.BOLD : Typeface.NORMAL));
            item.setBackground(skin.pressable(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT, Skin.CONTROL));
            // On a short landscape screen the label sits beside the icon to give the height back to the content.
            if (compact) { item.setCompoundDrawablesWithIntrinsicBounds(skin.navIcon((String) item.getTag(), active), null, null, null); item.setGravity(Gravity.CENTER_VERTICAL); }
            else item.setCompoundDrawablesWithIntrinsicBounds(null, skin.navIcon((String) item.getTag(), active), null, null);
        }
        backButton.setEnabled(!history.isEmpty() || !route.equals("home")); backButton.setAlpha(backButton.isEnabled() ? 1 : 0.3f);
    }
    private RippleDrawable ripple(int fill, int stroke) { return skin.pressable(fill, stroke, Skin.CARD); }
    private Button button(String label, Runnable action) { return skin.pill(label, false, action); }
    private LinearLayout vertical() { LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); return layout; }
    private LinearLayout horizontal() { LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.HORIZONTAL); layout.setGravity(Gravity.CENTER_VERTICAL); layout.setBaselineAligned(false); return layout; }
    private GradientDrawable box(int fill, int stroke) { return skin.shape(fill, stroke, Skin.CARD); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state); state.putString("route", route); state.putString("query", search.getText().toString());
        state.putString("lastQuery", lastQuery);
        if (route.equals("custom-colours")) { state.putString("draftAccent", draftAccent); state.putString("draftBackground", draftBackground); }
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
