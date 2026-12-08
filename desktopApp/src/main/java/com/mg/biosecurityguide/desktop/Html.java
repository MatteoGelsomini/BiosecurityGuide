package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import java.util.*;

/** Escaped, local-only HTML for Swing's text renderer, never a web engine. */
final class Html {
    private Html() { }
    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
    static String link(String target, String label) { return "<a href='" + escape(target) + "'>" + escape(label) + "</a>"; }
    /** Navigation link: bold and not underlined, for lists of destinations rather than running text. */
    static String action(String target, String label) { return "<a class='plain' href='" + escape(target) + "'>" + escape(label) + "</a>"; }
    static String highlight(String text, List<String> terms, boolean dark) {
        String normal = SearchIndex.normalize(text); boolean[] highlighted = new boolean[text.length()];
        for (String term : terms) for (int i = SearchIndex.findWord(normal, term, 0); i >= 0; i = SearchIndex.findWord(normal, term, i + 1)) {
            Arrays.fill(highlighted, i, Math.min(text.length(), i + term.length()), true);
        }
        StringBuilder out = new StringBuilder(); boolean active = false;
        for (int i = 0; i < text.length(); i++) {
            if (highlighted[i] != active) {
                out.append(highlighted[i] ? "<span style='background-color:" + (dark ? "#6b5200" : "#ffe08a") + "'>" : "</span>"); active = highlighted[i];
            }
            out.append(escape(text.substring(i, i + 1)));
        }
        if (active) out.append("</span>"); return out.toString();
    }
    static String inline(String source, List<String> terms, boolean dark) {
        StringBuilder out = new StringBuilder();
        for (Markdown.Inline part : Markdown.inline(source)) {
            String text = highlight(part.text, terms, dark);
            if (part.code) text = "<code>" + text + "</code>";
            if (part.italic) text = "<i>" + text + "</i>";
            if (part.bold) text = "<b>" + text + "</b>";
            if (part.target != null) text = "<a href='" + escape(part.target) + "'>" + text + "</a>";
            out.append(text);
        }
        return out.toString();
    }
    static String blocks(List<Markdown.Block> blocks, List<String> terms, boolean dark) {
        return blocks(blocks, terms, dark, 720);
    }
    static String blocks(List<Markdown.Block> blocks, List<String> terms, boolean dark, int imageWidth) {
        StringBuilder out = new StringBuilder();
        for (int index = 0; index < blocks.size(); index++) {
            Markdown.Block b = blocks.get(index);
            switch (b.kind) {
                case IMAGE:
                    out.append(illustration(b, dark, imageWidth)); break;
                case HEADING:
                    out.append("<a name='b").append(index).append("'></a><h").append(b.level).append('>')
                        .append(inline(b.text, terms, dark)).append("</h").append(b.level).append('>'); break;
                case PARAGRAPH: out.append("<p>").append(inline(b.text, terms, dark)).append("</p>"); break;
                case LIST:
                    out.append(b.ordered ? "<ol>" : "<ul>");
                    for (Markdown.Item item : b.items) {
                        out.append("<li").append(item.number == null ? "" : " value='" + item.number + "'").append('>').append(inline(item.text, terms, dark));
                        if (!item.children.isEmpty()) {
                            // Explicit numbers preserve mixed nested lists in the authored guide.
                            out.append("<ul>");
                            for (Markdown.Item child : item.children) out.append("<li>").append(child.number == null ? "" : child.number + ". ").append(inline(child.text, terms, dark)).append("</li>");
                            out.append("</ul>");
                        }
                        out.append("</li>");
                    }
                    out.append(b.ordered ? "</ol>" : "</ul>"); break;
                case TABLE:
                    out.append("<table class='data' width='100%' cellpadding='10' cellspacing='0'>");
                    for (int row = 0; row < b.rows.size(); row++) {
                        out.append("<tr>"); String cell = row == 0 ? "th" : "td";
                        for (String text : b.rows.get(row)) out.append('<').append(cell).append(" class='c' valign='top'>").append(inline(text, terms, dark)).append("</").append(cell).append('>');
                        out.append("</tr>");
                    }
                    out.append("</table>"); break;
                case CALLOUT:
                    // The class selects the accent of the callout; unknown labels fall back to the note style.
                    String kind = b.label.toLowerCase(Locale.ROOT);
                    if (!Arrays.asList("note", "important", "tip", "example").contains(kind)) kind = "note";
                    out.append("<div class='").append(kind).append("'><span class='").append(kind).append("'><b>").append(escape(b.label)).append("</b></span>")
                        .append(blocks(b.children, terms, dark, Math.max(180,imageWidth-48))).append("</div>"); break;
            }
        }
        return out.toString();
    }
    private static String illustration(Markdown.Block block, boolean dark, int available) {
        try {
            GuideMedia media = GuideMedia.load(); MediaAsset asset = media.find(block.target);
            if (asset == null) return "<p>Illustration unavailable: " + escape(block.text) + "</p>";
            // The picture sits inside a box, so it gives up that box's padding, and a little more for the renderer's rounding.
            int width = Math.min(asset.width, Math.max(180, available - 2 * GuideKit.BOX_PADDING - 4));
            int height = Math.max(1, Math.round((float) width * asset.height / asset.width));
            return "<div class='box'><p><a href='media:" + escape(asset.id) + "'><img src='" + escape(media.url(asset.id).toExternalForm())
                + "' width='" + width + "' height='" + height + "' border='0' alt='" + escape(block.text) + "'></a></p>"
                + "<p><b>" + escape(asset.title) + "</b><br>" + escape(asset.caption) + "</p>"
                + "<p class='small'>" + escape(asset.credit) + "<br>" + escape(asset.licence) + "</p>"
                + "<p>" + "<a class='plain' href='media:" + escape(asset.id) + "'>View full-size illustration</a></p></div>";
        } catch (java.io.IOException e) { return "<p>Illustration unavailable: " + escape(block.text) + "</p>"; }
    }
}
