package com.mg.biosecurityguide.data;

import java.util.*;

/** Randomises a session once; UI redraws and restoration never select another question. */
public final class QuizSession {
    public static final class QuestionView {
        public final QuizQuestion question;
        public final List<QuizQuestion.Choice> choices;
        private QuestionView(QuizQuestion question, List<QuizQuestion.Choice> choices) {
            this.question = question; this.choices = Collections.unmodifiableList(new ArrayList<>(choices));
        }
    }
    public static final class Answer {
        public final boolean correct;
        public final Set<String> correctChoiceIds;
        public final String explanation;
        private Answer(QuizQuestion question, Set<String> selected) {
            correctChoiceIds = Collections.unmodifiableSet(new LinkedHashSet<>(question.answers));
            correct = correctChoiceIds.equals(selected); explanation = question.explanation;
        }
    }
    private final List<QuestionView> questions;
    private QuizSession(List<QuestionView> questions) { this.questions = Collections.unmodifiableList(questions); }
    public static QuizSession createForTrack(QuizBank bank, String trackId, int count, Random random, List<String> history) {
        Objects.requireNonNull(bank);
        return draw(bank.matchingTrack(trackId), count, random, history);
    }
    public static QuizSession create(QuizBank bank, String categoryId, int count, Random random, List<String> history) {
        Objects.requireNonNull(bank);
        return draw(bank.matching(categoryId), count, random, history);
    }
    private static QuizSession draw(List<QuizQuestion> pool, int count, Random random, List<String> history) {
        Objects.requireNonNull(random); Objects.requireNonNull(history);
        if (count < 1) throw new IllegalArgumentException("Choose at least one question");
        List<QuizQuestion> candidates = new ArrayList<>(pool);
        if (candidates.isEmpty()) throw new IllegalArgumentException("No questions in this selection");
        Map<String, Integer> recency = new HashMap<>();
        for (int i = 0; i < history.size(); i++) if (!recency.containsKey(history.get(i))) recency.put(history.get(i), i);
        Collections.shuffle(candidates, random);
        // Unknown IDs rank first; after exhaustion use the least recently presented questions.
        candidates.sort(Comparator.comparingInt((QuizQuestion q) -> recency.getOrDefault(q.id, Integer.MAX_VALUE)).reversed());
        List<QuizQuestion> selected = new ArrayList<>(candidates.subList(0, Math.min(count, candidates.size())));
        Collections.shuffle(selected, random);
        List<QuestionView> views = new ArrayList<>();
        for (QuizQuestion question : selected) {
            List<QuizQuestion.Choice> choices = new ArrayList<>(question.choices); Collections.shuffle(choices, random);
            views.add(new QuestionView(question, choices));
        }
        return new QuizSession(views);
    }
    /** A new round of exactly the given questions, for example those missed in the round just finished. */
    public static QuizSession retry(QuizBank bank, List<String> questionIds, Random random) {
        Objects.requireNonNull(bank); Objects.requireNonNull(questionIds); Objects.requireNonNull(random);
        Set<String> seen = new HashSet<>(); List<QuizQuestion> selected = new ArrayList<>();
        for (String id : questionIds) {
            QuizQuestion question = bank.question(id);
            if (question == null || !seen.add(id)) throw new IllegalArgumentException("Unknown or repeated question");
            selected.add(question);
        }
        if (selected.isEmpty()) throw new IllegalArgumentException("Choose at least one question");
        Collections.shuffle(selected, random);
        List<QuestionView> views = new ArrayList<>();
        for (QuizQuestion question : selected) {
            List<QuizQuestion.Choice> choices = new ArrayList<>(question.choices); Collections.shuffle(choices, random);
            views.add(new QuestionView(question, choices));
        }
        return new QuizSession(views);
    }
    /** Restores saved order only, without changing history or drawing random numbers. */
    public static QuizSession restore(QuizBank bank, List<String> questionIds, List<List<String>> choiceIds) {
        Objects.requireNonNull(bank); Objects.requireNonNull(questionIds); Objects.requireNonNull(choiceIds);
        if (questionIds.isEmpty() || questionIds.size() != choiceIds.size()) throw new IllegalArgumentException("Invalid saved session");
        Set<String> seen = new HashSet<>(); List<QuestionView> views = new ArrayList<>();
        for (int i = 0; i < questionIds.size(); i++) {
            QuizQuestion question = bank.question(questionIds.get(i));
            if (question == null || !seen.add(question.id)) throw new IllegalArgumentException("Unknown or repeated saved question");
            Map<String, QuizQuestion.Choice> options = new LinkedHashMap<>();
            for (QuizQuestion.Choice option : question.choices) options.put(option.id, option);
            List<String> order = choiceIds.get(i);
            if (order == null || order.size() != options.size() || new HashSet<>(order).size() != options.size()
                || !options.keySet().equals(new HashSet<>(order))) throw new IllegalArgumentException("Invalid saved answer order");
            List<QuizQuestion.Choice> restored = new ArrayList<>();
            for (String id : order) restored.add(options.get(id));
            views.add(new QuestionView(question, restored));
        }
        return new QuizSession(views);
    }
    public List<QuestionView> questions() { return questions; }
    public List<String> questionIds() {
        List<String> ids = new ArrayList<>(); for (QuestionView view : questions) ids.add(view.question.id);
        return Collections.unmodifiableList(ids);
    }
    public Answer check(int index, Set<String> selected) {
        Objects.requireNonNull(selected); QuizQuestion question = questions.get(index).question;
        Set<String> available = new HashSet<>(); for (QuizQuestion.Choice choice : question.choices) available.add(choice.id);
        if (!available.containsAll(selected)) throw new IllegalArgumentException("Unknown answer choice");
        return new Answer(question, selected);
    }
}
