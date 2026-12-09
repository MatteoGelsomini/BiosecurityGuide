package com.mg.biosecurityguide.data;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.stream.Collectors;

public class QuizSessionTest {
    private static QuizBank bank() throws Exception {
        Library library = Library.load();
        List<QuizQuestion> questions = new ArrayList<>();
        for (int i = 0; i < 6; i++) questions.add(new QuizQuestion("question-" + i, "basics", "Scenario " + i,
            i == 0, List.of(new QuizQuestion.Choice("a", "First"), new QuizQuestion.Choice("b", "Second"),
                new QuizQuestion.Choice("c", "Third"), new QuizQuestion.Choice("d", "Fourth")),
            i == 0 ? List.of("a", "c") : List.of("b"), "The linked source explains this answer.",
            List.of("biosecurity-basics"), "Biosecurity Act 2015, supplied compilation, section 9"));
        return new QuizBank(library, questions);
    }

    @Test public void samplesWithoutReplacementAndPreservesChoiceIdentities() throws Exception {
        QuizBank bank = bank();
        Set<List<String>> orders = new HashSet<>();
        Set<List<String>> answerOrders = new HashSet<>();
        for (int seed = 0; seed < 30; seed++) {
            QuizSession session = QuizSession.create(bank, "basics", 20, new Random(seed), List.of());
            assertEquals(6, session.questions().size());
            assertEquals(6, new HashSet<>(session.questionIds()).size());
            orders.add(session.questionIds());
            for (QuizSession.QuestionView view : session.questions()) {
                List<String> ids = view.choices.stream().map(c -> c.id).collect(Collectors.toList());
                assertEquals(Set.of("a", "b", "c", "d"), new HashSet<>(ids));
                answerOrders.add(ids);
                for (QuizQuestion.Choice choice : view.choices)
                    assertTrue(view.question.choices.stream().anyMatch(c -> c.id.equals(choice.id) && c.text.equals(choice.text)));
            }
        }
        assertTrue("Question order should vary across seeds", orders.size() > 10);
        assertTrue("Choice order should vary across seeds", answerOrders.size() > 10);
    }

    @Test public void unseenQuestionsHavePriorityThenOldestSeenQuestionsFillRemainingSlots() throws Exception {
        QuizBank bank = bank();
        List<String> recent = List.of("question-0", "question-1", "question-2", "question-3");
        for (int seed = 0; seed < 20; seed++) {
            assertEquals(Set.of("question-4", "question-5"),
                new HashSet<>(QuizSession.create(bank, null, 2, new Random(seed), recent).questionIds()));
            assertEquals(Set.of("question-3", "question-4", "question-5"),
                new HashSet<>(QuizSession.create(bank, null, 3, new Random(seed), recent).questionIds()));
        }
        List<String> allSeen = List.of("question-5", "question-4", "question-3", "question-2", "question-1", "question-0");
        assertEquals(Set.of("question-0", "question-1"),
            new HashSet<>(QuizSession.create(bank, null, 2, new Random(10), allSeen).questionIds()));
    }

    @Test public void categorySelectionUsesOnlyItsPoolAndClampsShortCategories() throws Exception {
        QuizBank bank = QuizBank.load(Library.load());
        QuizSession session = QuizSession.create(bank, "pests", 20, new Random(71), List.of());
        assertEquals(bank.count("pests"), session.questions().size());
        for (QuizSession.QuestionView view : session.questions()) assertEquals("pests", view.question.category);
        assertThrows(IllegalArgumentException.class, () -> QuizSession.create(bank, "missing", 10, new Random(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> QuizSession.create(bank, null, 0, new Random(), List.of()));
    }

    @Test public void threeModulesPartitionEveryQuestionAndNeverSampleAnotherModule() throws Exception {
        QuizBank bank = QuizBank.load(Library.load());
        assertEquals(List.of("General Biosecurity Awareness", "AA Classes", "Sections 77G & 79"),
            bank.tracks().stream().map(t -> t.title).collect(Collectors.toList()));
        Set<String> all = new HashSet<>(), categories = new HashSet<>();
        for (QuizTrack track : bank.tracks()) {
            for (String category : track.categories) assertTrue("Category occurs in only one module", categories.add(category));
            QuizSession full = QuizSession.createForTrack(bank, track.id, 1000, new Random(12), List.of());
            assertEquals(bank.trackCount(track.id), full.questions().size());
            for (QuizSession.QuestionView view : full.questions()) {
                assertTrue(track.categories.contains(view.question.category));
                assertSame(track, QuizTrack.forCategory(view.question.category));
                assertTrue("Question occurs in only one module", all.add(view.question.id));
            }
            for (int seed = 0; seed < 10; seed++)
                for (QuizSession.QuestionView view : QuizSession.createForTrack(bank, track.id, 20, new Random(seed), List.of()).questions())
                    assertTrue(track.categories.contains(view.question.category));
        }
        assertEquals(bank.questions().size(), all.size());
        assertThrows(IllegalArgumentException.class, () -> QuizSession.createForTrack(bank, "", 10, new Random(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> QuizSession.createForTrack(bank, null, 10, new Random(), List.of()));
    }

    @Test public void restoredSessionKeepsExactQuestionAndChoiceOrderAndScores() throws Exception {
        QuizBank bank = bank();
        QuizSession original = QuizSession.create(bank, null, 6, new Random(19), List.of());
        List<List<String>> orders = original.questions().stream()
            .map(v -> v.choices.stream().map(c -> c.id).collect(Collectors.toList())).collect(Collectors.toList());
        QuizSession restored = QuizSession.restore(bank, original.questionIds(), orders);
        assertEquals(original.questionIds(), restored.questionIds());
        for (int i = 0; i < original.questions().size(); i++) {
            assertEquals(orders.get(i), restored.questions().get(i).choices.stream().map(c -> c.id).collect(Collectors.toList()));
            Set<String> answer = new HashSet<>(restored.questions().get(i).question.answers);
            assertTrue(restored.check(i, answer).correct);
            assertEquals(original.check(i, answer).explanation, restored.check(i, answer).explanation);
        }
        assertThrows(IllegalArgumentException.class, () -> QuizSession.restore(bank,
            List.of("question-0", "question-0"), List.of(orders.get(0), orders.get(0))));
        assertThrows(IllegalArgumentException.class, () -> QuizSession.restore(bank,
            List.of("question-0"), List.of(List.of("a", "b", "c", "c"))));
        assertThrows(IllegalArgumentException.class, () -> QuizSession.restore(bank,
            List.of("question-0"), List.of(List.of("a", "b", "c", "unknown"))));
    }

    @Test public void multiSelectRequiresTheExactSetAndIsIndependentOfDisplayOrder() throws Exception {
        QuizSession session = QuizSession.restore(bank(), List.of("question-0", "question-1"),
            List.of(List.of("d", "c", "b", "a"), List.of("c", "a", "d", "b")));
        assertTrue(session.check(0, Set.of("c", "a")).correct);
        assertEquals(Set.of("a", "c"), session.check(0, Set.of()).correctChoiceIds);
        assertFalse(session.check(0, Set.of("a")).correct);
        assertFalse(session.check(0, Set.of("a", "b", "c")).correct);
        assertFalse(session.check(0, Set.of()).correct);
        assertTrue(session.check(1, Set.of("b")).correct);
        assertFalse(session.check(1, Set.of("a", "b")).correct);
        assertThrows(IllegalArgumentException.class, () -> session.check(0, Set.of("missing")));
    }
    @Test public void retryHoldsExactlyTheGivenQuestionsAndRejectsUnknownOnes() throws Exception {
        QuizBank bank = QuizBank.load(Library.load());
        List<String> ids = new ArrayList<>(); for (QuizQuestion q : bank.questions().subList(0, 6)) ids.add(q.id);
        QuizSession retry = QuizSession.retry(bank, ids, new Random(7));
        assertEquals(new HashSet<>(ids), new HashSet<>(retry.questionIds())); assertEquals(6, retry.questions().size());
        List<List<String>> order = new ArrayList<>();
        for (QuizSession.QuestionView view : retry.questions()) { List<String> choiceIds = new ArrayList<>(); for (QuizQuestion.Choice c : view.choices) choiceIds.add(c.id); order.add(choiceIds); }
        assertEquals(retry.questionIds(), QuizSession.restore(bank, retry.questionIds(), order).questionIds());
        try { QuizSession.retry(bank, Arrays.asList(ids.get(0), ids.get(0)), new Random(1)); fail(); } catch (IllegalArgumentException expected) { }
        try { QuizSession.retry(bank, Collections.singletonList("no-such-question"), new Random(1)); fail(); } catch (IllegalArgumentException expected) { }
        try { QuizSession.retry(bank, Collections.<String>emptyList(), new Random(1)); fail(); } catch (IllegalArgumentException expected) { }
    }
}
