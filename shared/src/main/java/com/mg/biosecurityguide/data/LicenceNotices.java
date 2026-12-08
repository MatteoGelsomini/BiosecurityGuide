package com.mg.biosecurityguide.data;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** User-facing names and exact, bundled legal text shared by both native interfaces. */
public final class LicenceNotices {
    private static final List<Notice> NOTICES = Collections.unmodifiableList(Arrays.asList(
        new Notice("mit", "MIT License", "Original application code and icons.", "clipboard", "LICENSE.txt"),
        new Notice("cc-by", "Creative Commons Attribution 4.0", "Original guide text and glossary, with attribution guidance and full legal terms.", "book", "CONTENT-LICENSE.txt"),
        new Notice("third-party", "Third-party notices", "Source attribution and notices for software included with the app.", "info", "THIRD_PARTY_NOTICES.txt"),
        new Notice("apache", "Apache License 2.0", "Licence terms for the Apache-licensed software dependencies.", "layers", "APACHE-2.0.txt"),
        new Notice("ofl", "SIL Open Font License 1.1", "Licence terms for the Roboto typeface bundled with the desktop app.", "book", "OFL-1.1.txt")
    ));

    private LicenceNotices() { }

    public static List<Notice> all() { return NOTICES; }

    /** Returns null for unknown IDs; no user input is used as a resource path. */
    public static Notice find(String id) {
        for (Notice notice : NOTICES) if (notice.id.equals(id)) return notice;
        return null;
    }

    /** Keeps existing internal notice links usable without displaying their filenames. */
    public static Notice forLegacyFile(String file) {
        if ("CC-BY-4.0.txt".equals(file)) return find("cc-by");
        for (Notice notice : NOTICES) if (notice.file.equals(file)) return notice;
        return null;
    }

    public static final class Notice {
        public final String id, title, description, icon;
        private final String file;

        private Notice(String id, String title, String description, String icon, String file) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.icon = icon;
            this.file = file;
        }

        /** Reads local resources only. The licence text is not parsed as Markdown or rewritten. */
        public String read() throws IOException {
            String notice = Library.notice(file);
            if (id.equals("cc-by")) {
                return notice + "\n\nFull legal terms — Creative Commons Attribution 4.0 International\n\n"
                    + Library.notice("CC-BY-4.0.txt");
            }
            return notice;
        }
    }
}
