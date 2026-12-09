package com.mg.biosecurityguide.data;

import java.util.*;
import java.util.regex.*;

/** Small, deterministic Markdown subset shared by Swing and native Android Views. */
public final class Markdown {
    private Markdown() { }
    public enum Kind { HEADING, PARAGRAPH, LIST, TABLE, CALLOUT, IMAGE }
    public static final class Block {
        public final Kind kind;
        public String text = "", label = "Note";
        public String target = "";
        public int level = 2;
        public boolean ordered;
        public final List<Item> items = new ArrayList<>();
        public final List<List<String>> rows = new ArrayList<>();
        public final List<Block> children = new ArrayList<>();
        Block(Kind kind, String text) { this.kind = kind; this.text = text; }
        public String plainText() { return plainText(' ', ' '); }
        /**
         * The same text with one chosen character between the cells of a table row and another between its rows,
         * where {@link #plainText()} has a space. Both results have the same length, so a position in one is a
         * position in the other.
         */
        public String plainText(char cellGap, char rowGap) {
            StringBuilder out = new StringBuilder(stripInline(text));
            for (Item item : items) {
                out.append(' ').append(stripInline(item.text));
                for (Item child : item.children) out.append(' ').append(stripInline(child.text));
            }
            for (int r = 0; r < rows.size(); r++) for (int c = 0; c < rows.get(r).size(); c++)
                out.append(c > 0 ? cellGap : r > 0 ? rowGap : ' ').append(stripInline(rows.get(r).get(c)));
            for (Block b : children) out.append(' ').append(b.plainText(cellGap, rowGap));
            // An empty first or last cell leaves a gap at an end: it is trimmed like the space it stands for.
            int start = 0, end = out.length();
            while (start < end && blank(out.charAt(start), cellGap, rowGap)) start++;
            while (end > start && blank(out.charAt(end - 1), cellGap, rowGap)) end--;
            return out.substring(start, end);
        }
        private static boolean blank(char c, char cellGap, char rowGap) { return c <= ' ' || c == cellGap || c == rowGap; }
    }
    public static final class Item {
        public String text;
        public final Integer number;
        public final List<Item> children = new ArrayList<>();
        Item(String text, Integer number) { this.text = text; this.number = number; }
    }
    public static final class Inline {
        public final String text, target;
        public final boolean bold, italic, code;
        Inline(String text, boolean bold, boolean italic, boolean code, String target) {
            this.text = text; this.bold = bold; this.italic = italic; this.code = code; this.target = target;
        }
    }
    private static final Pattern ORDERED = Pattern.compile("^(\\d+)[.)]\\s+(.*)$");
    private static final Pattern IMAGE = Pattern.compile("^!\\[([^\\]\\r\\n]+)\\]\\(media:([a-z0-9]+(?:-[a-z0-9]+)*)\\)$");
    private static final Pattern BULLET = Pattern.compile("^[-*•]\\s+(.*)$");
    private static final Pattern DIVIDER = Pattern.compile("^\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)*\\|?$");
    private static boolean listLine(String s) { return ORDERED.matcher(s).matches() || BULLET.matcher(s).matches(); }
    private static boolean startsBlock(String s) { return s.startsWith("#") || s.startsWith(">") || s.startsWith("|") || IMAGE.matcher(s).matches() || listLine(s); }
    public static List<Block> parse(String source) {
        String[] lines = source.replace("\r\n", "\n").replace('\t', ' ').split("\n", -1);
        List<Block> blocks = new ArrayList<>();
        int i = 0;
        while (i < lines.length) {
            String t = lines[i].trim();
            if (t.isEmpty()) { i++; continue; }
            Matcher image = IMAGE.matcher(t);
            if (image.matches()) {
                Block b = new Block(Kind.IMAGE, image.group(1)); b.target = image.group(2); blocks.add(b); i++;
            } else if (t.startsWith("#")) {
                int level = 0; while (level < t.length() && t.charAt(level) == '#') level++;
                Block b = new Block(Kind.HEADING, t.substring(level).trim().replaceAll("#+$", "").trim());
                b.level = Math.min(3, Math.max(2, level)); blocks.add(b); i++;
            } else if (t.startsWith(">")) {
                StringBuilder quote = new StringBuilder();
                while (i < lines.length && lines[i].trim().startsWith(">")) quote.append(lines[i++].trim().substring(1).replaceFirst("^ ", "")).append('\n');
                String body = quote.toString().trim();
                Matcher m = Pattern.compile("^\\*\\*(Note|Important|Tip|Example|Warning)\\s*:?\\*\\*\\s*:?\\s*", Pattern.CASE_INSENSITIVE).matcher(body);
                Block b = new Block(Kind.CALLOUT, "");
                if (m.find()) {
                    String label = m.group(1).toLowerCase(Locale.ROOT);
                    b.label = label.equals("warning") ? "Important" : Character.toUpperCase(label.charAt(0)) + label.substring(1);
                    body = body.substring(m.end());
                }
                b.children.addAll(parse(body)); blocks.add(b);
            } else if (t.startsWith("|") && i + 1 < lines.length && DIVIDER.matcher(lines[i + 1].trim()).matches()) {
                Block b = new Block(Kind.TABLE, ""); b.rows.add(splitRow(t)); i += 2;
                while (i < lines.length && lines[i].trim().startsWith("|")) {
                    List<String> row = splitRow(lines[i++].trim());
                    while (row.size() < b.rows.get(0).size()) row.add("");
                    b.rows.add(new ArrayList<>(row.subList(0, b.rows.get(0).size())));
                }
                blocks.add(b);
            } else if (listLine(t)) {
                Block b = new Block(Kind.LIST, ""); b.ordered = ORDERED.matcher(t).matches();
                while (i < lines.length) {
                    String raw = lines[i], line = raw.trim();
                    if (line.isEmpty()) {
                        if (i + 1 < lines.length && listLine(lines[i + 1].trim())) { i++; continue; }
                        break;
                    }
                    int indent = raw.indexOf(line);
                    Matcher number = ORDERED.matcher(line), bullet = BULLET.matcher(line);
                    boolean numbered = number.matches(), bulleted = bullet.matches();
                    if (numbered || bulleted) {
                        Integer n = null;
                        if (numbered) try { n = Integer.valueOf(number.group(1)); } catch (NumberFormatException ignored) { }
                        Item item = new Item(numbered ? number.group(2) : bullet.group(1), n);
                        if (indent >= 2 && !b.items.isEmpty()) b.items.get(b.items.size() - 1).children.add(item);
                        else if (b.ordered == numbered) b.items.add(item);
                        else break;
                    } else if (startsBlock(line) || b.items.isEmpty()) break;
                    else {
                        Item last = b.items.get(b.items.size() - 1);
                        if (indent >= 4 && !last.children.isEmpty()) last = last.children.get(last.children.size() - 1);
                        last.text += " " + line;
                    }
                    i++;
                }
                blocks.add(b);
            } else {
                StringBuilder body = new StringBuilder(t); i++;
                while (i < lines.length && !lines[i].trim().isEmpty() && !startsBlock(lines[i].trim())) body.append(' ').append(lines[i++].trim());
                blocks.add(new Block(Kind.PARAGRAPH, body.toString()));
            }
        }
        return blocks;
    }
    private static List<String> splitRow(String line) {
        String inner = line.startsWith("|") ? line.substring(1) : line;
        if (inner.endsWith("|") && !inner.endsWith("\\|")) inner = inner.substring(0, inner.length() - 1);
        List<String> cells = new ArrayList<>(); StringBuilder cell = new StringBuilder(); boolean code = false;
        for (int i = 0; i < inner.length(); i++) {
            char c = inner.charAt(i);
            if (c == '\\' && i + 1 < inner.length() && inner.charAt(i + 1) == '|') { cell.append('|'); i++; }
            else if (c == '`') { code = !code; cell.append(c); }
            else if (c == '|' && !code) { cells.add(cell.toString().trim()); cell.setLength(0); }
            else cell.append(c);
        }
        cells.add(cell.toString().trim()); return cells;
    }
    public static List<Inline> inline(String source) {
        List<Inline> out = new ArrayList<>(); inlineInto(source, false, false, null, out); return out;
    }
    private static void inlineInto(String source, boolean bold, boolean italic, String target, List<Inline> out) {
        StringBuilder plain = new StringBuilder();
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            if (c == '\\' && i + 1 < source.length() && "*_`[]()|\\".indexOf(source.charAt(i + 1)) >= 0) { plain.append(source.charAt(i + 1)); i += 2; continue; }
            int end = -1, length = 1;
            if (c == '`') end = source.indexOf('`', i + 1);
            else if (c == '[' && target == null) {
                int close = bracketClose(source, i);
                if (close > i && close + 1 < source.length() && source.charAt(close + 1) == '(') {
                    int paren = source.indexOf(')', close + 2);
                    if (paren > 0) {
                        flush(plain, bold, italic, target, out);
                        inlineInto(source.substring(i + 1, close), bold, italic, source.substring(close + 2, paren).trim(), out);
                        i = paren + 1; continue;
                    }
                }
            } else if (source.startsWith("**", i)) { length = 2; end = source.indexOf("**", i + 2); }
            else if ((c == '*' || c == '_') && i + 1 < source.length() && !Character.isWhitespace(source.charAt(i + 1))
                    && source.charAt(i + 1) != c && (i == 0 || !Character.isLetterOrDigit(source.charAt(i - 1)))) {
                for (int k = i + 1; k < source.length(); k++) {
                    if (source.charAt(k) == c && !Character.isWhitespace(source.charAt(k - 1))
                        && (k + 1 == source.length() || !Character.isLetterOrDigit(source.charAt(k + 1)))
                        && !(c == '*' && (source.charAt(k - 1) == '*' || k + 1 < source.length() && source.charAt(k + 1) == '*'))) { end = k; break; }
                }
            }
            if (end > i + length - 1) {
                flush(plain, bold, italic, target, out);
                String inside = source.substring(i + length, end);
                if (c == '`') out.add(new Inline(inside, bold, italic, true, target));
                else inlineInto(inside, bold || length == 2, italic || length == 1, target, out);
                i = end + length;
            } else { plain.append(c); i++; }
        }
        flush(plain, bold, italic, target, out);
    }
    private static void flush(StringBuilder plain, boolean bold, boolean italic, String target, List<Inline> out) {
        if (plain.length() != 0) { out.add(new Inline(plain.toString(), bold, italic, false, target)); plain.setLength(0); }
    }
    private static int bracketClose(String s, int start) {
        int depth = 0;
        for (int i = start; i < s.length(); i++) {
            if (s.charAt(i) == '[') depth++;
            if (s.charAt(i) == ']' && --depth == 0) return i;
        }
        return -1;
    }
    public static String stripInline(String s) {
        StringBuilder out = new StringBuilder(); for (Inline part : inline(s)) out.append(part.text); return out.toString();
    }
}
