package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import java.io.IOException;
import java.util.*;

final class PageRenderer {
    private final Library library;
    private final UserStore user;
    private boolean dark;
    private int imageWidth = 720;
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
            title(body, "Saved for later", "Your bookmarks are kept on this device.");
            if (user.bookmarks.isEmpty()) body.append("<p>No bookmarks yet. Open a topic and choose Save topic.</p>");
            for (String id : user.bookmarks) { Topic t = library.topic(id); if (t != null) topicCard(body, t); }
        } else if (route.equals("glossary")) {
            title(body, "Glossary", library.bundle.glossary.size() + " terms and abbreviations. Use search to find a term quickly.");
            for (GlossaryEntry entry : library.bundle.glossary) glossary(body, entry);
        } else if (route.equals("sources")) {
            title(body, "Source documents", "Editions cited by this guide. External links open in your browser.");
            for (Map.Entry<Source, List<Topic>> entry : library.sources().entrySet()) {
                source(body, entry.getKey());
                body.append("<p class='muted'>Referenced by: ");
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
            out.append("<table width='100%' cellpadding='20' cellspacing='0' bgcolor='").append(Ui.hex(Ui.surface(dark))).append("'><tr><td>");
            glossary(out, entry);
            out.append("</td></tr></table><p style='margin:8px'></p>");
        }
        return document(out.toString());
    }
    private String document(String body) {
        int size = Math.round(14 * user.scale());
        return "<html><head><style>body {font-family:SansSerif;font-size:" + size + "pt;color:" + Ui.hex(Ui.foreground(dark))
            + ";background:" + Ui.hex(Ui.background(dark)) + ";margin:28px;}"
            + "h1 {font-size:25pt;margin-top:8px;margin-bottom:14px;} h2 {font-size:19pt;margin-top:26px;} h3 {font-size:15pt;margin-top:5px;margin-bottom:12px;}"
            + "p {margin-top:10px;margin-bottom:16px;} a {color:" + Ui.hex(Ui.accent(dark)) + ";}"
            + ".muted {color:" + Ui.hex(Ui.muted(dark)) + ";} .data {border-color:" + Ui.hex(Ui.line(dark))
            + ";} li {margin-bottom:7px;} th {text-align:left;} code {font-family:Monospaced;}"
            + "</style></head><body>" + body + "</body></html>";
    }
    private void title(StringBuilder out, String title, String subtitle) {
        out.append("<p class='muted'>BIOSECURITY GUIDE &nbsp; / &nbsp; OFFLINE REFERENCE</p><h1>").append(Html.escape(title)).append("</h1><p class='muted'>").append(Html.escape(subtitle)).append("</p>");
    }
    private void card(StringBuilder out, String target, String title, String text, String detail) {
        out.append("<table width='100%' cellpadding='16' cellspacing='0' bgcolor='").append(dark ? "#171c1a" : "#ffffff")
            .append("'><tr><td><b>").append(Html.link(target, title)).append("</b><p>").append(Html.highlight(text, terms, dark)).append("</p>");
        if (!detail.isEmpty()) out.append("<span class='muted'>").append(Html.escape(detail)).append("</span>");
        out.append("</td></tr></table><p style='margin:4px'></p>");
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
            out.append(Html.link("action:clear-recents", "Clear recent history"));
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
        Topic t = library.topic(id); if (t == null) { title(out, "Topic not found", "This topic is not in this edition."); return; }
        title(out, t.title, t.summary);
        Category c = library.category(t.category);
        if (c != null) out.append(Html.link("category:" + c.id, c.title)).append(" &nbsp; · &nbsp; ");
        out.append(Html.link("action:bookmark:" + id, user.isBookmarked(id) ? "Remove bookmark" : "Save topic"));
        List<Markdown.Block> blocks = Markdown.parse(t.body);
        out.append("<h3>On this page</h3><ul>");
        for (int i = 0; i < blocks.size(); i++) if (blocks.get(i).kind == Markdown.Kind.HEADING)
            out.append("<li>").append(Html.link("#b" + i, Markdown.stripInline(blocks.get(i).text))).append("</li>");
        out.append("</ul>").append(Html.blocks(blocks, terms, dark, imageWidth));
        if (!t.related.isEmpty()) {
            out.append("<h2>Related topics</h2>");
            for (String related : t.related) { Topic r = library.topic(related); if (r != null) topicCard(out, r); }
        }
        out.append("<h2>Sources and attribution</h2>"); for (Source s : t.sources) source(out, s);
    }
    private void source(StringBuilder out, Source s) {
        out.append("<h3>").append(Html.escape(s.title)).append("</h3><p>").append(Html.escape(s.publisher)).append("<br>")
            .append(Html.escape(s.edition())).append("<br>").append(Html.escape(s.licence)).append("<br><span class='muted'>")
            .append(Html.escape(s.file)).append("</span></p>");
        if (!s.url.isEmpty()) out.append(Html.link(s.url, "Open official source ↗"));
    }
    private void glossary(StringBuilder out, GlossaryEntry e) {
        out.append("<h3>").append(Html.escape(e.term)).append(e.abbr.isEmpty() ? "" : " (" + Html.escape(e.abbr) + ")")
            .append("</h3><p>").append(Html.inline(e.definition, terms, dark)).append("</p><p class='muted'>").append(Html.escape(e.source)).append("</p>");
        if (!e.topics.isEmpty()) out.append("<p><b>Related guides</b></p>");
        for (String id : e.topics) { Topic t = library.topic(id); if (t != null) out.append(Html.link("topic:" + id, t.title)).append(" &nbsp; "); }
    }
    private void search(StringBuilder out, SearchIndex.Results results) {
        title(out, "Search the guide", results == null ? "Searching…" : "Results for “" + results.query + "”");
        if (results == null) return;
        if (results.terms.isEmpty()) { out.append("<p>Enter a topic, class number or term, such as s77g, fumigation or class 2.4.1.</p>"); return; }
        if (results.isEmpty()) { out.append("<p>No matches. Try fewer words or another abbreviation.</p>"); return; }
        for (SearchIndex.Hit hit : results.topics) card(out, "topic:" + hit.topic.id + "#b" + hit.blockIndex, hit.topic.title, hit.snippet, hit.sectionTitle == null ? hit.topic.group : "Section: " + hit.sectionTitle);
        if (!results.glossary.isEmpty()) { out.append("<h2>Glossary matches</h2>"); for (GlossaryEntry e : results.glossary) glossary(out, e); }
    }
    private void about(StringBuilder out) {
        title(out, "About this guide", "An independent, offline reference by MatteoGelsomini.");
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
