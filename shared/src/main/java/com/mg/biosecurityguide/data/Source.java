package com.mg.biosecurityguide.data;

import java.util.*;

/** Bundled content JSON model. */
public final class Source {
    public String title = "", publisher = "", version = "", date = "", url = "", currentUrl = "", licence = "", file = "";
    public String identity() {
        return (file.isEmpty() ? publisher + "|" + title : file).trim().toLowerCase(Locale.ROOT) + "|" + version + "|" + date;
    }
    public String edition() {
        String v = !version.isEmpty() && Character.isDigit(version.charAt(0)) ? "Version " + version : version;
        String editionDate = date.isEmpty() ? "Edition date unavailable" : date;
        return v.isEmpty() ? editionDate : v + " · " + editionDate;
    }
}
