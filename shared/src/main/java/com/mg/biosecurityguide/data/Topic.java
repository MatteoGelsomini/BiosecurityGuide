package com.mg.biosecurityguide.data;

import java.util.*;

/** Bundled content JSON model. */
public final class Topic {
    public String id = "", title = "", category = "", group = "", summary = "", body = "";
    public int order;
    public List<String> keywords = new ArrayList<>(), related = new ArrayList<>();
    public List<Source> sources = new ArrayList<>();
    /** True for an AA class page that summarises scope only; such pages carry the row "Coverage here | Scope overview". */
    public boolean isScopeOverview() { return body.contains("| Coverage here | Scope overview |"); }
}
