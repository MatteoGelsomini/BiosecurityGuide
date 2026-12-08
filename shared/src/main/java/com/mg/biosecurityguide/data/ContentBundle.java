package com.mg.biosecurityguide.data;

import java.util.*;

/** Bundled content JSON model. */
public final class ContentBundle {
    public String version = "", commit = "development", snapshotDate = "";
    public List<Category> categories = new ArrayList<>();
    public List<Topic> topics = new ArrayList<>();
    public List<GlossaryEntry> glossary = new ArrayList<>();
}
