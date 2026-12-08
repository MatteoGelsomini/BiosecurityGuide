package com.mg.biosecurityguide.data;

import java.util.*;

/** Stable IDs keep answers independent from their shuffled display positions. */
public final class QuizQuestion {
    public final String id, category, prompt, explanation, reference;
    public final boolean multiple;
    public final List<Choice> choices;
    public final List<String> answers, topics;

    public QuizQuestion(String id, String category, String prompt, boolean multiple, List<Choice> choices,
                        List<String> answers, String explanation, List<String> topics, String reference) {
        this.id = id; this.category = category; this.prompt = prompt; this.multiple = multiple;
        this.choices = Collections.unmodifiableList(new ArrayList<>(choices));
        this.answers = Collections.unmodifiableList(new ArrayList<>(answers));
        this.explanation = explanation; this.topics = Collections.unmodifiableList(new ArrayList<>(topics));
        this.reference = reference;
    }
    public static final class Choice {
        public final String id, text;
        public Choice(String id, String text) { this.id = id; this.text = text; }
    }
}
