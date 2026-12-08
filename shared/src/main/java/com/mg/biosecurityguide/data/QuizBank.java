package com.mg.biosecurityguide.data;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** A curated, source-linked question bank bundled with the offline guide. */
public final class QuizBank {
    private final List<QuizQuestion> questions;
    private final List<Category> categories;
    private final Map<String, QuizQuestion> byId = new LinkedHashMap<>();

    public static QuizBank load(Library library) throws IOException {
        InputStream stream = QuizBank.class.getResourceAsStream("/biosecurity/files/quiz.json");
        if (stream == null) throw new IOException("Bundled practice questions are missing");
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            QuizQuestion[] questions = new Gson().fromJson(reader, QuizQuestion[].class);
            if (questions == null) throw new IllegalArgumentException("Empty quiz document");
            return new QuizBank(library, Arrays.asList(questions));
        } catch (RuntimeException error) { throw new IOException("Bundled practice questions are invalid", error); }
    }
    public QuizBank(Library library, List<QuizQuestion> input) {
        Objects.requireNonNull(library); Objects.requireNonNull(input);
        if (input.isEmpty()) throw new IllegalArgumentException("Quiz bank is empty");
        Set<String> prompts = new HashSet<>(), usedCategories = new HashSet<>();
        List<QuizQuestion> clean = new ArrayList<>();
        for (QuizQuestion question : input) {
            validate(question, library);
            String prompt = question.prompt.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
            if (!prompts.add(prompt) || byId.containsKey(question.id)) throw new IllegalArgumentException("Repeated question");
            QuizQuestion frozen = new QuizQuestion(question.id, question.category, question.prompt, question.multiple,
                question.choices, question.answers, question.explanation, question.topics, question.reference);
            byId.put(frozen.id, frozen); clean.add(frozen); usedCategories.add(frozen.category);
        }
        questions = Collections.unmodifiableList(clean);
        List<Category> included = new ArrayList<>();
        for (Category category : library.bundle.categories) if (usedCategories.contains(category.id)) included.add(category);
        categories = Collections.unmodifiableList(included);
    }
    private static void validate(QuizQuestion q, Library library) {
        if (q == null || q.id == null || !q.id.matches("[a-z0-9]+(-[a-z0-9]+)*") || library.category(q.category) == null
            || QuizTrack.forCategory(q.category) == null
            || blank(q.prompt) || blank(q.explanation) || blank(q.reference) || q.choices == null || q.choices.size() < 3
            || q.choices.size() > 6 || q.answers == null || q.answers.isEmpty() || q.topics == null || q.topics.isEmpty())
            throw new IllegalArgumentException("Incomplete quiz question");
        Set<String> ids = new HashSet<>(), labels = new HashSet<>();
        for (QuizQuestion.Choice choice : q.choices) {
            if (choice == null || blank(choice.id) || !choice.id.matches("[a-z0-9]+(-[a-z0-9]+)*") || blank(choice.text)
                || !ids.add(choice.id) || !labels.add(choice.text.trim().toLowerCase(Locale.ROOT)))
                throw new IllegalArgumentException("Invalid quiz choices");
        }
        Set<String> answers = new HashSet<>(q.answers);
        if (answers.size() != q.answers.size() || !ids.containsAll(answers) || answers.size() >= ids.size()
            || q.multiple != (answers.size() > 1)) throw new IllegalArgumentException("Invalid quiz answer set");
        boolean sameCategory = false;
        Set<String> topics = new HashSet<>();
        for (String id : q.topics) {
            Topic topic = library.topic(id);
            if (topic == null || !topics.add(id) || topic.sources.isEmpty()) throw new IllegalArgumentException("Invalid quiz source link");
            if (topic.category.equals(q.category)) sameCategory = true;
        }
        if (!sameCategory) throw new IllegalArgumentException("Question category does not match its guide");
    }
    private static boolean blank(String text) { return text == null || text.trim().isEmpty(); }
    public List<QuizQuestion> questions() { return questions; }
    public List<Category> categories() { return categories; }
    public List<QuizTrack> tracks() { return QuizTrack.all(); }
    public int trackCount(String trackId) { return matchingTrack(trackId).size(); }
    public QuizQuestion question(String id) { return byId.get(id); }
    public int count(String categoryId) { return matching(categoryId).size(); }
    List<QuizQuestion> matching(String categoryId) {
        if (categoryId == null || categoryId.trim().isEmpty()) return questions;
        List<QuizQuestion> matches = new ArrayList<>();
        for (QuizQuestion q : questions) if (q.category.equals(categoryId)) matches.add(q);
        return matches;
    }
    List<QuizQuestion> matchingTrack(String trackId) {
        QuizTrack track = QuizTrack.find(trackId);
        if (track == null) throw new IllegalArgumentException("Unknown quiz module");
        List<QuizQuestion> matches = new ArrayList<>();
        for (QuizQuestion question : questions) if (track.categories.contains(question.category)) matches.add(question);
        return matches;
    }
}
