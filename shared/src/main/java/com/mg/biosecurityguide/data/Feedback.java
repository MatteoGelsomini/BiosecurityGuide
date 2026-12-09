package com.mg.biosecurityguide.data;

/** Where a reader can report a problem or find a newer version. Both open in the browser, only when the reader asks. */
public final class Feedback {
    public static final String REPORT_URL = "https://github.com/MatteoGelsomini/BiosecurityGuide/issues/new/choose";
    public static final String RELEASES_URL = "https://github.com/MatteoGelsomini/BiosecurityGuide/releases/latest";
    public static final String SUPPORT_EMAIL = "support@matteogelsomini.com";
    public static final String REPORT_LABEL = "Report a correction";
    public static final String REPORT_HINT = "Found an error or an out-of-date rule? Report it on GitHub, or email " + SUPPORT_EMAIL
        + ". Give the guide title and the official source. Do not include personal, customer or consignment details.";
    private Feedback() { }
}
