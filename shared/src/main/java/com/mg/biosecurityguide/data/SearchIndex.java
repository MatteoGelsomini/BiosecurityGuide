package com.mg.biosecurityguide.data;

import java.util.*;

/** Weighted prefix search with AND semantics and a destination section for each hit. */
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
        public final List<String> terms;
        public final List<Hit> topics;
        public final List<GlossaryEntry> glossary;
        Results(String query, List<String> terms, List<Hit> topics, List<GlossaryEntry> glossary) {
            this.query = query; this.terms = terms; this.topics = topics; this.glossary = glossary;
        }
        public boolean isEmpty() { return topics.isEmpty() && glossary.isEmpty(); }
    }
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
                    text.append(b.plainText()).append("  ");
                    appendIllustrationText(text, b, media);
                }
            }
            if (sectionTitle != null || text.length() > 0) sections.add(new Section(heading, sectionTitle, text.toString().trim()));
        }
    }
    private final List<Doc> docs = new ArrayList<>();
    private final List<GlossaryEntry> glossary;
    public SearchIndex(Library library) {
        GuideMedia media = null;
        try { media = GuideMedia.load(); } catch (java.io.IOException ignored) { }
        for (Topic t : library.bundle.topics) docs.add(new Doc(t, library, media));
        glossary = library.bundle.glossary;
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
        List<Hit> hits = new ArrayList<>(); List<GlossaryEntry> entries = new ArrayList<>();
        if (words.isEmpty()) return new Results(query, words, hits, entries);
        String phrase = String.join(" ", words);
        for (Doc doc : docs) { Hit hit = score(doc, words, phrase); if (hit != null) hits.add(hit); }
        hits.sort(Comparator.comparingInt((Hit h) -> -h.score).thenComparing(h -> h.topic.title));
        Map<GlossaryEntry, Integer> scores = new HashMap<>();
        for (GlossaryEntry entry : glossary) {
            int total = 0; String term = normalize(entry.term), abbr = normalize(entry.abbr);
            for (String word : words) {
                int s = Math.max(abbr.equals(word) ? 200 : 0, Math.max(matchScore(term, word, 120, 80), matchScore(abbr, word, 150, 90)));
                if (s == 0) { total = 0; break; } total += s;
            }
            if (total > 0) { scores.put(entry, total + (term.equals(phrase) ? 200 : 0)); entries.add(entry); }
        }
        entries.sort(Comparator.comparingInt((GlossaryEntry e) -> -scores.get(e)).thenComparing(e -> e.term));
        return new Results(query, words, new ArrayList<>(hits.subList(0, Math.min(40, hits.size()))), new ArrayList<>(entries.subList(0, Math.min(8, entries.size()))));
    }
    private static Hit score(Doc doc, List<String> words, String phrase) {
        int total = 0; int[] sectionScores = new int[doc.sections.size()];
        for (String word : words) {
            int best = Math.max(matchScore(doc.title, word, 120, 80), Math.max(matchScore(doc.summary, word, 30, 20), matchScore(doc.context, word, 20, 14)));
            for (String keyword : doc.keywords) best = Math.max(best, keyword.equals(word) ? 90 : matchScore(keyword, word, 60, 45));
            for (int i = 0; i < doc.sections.size(); i++) {
                Section s = doc.sections.get(i); int count = countMatches(s.textNorm, word, 5);
                int points = matchScore(s.titleNorm, word, 40, 28) + (count > 0 ? 8 + count * 2 : 0);
                sectionScores[i] += points; best = Math.max(best, points);
            }
            if (best == 0) return null;
            total += best;
        }
        if (words.size() > 1) {
            if (doc.title.contains(phrase)) total += 150;
            else for (String k : doc.keywords) if (k.contains(phrase)) { total += 100; break; }
        } else if (doc.title.equals(phrase) || doc.keywords.contains(phrase)) total += 60;
        Section section = null; int sectionBest = 0;
        for (int i = 0; i < doc.sections.size(); i++) {
            Section s = doc.sections.get(i); int points = sectionScores[i];
            if (words.size() > 1 && points > 0 && s.textNorm.contains(phrase)) points += 25;
            if (points > sectionBest) { sectionBest = points; section = s; }
        }
        if (section != null && words.size() > 1 && section.textNorm.contains(phrase)) total += 25;
        String snippet = section == null ? doc.topic.summary : snippet(section, words);
        return new Hit(doc.topic, section == null ? -1 : section.blockIndex, section == null ? null : section.title, snippet.isEmpty() ? doc.topic.summary : snippet, total);
    }
    private static String snippet(Section section, List<String> words) {
        int at = Integer.MAX_VALUE;
        for (String word : words) { int found = findWord(section.textNorm, word, 0); if (found >= 0) at = Math.min(at, found); }
        int start = at == Integer.MAX_VALUE ? 0 : Math.max(0, at - 50);
        if (start > 0) { int space = section.text.indexOf(' ', start); if (space >= 0 && space < at) start = space + 1; }
        int end = Math.min(section.text.length(), start + 150);
        if (end < section.text.length()) { int space = section.text.lastIndexOf(' ', end); if (space > at) end = space; }
        return (start > 0 ? "…" : "") + section.text.substring(start, end).trim() + (end < section.text.length() ? "…" : "");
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
    private static boolean whole(String text, String word, int index) {
        int end = index + word.length();
        if (end == text.length()) return true;
        char c = text.charAt(end);
        return !Character.isLetterOrDigit(c) && !(c == '.' && end + 1 < text.length() && Character.isDigit(text.charAt(end + 1)));
    }
    private static int matchScore(String text, String word, int whole, int prefix) {
        int best = 0;
        for (int i = findWord(text, word, 0); i >= 0; i = findWord(text, word, i + 1)) {
            if (whole(text, word, i)) return whole;
            if (word.length() > 1) best = prefix;
        }
        return best;
    }
    private static int countMatches(String text, String word, int max) {
        int count = 0;
        for (int i = findWord(text, word, 0); i >= 0 && count < max; i = findWord(text, word, i + 1)) if (word.length() > 2 || whole(text, word, i)) count++;
        return count;
    }
}
