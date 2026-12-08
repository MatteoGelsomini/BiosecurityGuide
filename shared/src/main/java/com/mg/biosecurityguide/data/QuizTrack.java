package com.mg.biosecurityguide.data;

import java.util.*;

/** The three distinct study modules, separate from the guide's browsing categories. */
public final class QuizTrack {
    public final String id, title, description;
    public final List<String> categories;
    private QuizTrack(String id, String title, String description, String... categories) {
        this.id = id; this.title = title; this.description = description;
        this.categories = Collections.unmodifiableList(Arrays.asList(categories));
    }
    private static final List<QuizTrack> ALL = Collections.unmodifiableList(Arrays.asList(
        new QuizTrack("general-biosecurity-awareness", "General Biosecurity Awareness",
            "Biosecurity fundamentals, control and release, and awareness of hitchhiker pests.", "basics", "pests"),
        new QuizTrack("aa-classes", "AA Classes",
            "Approved arrangements, accredited-person responsibilities, class conditions, treatments and records.",
            "aa-program", "aa-classes", "treatments", "records"),
        new QuizTrack("sections-77g-79", "Sections 77G & 79",
            "Customs depot and warehouse licences, goods handling, movements and cargo reporting.", "customs")
    ));
    public static List<QuizTrack> all() { return ALL; }
    public static QuizTrack find(String id) {
        for (QuizTrack track : ALL) if (track.id.equals(id)) return track;
        return null;
    }
    public static QuizTrack forCategory(String category) {
        for (QuizTrack track : ALL) if (track.categories.contains(category)) return track;
        return null;
    }
}
