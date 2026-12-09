package com.mg.biosecurityguide.data;

import java.util.*;

/**
 * Weighted search with AND semantics and a destination section for each hit.
 * A query word matches as typed (whole word, inflected form or the start of a longer word), through a
 * spelling variant, or through its singular or root form. Compound words and a few trade synonyms are
 * tried as alternative queries. A query with no result is retried once with misspelt words corrected.
 */
public final class SearchIndex {
    public static final class Hit {
        public final Topic topic;
        public final int blockIndex, score;
        public final String sectionTitle, snippet;
        Hit(Topic topic, int blockIndex, String sectionTitle, String snippet, int score) {
            this.topic = topic; this.blockIndex = blockIndex; this.sectionTitle = sectionTitle; this.snippet = snippet; this.score = score;
        }
    }
    public static final class Results {
        public final String query;
        /** The query that produced these results when a misspelt query was corrected; otherwise null. */
        public final String corrected;
        public final List<String> terms;
        public final List<Hit> topics;
        public final List<GlossaryEntry> glossary;
        Results(String query, String corrected, List<String> terms, List<Hit> topics, List<GlossaryEntry> glossary) {
            this.query = query; this.corrected = corrected; this.terms = terms; this.topics = topics; this.glossary = glossary;
        }
        public boolean isEmpty() { return topics.isEmpty() && glossary.isEmpty(); }
    }
    /**
     * Stand in for the space between two cells of a table row, and between two rows, in a section's text. Matching
     * reads them as spaces, so tables are found exactly as before; a snippet shows them as separators.
     */
    static final char CELL_GAP = '\uE000', ROW_GAP = '\uE001';
    private static final class Section {
        final int blockIndex;
        final String title, titleNorm, text, textNorm;
        Section(int index, String title, String text) {
            blockIndex = index; this.title = title; this.text = text;
            titleNorm = normalize(title == null ? "" : title); textNorm = normalize(text);
        }
    }
    private static final class Doc {
        final Topic topic;
        final String title, summary, context;
        final List<String> keywords = new ArrayList<>();
        final List<Section> sections = new ArrayList<>();
        Doc(Topic topic, Library library, GuideMedia media) {
            this.topic = topic; title = normalize(topic.title); summary = normalize(topic.summary);
            Category c = library.category(topic.category); context = normalize(topic.group + " " + (c == null ? "" : c.title));
            for (String k : topic.keywords) keywords.add(normalize(k));
            String sectionTitle = null; int heading = -1; StringBuilder text = new StringBuilder();
            List<Markdown.Block> blocks = Markdown.parse(topic.body);
            for (int i = 0; i < blocks.size(); i++) {
                Markdown.Block b = blocks.get(i);
                if (b.kind == Markdown.Kind.HEADING) {
                    if (sectionTitle != null || text.length() > 0) sections.add(new Section(heading, sectionTitle, text.toString().trim()));
                    text.setLength(0); sectionTitle = Markdown.stripInline(b.text); heading = i;
                } else {
                    text.append(b.plainText(CELL_GAP, ROW_GAP)).append("  ");
                    appendIllustrationText(text, b, media);
                }
            }
            if (sectionTitle != null || text.length() > 0) sections.add(new Section(heading, sectionTitle, text.toString().trim()));
        }
    }
    /** One way of matching a query word. TYPED also covers spelling variants; SINGULAR and ROOT are derived forms. */
    private static final class Form {
        static final int TYPED = 0, SINGULAR = 1, ROOT = 2;
        final String text; final int kind, percent;
        Form(String text, int kind, int percent) { this.text = text; this.kind = kind; this.percent = percent; }
    }
    private static final class Term {
        final String word; final boolean complete; final List<Form> forms = new ArrayList<>();
        Term(String word, boolean complete) { this.word = word; this.complete = complete; }
    }
    /** An alternative reading of the query: the words as typed, or with a compound or synonym replaced. */
    private static final class Variant {
        final List<Term> terms = new ArrayList<>();
        final List<String> words;
        final String phrase;
        final int percent, nextWord;
        Variant(List<String> words, int percent, int nextWord, SearchIndex index) {
            this.words = words;
            this.phrase = String.join(" ", words);
            this.percent = percent;
            this.nextWord = nextWord;
            for (String word : words) terms.add(index.term(word));
        }
    }
    private static final Set<String> INFLECTIONS = new HashSet<>(Arrays.asList("s", "es", "ed", "d", "ing"));
    private static final Set<String> DERIVATIONS = new HashSet<>(Arrays.asList("er", "ers", "or", "ors", "ion", "ions", "ation", "ations",
        "ment", "ments", "al", "ally", "ly", "able", "ant", "ants", "age", "ance", "ence", "ity", "ive", "y", "ies", "ied"));
    private static final Set<String> ROOT_ENDINGS = new HashSet<>(Arrays.asList("", "e", "es", "ed", "d", "s", "ing", "ion", "ions",
        "or", "ors", "er", "ers", "ment", "ments", "al"));
    private static final String[] ROOT_SUFFIXES = {"ments", "ment", "ions", "ion", "ing", "ers", "ors", "ed", "er", "or", "es", "e"};
    /** Spellings that differ from the Australian forms used in the guide, in both directions where the guide uses both. */
    private static final Map<String, String> SPELLINGS = new HashMap<>();
    /** Trade words that the official sources express differently. A value may be more than one word. */
    private static final Map<String, String> SYNONYMS = new HashMap<>();
    static {
        String[][] spellings = {{"license", "licence"}, {"licenses", "licences"}, {"licence", "license"}, {"defense", "defence"},
            {"center", "centre"}, {"centers", "centres"}, {"meter", "metre"}, {"meters", "metres"}, {"liter", "litre"}, {"liters", "litres"},
            {"color", "colour"}, {"labor", "labour"}, {"harbor", "harbour"}, {"vapor", "vapour"}, {"odor", "odour"}, {"gray", "grey"},
            {"tire", "tyre"}, {"tires", "tyres"}, {"aluminum", "aluminium"}, {"labeling", "labelling"}, {"labeled", "labelled"},
            {"sulphuryl", "sulfuryl"}, {"sulphur", "sulfur"}, {"program", "programme"}, {"programme", "program"}};
        for (String[] pair : spellings) SPELLINGS.put(pair[0], pair[1]);
        String[][] synonyms = {{"wood", "timber"}, {"wooden", "timber"}, {"lumber", "timber"}, {"lorry", "truck"}, {"reefer", "refrigerated"},
            {"fumo", "fumigation"}, {"bonded", "underbond"}, {"qap", "approved arrangement"}};
        for (String[] pair : synonyms) SYNONYMS.put(pair[0], pair[1]);
    }
    private final List<Doc> docs = new ArrayList<>();
    private final List<GlossaryEntry> glossary;
    /** Every word of the guide and glossary with its number of occurrences. */
    private final Map<String, Integer> vocabulary = new HashMap<>();
    private final int longestWord;
    public SearchIndex(Library library) {
        GuideMedia media = null;
        try { media = GuideMedia.load(); } catch (java.io.IOException ignored) { }
        for (Topic t : library.bundle.topics) {
            Doc doc = new Doc(t, library, media); docs.add(doc);
            learn(doc.title); learn(doc.summary); for (String k : doc.keywords) learn(k);
            for (Section s : doc.sections) { learn(s.titleNorm); learn(s.textNorm); }
        }
        glossary = library.bundle.glossary;
        for (GlossaryEntry entry : glossary) { learn(normalize(entry.term)); learn(normalize(entry.abbr)); }
        longestWord = vocabulary.keySet().stream().mapToInt(String::length).max().orElse(0);
    }
    private void learn(String normalized) {
        for (String word : normalized.split(" +")) if (!word.isEmpty()) vocabulary.merge(word, 1, Integer::sum);
    }
    private static void appendIllustrationText(StringBuilder text, Markdown.Block block, GuideMedia media) {
        if (media == null) return;
        if (block.kind == Markdown.Kind.IMAGE) {
            MediaAsset asset = media.find(block.target);
            if (asset != null) text.append(asset.title).append("  ").append(asset.caption).append("  ");
        }
        for (Markdown.Block child : block.children) appendIllustrationText(text, child, media);
    }
    public Results search(String query) {
        List<String> words = tokenize(query);
        Results results = run(query, null, words);
        if (!results.isEmpty() || words.isEmpty()) return results;
        List<String> corrected = new ArrayList<>(); boolean changed = false;
        for (String word : words) { String better = correction(word); corrected.add(better); changed |= !better.equals(word); }
        if (!changed) return results;
        Results retry = run(query, String.join(" ", corrected), corrected);
        return retry.isEmpty() ? results : retry;
    }
    private Results run(String query, String corrected, List<String> words) {
        List<Hit> hits = new ArrayList<>(); List<GlossaryEntry> entries = new ArrayList<>();
        if (words.isEmpty()) return new Results(query, corrected, words, hits, entries);
        List<Variant> variants = variants(words);
        for (Doc doc : docs) {
            Hit best = null;
            for (Variant variant : variants) { Hit hit = score(doc, variant); if (hit != null && (best == null || hit.score > best.score)) best = hit; }
            if (best != null) hits.add(best);
        }
        hits.sort(Comparator.comparingInt((Hit h) -> -h.score).thenComparing(h -> h.topic.title));
        Map<GlossaryEntry, Integer> scores = new HashMap<>();
        for (GlossaryEntry entry : glossary) {
            int best = 0; String term = normalize(entry.term), abbr = normalize(entry.abbr);
            for (Variant variant : variants) {
                int total = 0;
                for (Term t : variant.terms) {
                    int s = Math.max(120 * quality(term, t) / 100, 150 * quality(abbr, t) / 100);
                    for (Form f : t.forms) if (f.kind == Form.TYPED && abbr.equals(f.text)) s = Math.max(s, 200 * f.percent / 100);
                    if (s == 0) { total = 0; break; } total += s;
                }
                if (total > 0) best = Math.max(best, (total + (term.equals(variant.phrase) ? 200 : 0)) * variant.percent / 100);
            }
            if (best > 0) { scores.put(entry, best); entries.add(entry); }
        }
        entries.sort(Comparator.comparingInt((GlossaryEntry e) -> -scores.get(e)).thenComparing(e -> e.term));
        Set<String> highlights = new LinkedHashSet<>(words);
        for (Variant variant : variants) for (Term t : variant.terms) for (Form f : t.forms) highlights.add(f.text);
        return new Results(query, corrected, new ArrayList<>(highlights), new ArrayList<>(hits.subList(0, Math.min(40, hits.size()))), new ArrayList<>(entries.subList(0, Math.min(8, entries.size()))));
    }
    private static final int MAX_VARIANTS = 24;

    /** Try the original query first, then combinations of independent rewrites from left to right. */
    private List<Variant> variants(List<String> words) {
        List<Variant> variants = new ArrayList<>();
        Variant original = new Variant(words, 100, 0, this);
        variants.add(original);
        Set<String> seen = new HashSet<>();
        seen.add(original.phrase);
        for (int v = 0; v < variants.size() && variants.size() < MAX_VARIANTS; v++) {
            Variant current = variants.get(v);
            for (int i = current.nextWord; i < current.words.size() && variants.size() < MAX_VARIANTS; i++) {
                String word = current.words.get(i);
                if (i + 1 < current.words.size()) {
                    String joined = word + current.words.get(i + 1);
                    if (vocabulary.containsKey(joined)) {
                        addVariant(variants, seen, current, i, 2, Collections.singletonList(joined), 90);
                    }
                }
                String synonym = SYNONYMS.get(word);
                String[] split = synonym == null ? compound(word) : synonym.split(" ");
                if (split != null) addVariant(variants, seen, current, i, 1, Arrays.asList(split), 90);
                String spelling = spelling(word);
                if (spelling != null && current.words.size() > 1) {
                    addVariant(variants, seen, current, i, 1, Collections.singletonList(spelling), 97);
                }
            }
        }
        return variants;
    }

    private void addVariant(List<Variant> variants, Set<String> seen, Variant current, int at, int consumed,
                            List<String> replacement, int weight) {
        if (variants.size() >= MAX_VARIANTS) return;
        List<String> words = new ArrayList<>(current.words.subList(0, at));
        words.addAll(replacement);
        words.addAll(current.words.subList(at + consumed, current.words.size()));
        if (seen.add(String.join(" ", words))) {
            variants.add(new Variant(words, current.percent * weight / 100, at + replacement.size(), this));
        }
    }

    /** Splits a word such as "airfreight" when the guide writes the two parts next to each other. */
    private String[] compound(String word) {
        int first = Math.max(3, word.length() - longestWord);
        int last = Math.min(word.length() - 3, longestWord);
        for (int cut = first; cut <= last; cut++) {
            String left = word.substring(0, cut), right = word.substring(cut);
            if (!vocabulary.containsKey(left) || !vocabulary.containsKey(right)) continue;
            String phrase = left + " " + right;
            for (Doc doc : docs) for (Section s : doc.sections) if (findWord(s.textNorm, phrase, 0) >= 0) return new String[] {left, right};
        }
        return null;
    }
    private Term term(String word) {
        Term term = new Term(word, vocabulary.containsKey(word)); term.forms.add(new Form(word, Form.TYPED, 100));
        String spelling = spelling(word);
        if (spelling != null) term.forms.add(new Form(spelling, Form.TYPED, 97));
        String singular = singular(word), root = root(singular);
        if (!singular.equals(word)) term.forms.add(new Form(singular, Form.SINGULAR, 100));
        if (!root.equals(singular)) term.forms.add(new Form(root, Form.ROOT, 100));
        return term;
    }
    private static String spelling(String word) {
        String spelling = SPELLINGS.get(word);
        return spelling == null && word.contains("iz") && word.length() > 5 ? word.replace("iz", "is") : spelling;
    }
    static String singular(String word) {
        int n = word.length();
        if (n < 4 || !Character.isLetter(word.charAt(0))) return word;
        if (word.endsWith("ies") && n > 4) return word.substring(0, n - 3) + "y";
        if (word.endsWith("sses") || word.endsWith("ches") || word.endsWith("shes") || word.endsWith("xes")) return word.substring(0, n - 2);
        if (word.endsWith("s") && !word.endsWith("ss") && !word.endsWith("us") && !word.endsWith("is")) return word.substring(0, n - 1);
        return word;
    }
    static String root(String word) {
        if (word.length() < 6 || !Character.isLetter(word.charAt(0))) return word;
        for (String suffix : ROOT_SUFFIXES) if (word.endsWith(suffix) && word.length() - suffix.length() >= 4) return word.substring(0, word.length() - suffix.length());
        return word;
    }
    /** The closest word of the guide to a word that the guide does not contain, or the word itself. */
    private String correction(String word) {
        if (word.length() < 4 || !Character.isLetter(word.charAt(0)) || vocabulary.containsKey(word)) return word;
        for (String known : vocabulary.keySet()) if (known.startsWith(word)) return word;
        int limit = word.length() >= 8 ? 2 : 1, bestDistance = limit + 1, bestCount = 0; String best = word;
        for (Map.Entry<String, Integer> entry : vocabulary.entrySet()) {
            String known = entry.getKey();
            if (known.length() < 4 || Math.abs(known.length() - word.length()) > limit) continue;
            int distance = distance(word, known, limit);
            if (distance > limit) continue;
            int count = entry.getValue() + (known.charAt(0) == word.charAt(0) ? 1000000 : 0);
            if (distance < bestDistance || distance == bestDistance && (count > bestCount || count == bestCount && known.compareTo(best) < 0)) { bestDistance = distance; bestCount = count; best = known; }
        }
        return best;
    }
    /** Edit distance where a swap of two adjacent letters counts as one change; returns limit + 1 when it is larger. */
    static int distance(String a, String b, int limit) {
        int[] before = null, previous = new int[b.length() + 1], current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) previous[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i; int rowBest = current[0];
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int value = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
                if (before != null && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) value = Math.min(value, before[j - 2] + 1);
                current[j] = value; rowBest = Math.min(rowBest, value);
            }
            if (rowBest > limit) return limit + 1;
            int[] spare = before == null ? new int[b.length() + 1] : before; before = previous; previous = current; current = spare;
        }
        return Math.min(previous[b.length()], limit + 1);
    }
    private Hit score(Doc doc, Variant variant) {
        int total = 0; int[] sectionScores = new int[doc.sections.size()];
        for (Term term : variant.terms) {
            int best = Math.max(120 * quality(doc.title, term) / 100, Math.max(30 * quality(doc.summary, term) / 100, 20 * quality(doc.context, term) / 100));
            for (String keyword : doc.keywords) {
                best = Math.max(best, 60 * quality(keyword, term) / 100);
                for (Form f : term.forms) if (f.kind == Form.TYPED && keyword.equals(f.text)) best = Math.max(best, 90 * f.percent / 100);
            }
            for (int i = 0; i < doc.sections.size(); i++) {
                Section s = doc.sections.get(i);
                int points = 40 * quality(s.titleNorm, term) / 100 + bodyPoints(s.textNorm, term);
                sectionScores[i] += points; best = Math.max(best, points);
            }
            if (best == 0) return null;
            total += best;
        }
        String phrase = variant.phrase;
        if (variant.terms.size() > 1) {
            if (doc.title.contains(phrase)) total += 150;
            else for (String k : doc.keywords) if (k.contains(phrase)) { total += 100; break; }
        } else if (doc.title.equals(phrase) || doc.keywords.contains(phrase)) total += 60;
        Section section = null; int sectionBest = 0;
        for (int i = 0; i < doc.sections.size(); i++) {
            Section s = doc.sections.get(i); int points = sectionScores[i];
            if (variant.terms.size() > 1 && points > 0 && s.textNorm.contains(phrase)) points += 25;
            if (points > sectionBest) { sectionBest = points; section = s; }
        }
        if (section != null && variant.terms.size() > 1 && section.textNorm.contains(phrase)) total += 25;
        String snippet = section == null ? doc.topic.summary : snippet(section, variant.terms);
        return new Hit(doc.topic, section == null ? -1 : section.blockIndex, section == null ? null : section.title, snippet.isEmpty() ? doc.topic.summary : snippet, Math.max(1, total * variant.percent / 100));
    }
    private static String snippet(Section section, List<Term> terms) {
        int at = Integer.MAX_VALUE, strongest = 0;
        for (Term term : terms) for (Form form : term.forms)
            for (int found = findWord(section.textNorm, form.text, 0); found >= 0; found = findWord(section.textNorm, form.text, found + 1)) {
                int q = quality(form, term, rest(section.textNorm, found + form.text.length()));
                if (q > strongest || q == strongest && q > 0 && found < at) { strongest = q; at = found; }
                if (q >= 85) break;
            }
        int start = at == Integer.MAX_VALUE ? 0 : Math.max(0, at - 50);
        // Cut at the same word gaps as before: textNorm cannot be used here, as it also has spaces for punctuation.
        String gaps = section.text.replace(CELL_GAP, ' ').replace(ROW_GAP, ' ');
        if (start > 0) { int space = gaps.indexOf(' ', start); if (space >= 0 && space < at) start = space + 1; }
        int end = Math.min(gaps.length(), start + 150);
        if (end < gaps.length()) { int space = gaps.lastIndexOf(' ', end); if (space > at) end = space; }
        return (start > 0 ? "…" : "") + readable(section.text.substring(start, end)).trim() + (end < gaps.length() ? "…" : "");
    }
    /**
     * Writes table cells as "a · b" and rows as "a · b | c · d", so a table does not read as one run of words.
     * The bar cannot be mistaken for the table's own text, which often has semicolons and dashes.
     */
    static String readable(String text) {
        if (text.indexOf(CELL_GAP) < 0 && text.indexOf(ROW_GAP) < 0) return text;
        StringBuilder out = new StringBuilder(text.length() + 24);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != CELL_GAP && c != ROW_GAP) { out.append(c); continue; }
            // Empty cells leave several gaps in a row: they show as one separator, a row break if any of them is one.
            boolean row = c == ROW_GAP;
            for (char next; i + 1 < text.length() && ((next = text.charAt(i + 1)) == CELL_GAP || next == ROW_GAP || next == ' '); i++) row |= next == ROW_GAP;
            while (out.length() > 0 && out.charAt(out.length() - 1) == ' ') out.setLength(out.length() - 1);
            // The no-break space keeps a separator on the line of the cell it closes.
            if (out.length() > 0 && i + 1 < text.length()) out.append(row ? "\u00A0| " : "\u00A0· ");
        }
        return out.toString();
    }
    public static String normalize(String text) {
        char[] out = new char[text.length()];
        for (int i = 0; i < out.length; i++) {
            char c = text.charAt(i);
            out[i] = Character.isLetterOrDigit(c) ? Character.toLowerCase(c) : c == '.' && i > 0 && i + 1 < out.length
                && Character.isDigit(text.charAt(i - 1)) && Character.isDigit(text.charAt(i + 1)) ? '.' : ' ';
        }
        return new String(out);
    }
    public static List<String> tokenize(String query) {
        Set<String> words = new LinkedHashSet<>();
        for (String word : normalize(query.trim()).split(" +")) {
            if (!word.isEmpty()) words.add(word.matches("s\\d+[a-z]{0,3}") ? word.substring(1) : word);
            if (words.size() == 8) break;
        }
        return new ArrayList<>(words);
    }
    public static int findWord(String text, String word, int from) {
        if (word.isEmpty()) return -1;
        int index = text.indexOf(word, from);
        while (index >= 0) {
            if (index == 0 || !Character.isLetterOrDigit(text.charAt(index - 1)) && !(text.charAt(index - 1) == '.' && Character.isDigit(word.charAt(0)))) return index;
            index = text.indexOf(word, index + 1);
        }
        return -1;
    }
    /** The letters and digits that continue a word from the given position. */
    private static String rest(String text, int from) {
        int end = from;
        while (end < text.length() && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '.' && end + 1 < text.length() && Character.isDigit(text.charAt(end + 1)))) end++;
        return text.substring(from, end);
    }
    /**
     * How well one occurrence matches, from 0 to 100. A complete word of the guide followed by letters that are not
     * an ending, such as "bee" in "beetle", is most likely another word and ranks below every real match.
     */
    private static int quality(Form form, Term term, String rest) {
        int q;
        if (form.kind == Form.TYPED) {
            if (rest.isEmpty()) q = 100;
            else if (form.text.length() < 2) q = 0;
            else if (form.text.length() > 2 && INFLECTIONS.contains(rest)) q = 85;
            else q = DERIVATIONS.contains(rest) || !term.complete ? 67 : 8;
        } else if (form.kind == Form.SINGULAR) q = rest.isEmpty() ? 95 : INFLECTIONS.contains(rest) ? 80 : 0;
        else q = ROOT_ENDINGS.contains(rest) ? 72 : 0;
        return q * form.percent / 100;
    }
    /** The best match of a query word anywhere in the text, from 0 to 100. */
    private static int quality(String text, Term term) {
        int best = 0;
        for (Form form : term.forms)
            for (int i = findWord(text, form.text, 0); i >= 0 && best < 100; i = findWord(text, form.text, i + 1))
                best = Math.max(best, quality(form, term, rest(text, i + form.text.length())));
        return best;
    }
    /** Points for a section body: more occurrences rank higher, and a weak match still counts as present. */
    private static int bodyPoints(String text, Term term) {
        int best = 0, strong = 0;
        for (Form form : term.forms)
            for (int i = findWord(text, form.text, 0); i >= 0; i = findWord(text, form.text, i + 1)) {
                int q = quality(form, term, rest(text, i + form.text.length()));
                best = Math.max(best, q); if (q >= 60 && strong < 5) strong++;
            }
        if (best == 0) return 0;
        return strong == 0 ? 1 : Math.max(1, (8 + strong * 2) * best / 100);
    }
}
