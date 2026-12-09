package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import java.io.IOException;
import java.util.*;

final class PageRenderer {
    private final Library library;
    private final UserStore user;
    private boolean dark;
    private int imageWidth = 720;
    /** False while the window shows the section list beside the column instead of at the top of the guide. */
    boolean inlineContents = true;
    private List<String> terms = Collections.emptyList();
    PageRenderer(Library library, UserStore user) { this.library = library; this.user = user; }
    String render(String route, SearchIndex.Results results, boolean dark, List<String> highlights) {
        return render(route, results, dark, highlights, 720);
    }
    String render(String route, SearchIndex.Results results, boolean dark, List<String> highlights, int availableImageWidth) {
        imageWidth = availableImageWidth;
        this.dark = dark; terms = highlights;
        StringBuilder body = new StringBuilder();
        if (route.equals("home")) home(body);
        else if (route.startsWith("category:")) category(body, route.substring(9));
        else if (route.startsWith("topic:")) topic(body, route.substring(6).split("#")[0]);
        else if (route.equals("search")) search(body, results);
        else if (route.equals("bookmarks")) {
            title(body, "Saved guides", "Saved guides stay on this device, ready when you need them.");
            if (user.bookmarks.isEmpty()) body.append("<p>No saved guides yet. Open a guide and choose Save guide to keep it here.</p>");
            for (String id : user.bookmarks) { Topic t = library.topic(id); if (t != null) topicCard(body, t); }
        } else if (route.equals("glossary")) {
            title(body, "Glossary", library.bundle.glossary.size() + " terms and abbreviations. Use search to find a term quickly.");
            for (GlossaryEntry entry : library.bundle.glossary) glossaryCard(body, entry);
        } else if (route.equals("sources")) {
            title(body, "Source documents", "Editions cited by this guide. External links open in your browser.");
            for (Map.Entry<Source, List<Topic>> entry : library.sources().entrySet()) {
                source(body, entry.getKey());
                body.append("<p class='small' style='margin-top:0;margin-bottom:22px'>Referenced by: ");
                for (Topic t : entry.getValue()) body.append(Html.link("topic:" + t.id, t.title)).append(" &nbsp; ");
                body.append("</p>");
            }
        } else if (route.startsWith("notice:")) {
            LicenceNotices.Notice notice = LicenceNotices.forLegacyFile(route.substring(7));
            title(body, notice == null ? "Notice unavailable" : notice.title, "Included in the app · Available offline");
            try { if (notice != null) body.append("<p>").append(Html.escape(notice.read()).replace("\n", "<br>")).append("</p>"); }
            catch (IOException e) { body.append("<p>Notice could not be loaded.</p>"); }
        } else about(body);
        if (user.error() != null) body.append("<p><b>").append(Html.escape(user.error())).append("</b></p>");
        return document(body.toString());
    }
    String renderGlossary(List<GlossaryEntry> entries, boolean dark, String query) {
        this.dark = dark; this.terms = Arrays.asList(SearchIndex.normalize(query).trim().split("\\s+"));
        StringBuilder out = new StringBuilder();
        if (entries.isEmpty()) out.append("<h2>No matching terms</h2><p>Try fewer words or choose another category or topic group.</p>");
        for (GlossaryEntry entry : entries) {
            glossaryCard(out, entry);
        }
        return document(out.toString());
    }
    private String document(String body) {
        float scale = user.scale();
        String fg = Ui.hex(Ui.foreground(dark)), muted = Ui.hex(Ui.muted(dark)), accent = Ui.hex(Ui.accent(dark)), line = Ui.hex(Ui.line(dark));
        // Swing's HTML 3.2 renderer: only the CSS it is known to honour. The pane itself supplies the page margins.
        return "<html><head><style>body {font-family:'" + Ui.family() + "';font-size:" + px(15, scale) + ";color:" + fg
            + ";background:" + Ui.hex(Ui.background(dark)) + ";margin:0;}"
            + "h1 {font-size:" + px(30, scale) + ";margin-top:6px;margin-bottom:8px;} h2 {font-size:" + px(21, scale) + ";margin-top:34px;margin-bottom:8px;}"
            + "h3 {font-size:" + px(16, scale) + ";margin-top:20px;margin-bottom:6px;} h4 {font-size:" + px(15, scale) + ";margin-top:16px;margin-bottom:4px;}"
            + "p {margin-top:8px;margin-bottom:12px;} a {color:" + accent + ";} a.plain {text-decoration:none;font-weight:bold;} a.toc {text-decoration:none;}"
            + ".muted {color:" + muted + ";} .small {color:" + muted + ";font-size:" + px(13, scale) + ";}"
            + "p.over {font-size:11pt;font-weight:bold;color:" + accent + ";margin-top:0;margin-bottom:2px;}"
            + "p.lead {font-size:" + px(17, scale) + ";color:" + muted + ";margin-top:0;margin-bottom:14px;}"
            + "p.tight {margin-top:0;margin-bottom:4px;} p.gap {margin-top:0;margin-bottom:0;font-size:6pt;}"
            // Boxes and callouts are painted by GuideKit; the sheet gives them room only.
            + "div.box {padding-top:18pt;padding-bottom:18pt;padding-left:" + GuideKit.BOX_PADDING + "pt;padding-right:" + GuideKit.BOX_PADDING + "pt;margin-top:0;margin-bottom:0;}"
            + callout("note", Ui.accent(dark)) + callout("tip", Ui.accent(dark))
            + callout("important", Ui.amber(dark)) + callout("example", Ui.muted(dark))
            + "th.c {border-bottom:2px solid " + Ui.hex(Ui.control(dark)) + ";text-align:left;color:" + muted + ";font-size:" + px(13, scale) + ";}"
            + "td.c {border-bottom:1px solid " + line + ";}"
            + "ul {margin-left:24px;} ol {margin-left:28px;} li {margin-bottom:6px;}"
            + "code {font-family:Monospaced;background-color:" + Ui.hex(Ui.hover(dark)) + ";}"
            + "</style></head><body>" + body + "</body></html>";
    }
    private static String px(int size, float scale) { return Math.round(size * scale) + "pt"; }
    private static String callout(String kind, java.awt.Color ink) {
        return "div." + kind + " {padding-top:14pt;padding-bottom:14pt;padding-left:26pt;padding-right:22pt;margin-top:" + GuideKit.CALLOUT_MARGIN
            + "pt;margin-bottom:" + GuideKit.CALLOUT_MARGIN + "pt;}"
            + "span." + kind + " {color:" + Ui.hex(ink) + ";}";
    }
    private void title(StringBuilder out, String title, String subtitle) { title(out, "BIOSECURITY GUIDE &nbsp;·&nbsp; OFFLINE REFERENCE", title, subtitle); }
    private void title(StringBuilder out, String overline, String title, String subtitle) {
        out.append("<p class='over'>").append(overline).append("</p><h1>").append(Html.escape(title)).append("</h1><p class='lead'>").append(Html.escape(subtitle)).append("</p>");
    }
    private void card(StringBuilder out, String target, String title, String text, String detail) {
        out.append("<div class='box'><p class='tight'>").append(Html.action(target, title)).append("</p><p class='tight'>").append(Html.highlight(text, terms, dark)).append("</p>");
        if (!detail.isEmpty()) out.append("<p class='small' style='margin-top:6px;margin-bottom:0'>").append(Html.escape(detail)).append("</p>");
        out.append("</div><p class='gap'>&nbsp;</p>");
    }
    private void topicCard(StringBuilder out, Topic t) {
        Category c = library.category(t.category); card(out, "topic:" + t.id, t.title, t.summary, c == null ? t.group : c.title + " · " + t.group);
    }
    private void home(StringBuilder out) {
        title(out, "Know what moves with your goods.", "A practical reference for Australian biosecurity, approved arrangements and customs storage.");
        out.append("<p>Search an issue, class number or abbreviation above. The entire guide is available offline.</p><h2>Browse the guide</h2>");
        for (Category c : library.bundle.categories) card(out, "category:" + c.id, c.title, c.description, library.topicsIn(c.id).size() + " topics");
        if (!user.recents.isEmpty()) {
            out.append("<h2>Recently viewed</h2>");
            for (String id : user.recents) { Topic t = library.topic(id); if (t != null) topicCard(out, t); }
            out.append(Html.action("action:clear-recents", "Clear recent history"));
        }
        out.append("<p class='muted'>Independent reference. Check the applicable directions and source edition before acting.</p>");
    }
    private void category(StringBuilder out, String id) {
        Category c = library.category(id); if (c == null) { title(out, "Category not found", "Return to the guide."); return; }
        title(out, c.title, c.description); String group = null;
        for (Topic t : library.topicsIn(id)) {
            if (!t.group.equals(group)) { group = t.group; out.append("<h2>").append(Html.escape(group)).append("</h2>"); }
            topicCard(out, t);
        }
    }
    private void topic(StringBuilder out, String id) {
        Topic t = library.topic(id); if (t == null) { title(out, "Guide not found", "This guide is not in this edition."); return; }
        Category c = library.category(t.category);
        title(out, (c == null ? "" : Html.escape(c.title.toUpperCase(Locale.ROOT)) + " &nbsp;·&nbsp; ") + Html.escape(t.group.toUpperCase(Locale.ROOT)), t.title, t.summary);
        out.append("<p>");
        if (c != null) out.append(Html.action("category:" + c.id, c.title)).append(" &nbsp;&nbsp;·&nbsp;&nbsp; ");
        out.append(Html.action("action:bookmark:" + id, user.isBookmarked(id) ? "Remove from saved" : "Save guide")).append("</p>");
        List<Markdown.Block> blocks = Markdown.parse(t.body);
        if (inlineContents) {
            out.append("<div class='box'><p class='over'>ON THIS PAGE</p><p style='margin-top:8px;margin-bottom:0'>"); boolean first = true;
            for (int i = 0; i < blocks.size(); i++) if (blocks.get(i).kind == Markdown.Kind.HEADING) {
                if (!first) out.append("<br>"); first = false;
                if (blocks.get(i).level > 2) out.append("&nbsp;&nbsp;&nbsp;&nbsp;");
                out.append("<a class='toc' href='#b").append(i).append("'>").append(Html.escape(Markdown.stripInline(blocks.get(i).text))).append("</a>");
            }
            out.append("</p></div>");
        }
        out.append(Html.blocks(blocks, terms, dark, imageWidth));
        if (!t.related.isEmpty()) {
            out.append("<h2>Related guides</h2>");
            for (String related : t.related) { Topic r = library.topic(related); if (r != null) topicCard(out, r); }
        }
        out.append("<h2>Sources and attribution</h2>"); for (Source s : t.sources) source(out, s);
        out.append("<p class='small' style='margin-top:18px'>").append(Html.escape(Feedback.REPORT_HINT)).append("</p><p style='margin-top:4px'>")
            .append(Html.action(Feedback.REPORT_URL, Feedback.REPORT_LABEL)).append(" <font face='SansSerif' color='").append(Ui.hex(Ui.accent(dark))).append("'>↗</font></p>");
    }
    private void source(StringBuilder out, Source s) {
        out.append("<div class='box'><p class='tight'><b>").append(Html.escape(s.title)).append("</b></p><p class='tight'>").append(Html.escape(s.publisher)).append("<br>")
            .append(Html.escape(s.edition())).append("<br>").append(Html.escape(s.licence)).append("</p><p class='small' style='margin-top:4px;margin-bottom:0'>")
            .append(Html.escape(s.file)).append("</p>");
        sourceLink(out, s.url, "Open cited edition");
        sourceLink(out, s.currentUrl, "Check current official information");
        out.append("</div><p class='gap'>&nbsp;</p>");
    }
    private void sourceLink(StringBuilder out, String url, String label) {
        if (url.isEmpty()) return;
        out.append("<p style='margin-top:8px;margin-bottom:0'>").append(Html.action(url, label))
            // The arrow is not in the bundled typeface, so it is set in the system one.
            .append(" <font face='SansSerif' color='").append(Ui.hex(Ui.accent(dark))).append("'>↗</font></p>");
    }
    private void glossaryCard(StringBuilder out, GlossaryEntry e) {
        out.append("<div class='box'>"); glossary(out, e); out.append("</div><p class='gap'>&nbsp;</p>");
    }
    private void glossary(StringBuilder out, GlossaryEntry e) {
        out.append("<h3 style='margin-top:0'>").append(Html.escape(e.term)).append(e.abbr.isEmpty() ? "" : " <span class='note'>(" + Html.escape(e.abbr) + ")</span>")
            .append("</h3><p class='tight'>").append(Html.inline(e.definition, terms, dark)).append("</p><p class='small' style='margin-top:6px;margin-bottom:0'>").append(Html.escape(e.source)).append("</p>");
        if (!e.topics.isEmpty()) out.append("<p class='over' style='margin-top:12px'>RELATED GUIDES</p><p style='margin-top:4px;margin-bottom:0'>");
        boolean first = true;
        for (String id : e.topics) { Topic t = library.topic(id); if (t != null) { if (!first) out.append("<br>"); first = false; out.append(Html.action("topic:" + id, t.title)); } }
        if (!e.topics.isEmpty()) out.append("</p>");
    }
    private void search(StringBuilder out, SearchIndex.Results results) {
        title(out, "Search the guide", results == null ? "Searching…" : results.corrected == null ? "Results for “" + results.query + "”"
            : "No results for “" + results.query + "”. Showing results for “" + results.corrected + "”.");
        if (results == null) return;
        if (results.terms.isEmpty()) { out.append("<p>Enter a topic, class number or term, such as s77g, fumigation or class 2.4.1.</p>"); return; }
        if (results.isEmpty()) { out.append("<p>No matches. Try fewer words or another abbreviation.</p>"); return; }
        for (SearchIndex.Hit hit : results.topics) card(out, "topic:" + hit.topic.id + "#b" + hit.blockIndex, hit.topic.title, hit.snippet, hit.sectionTitle == null ? hit.topic.group : "Section: " + hit.sectionTitle);
        if (!results.glossary.isEmpty()) { out.append("<h2>Glossary matches</h2>"); for (GlossaryEntry e : results.glossary) glossaryCard(out, e); }
    }
    private void about(StringBuilder out) {
        title(out, "About this guide", "An independent, offline reference by Matteo Gelsomini.");
        out.append("<p>Version ").append(Html.escape(library.bundle.version)).append(" · Content assembled ").append(Html.escape(library.bundle.snapshotDate))
            .append("<br>Build ").append(Html.escape(library.bundle.commit)).append("</p><p>").append(library.bundle.topics.size()).append(" topics · ")
            .append(library.bundle.glossary.size()).append(" glossary entries · ").append(library.bundle.categories.size()).append(" categories.</p>")
            .append("<h2>Scope and source editions</h2><p>This is not an official government product. Some AA pages are scope overviews, not complete operational checklists. Source editions vary, including older customs manuals. The assembly date does not establish that every rule is current. Follow the applicable directions and approval conditions.</p>")
            .append(Html.link("sources", "All source documents"))
            .append("<h2>Offline and private</h2><p>No account, server, telemetry or background updates. External source links open in your browser. Install a newer version to update the guide; bookmarks and preferences stay local.</p>")
            .append("<h2>Licences</h2><p>Original code: MIT. Original guide text: CC BY 4.0. Source documents retain their own licences and exclusions.</p>");
        for (LicenceNotices.Notice notice : LicenceNotices.all()) out.append("<p>").append(Html.link("about#licence:" + notice.id, notice.title)).append("</p>");
    }
}
