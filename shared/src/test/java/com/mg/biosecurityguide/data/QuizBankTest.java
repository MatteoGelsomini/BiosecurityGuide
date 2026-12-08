package com.mg.biosecurityguide.data;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.stream.Collectors;

public class QuizBankTest {
    @Test public void bundledBankHasDistinctSourceLinkedQuestionsAcrossEveryCategory() throws Exception {
        Library library = Library.load(); QuizBank bank = QuizBank.load(library);
        assertTrue(bank.questions().size() >= 150);
        assertTrue(bank.questions().stream().filter(q -> q.multiple).count() >= 30);
        assertEquals(Set.of("basics", "aa-program", "aa-classes", "pests", "treatments", "customs", "records"),
            bank.categories().stream().map(c -> c.id).collect(Collectors.toSet()));
        assertEquals(bank.questions().size(), new HashSet<>(bank.questions().stream().map(q -> q.id).collect(Collectors.toList())).size());
        for (QuizQuestion question : bank.questions()) {
            assertSame(question, bank.question(question.id));
            assertFalse(question.explanation.isBlank()); assertFalse(question.reference.isBlank());
            for (String id : question.topics) assertFalse(library.topic(id).sources.isEmpty());
        }
        assertThrows(UnsupportedOperationException.class, () -> bank.questions().clear());
        assertThrows(UnsupportedOperationException.class, () -> bank.questions().get(0).choices.clear());
    }

    @Test public void rejectsAmbiguousAnswersAndBrokenSourceLinks() throws Exception {
        Library library = Library.load(); QuizQuestion base = QuizBank.load(library).questions().get(0);
        List<String> all = base.choices.stream().map(c -> c.id).collect(Collectors.toList());
        assertThrows(IllegalArgumentException.class, () -> new QuizBank(library, List.of(copy(base, base.id, base.prompt, true, all, base.topics))));
        assertThrows(IllegalArgumentException.class, () -> new QuizBank(library, List.of(copy(base, base.id, base.prompt, false, List.of("missing"), base.topics))));
        assertThrows(IllegalArgumentException.class, () -> new QuizBank(library, List.of(copy(base, base.id, base.prompt, true, List.of(all.get(0)), base.topics))));
        assertThrows(IllegalArgumentException.class, () -> new QuizBank(library, List.of(copy(base, base.id, base.prompt, base.multiple, base.answers, List.of("missing-topic")))));
        assertThrows(IllegalArgumentException.class, () -> new QuizBank(library, List.of(base,
            copy(base, "different-id", "  " + base.prompt.toUpperCase(Locale.ROOT) + "  ", base.multiple, base.answers, base.topics))));
    }

    private static QuizQuestion copy(QuizQuestion q, String id, String prompt, boolean multiple, List<String> answers, List<String> topics) {
        return new QuizQuestion(id, q.category, prompt, multiple, q.choices, answers, q.explanation, topics, q.reference);
    }
}
