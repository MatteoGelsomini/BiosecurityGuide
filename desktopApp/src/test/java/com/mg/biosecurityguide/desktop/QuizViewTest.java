package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class QuizViewTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void answersAndOrderSurviveSourcesAppearanceAndSettingsAndMultiSelectIsExact() throws Exception {
        Library library = Library.load(); QuizBank bank = QuizBank.load(library);
        UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        Set<String> nextRound = new LinkedHashSet<>();
        for (boolean multiple : new boolean[]{true, false}) {
            int required = multiple ? 2 : 8;
            for (QuizQuestion q : bank.questions()) if (QuizTrack.forCategory(q.category).id.equals("general-biosecurity-awareness") && q.multiple == multiple && required > 0) { nextRound.add(q.id); required--; }
            assertEquals(0, required);
        }
        user.rememberQuizQuestions(bank.questions().stream().filter(q -> QuizTrack.forCategory(q.category).id.equals("general-biosecurity-awareness") && !nextRound.contains(q.id)).map(q -> q.id).toList());
        int priorHistory = user.quizHistory().size();
        AtomicReference<GuidePanel> ref = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            GuidePanel panel = new GuidePanel(library, user); ref.set(panel); panel.navigate("quiz");
            assertEquals("Exactly three separate quiz choices", 3, options(panel).size());
            button(panel, "General Biosecurity Awareness").doClick();
            button(panel, "Start quiz").doClick();
            assertEquals("Only the displayed question is remembered", priorHistory + 1, user.quizHistory().size());
            assertFalse(button(panel, "Check answer").isEnabled());
        });
        Set<String> seen = new HashSet<>(); int[] multiCount = {0};
        try {
            for (int index = 0; index < 10; index++) {
                final int questionIndex = index;
                SwingUtilities.invokeAndWait(() -> {
                    GuidePanel panel = ref.get(); QuizQuestion q = bank.question(user.quizHistory().get(0));
                    assertTrue("No repeated question", seen.add(q.id));
                    assertEquals(questionIndex + priorHistory + 1, user.quizHistory().size());
                    List<AbstractButton> choices = options(panel); assertEquals(q.choices.size(), choices.size());
                    List<String> order = new ArrayList<>();
                    for (AbstractButton choice : choices) order.add(choice.getAccessibleContext().getAccessibleName());
                    if (q.multiple) multiCount[0]++;
                    // Select one correct answer. This is intentionally incomplete for multi-select.
                    String correctLabel = q.choices.stream().filter(c -> c.id.equals(q.answers.get(0))).findFirst().orElseThrow().text;
                    button(panel, correctLabel).doClick();
                    if (questionIndex == 0) {
                        panel.activate("topic:" + q.topics.get(0)); panel.getActionMap().get("back").actionPerformed(null);
                        button(panel, "Settings").doClick();
                        combo(panel, "Theme mode").setSelectedItem("Dark");
                        combo(panel, "Colour palette").setSelectedItem("Ocean");
                        combo(panel, "Text size").setSelectedItem("Larger");
                        panel.getActionMap().get("back").actionPerformed(null);
                        assertTrue(button(panel, correctLabel).isSelected());
                        assertEquals(order, options(panel).stream().map(b -> b.getAccessibleContext().getAccessibleName()).toList());
                        assertEquals(priorHistory + 1, user.quizHistory().size());
                        button(panel, "Quiz settings").doClick(); button(panel, "Resume quiz").doClick();
                        assertTrue(button(panel, correctLabel).isSelected());
                    }
                    button(panel, "Check answer").doClick();
                    assertTrue(text(panel).contains(q.multiple ? "Review this answer" : "Correct"));
                    assertTrue(text(panel).contains(q.explanation));
                    assertTrue(text(panel).contains(q.reference));
                    for (AbstractButton choice : options(panel)) assertFalse("Checked answers are locked", choice.isEnabled());
                    button(panel, questionIndex == 9 ? "See results" : "Next question").doClick();
                });
            }
            SwingUtilities.invokeAndWait(() -> {
                GuidePanel panel = ref.get();
                assertTrue("Category includes multiple-answer coverage", multiCount[0] > 0);
                String score = (seen.size() - multiCount[0]) + " / " + seen.size() + " correct";
                assertTrue(text(panel).contains(score));
                assertTrue(text(panel).contains("SUCCESS")); assertTrue(text(panel).contains("80.0%"));
                button(panel, "Choose another quiz").doClick(); button(panel, "View previous results").doClick();
                assertTrue(text(panel).contains(score));
                button(panel, "Choose another quiz").doClick();
                button(panel, "AA Classes").doClick();
                button(panel, "Start new quiz").doClick();
                assertFalse("Different quiz uses its own question pool", seen.contains(user.quizHistory().get(0)));
                assertEquals("aa-classes", QuizTrack.forCategory(bank.question(user.quizHistory().get(0)).category).id);
                for (int n = 0; n < 10; n++) {
                    QuizQuestion q = bank.question(user.quizHistory().get(0));
                    assertEquals("aa-classes", QuizTrack.forCategory(q.category).id);
                    String wrong = q.choices.stream().filter(c -> !q.answers.contains(c.id)).findFirst().orElseThrow().text;
                    button(panel, wrong).doClick(); button(panel, "Check answer").doClick();
                    button(panel, n == 9 ? "See results" : "Next question").doClick();
                }
                assertTrue(text(panel).contains("NOT YET PASSED")); assertTrue(text(panel).contains("0.0%"));
                // A retry round holds exactly the missed questions and can be passed without drawing new ones.
                Set<String> missed = new HashSet<>(user.quizHistory().subList(0, 10)), retried = new HashSet<>();
                button(panel, "Retry the 10 questions you missed").doClick();
                for (int n = 0; n < 10; n++) {
                    QuizQuestion q = bank.question(user.quizHistory().get(0)); retried.add(q.id);
                    for (QuizQuestion.Choice c : q.choices) if (q.answers.contains(c.id)) button(panel, c.text).doClick();
                    button(panel, "Check answer").doClick(); button(panel, n == 9 ? "See results" : "Next question").doClick();
                }
                assertEquals(missed, retried);
                assertTrue(text(panel).contains("SUCCESS")); assertNull(button(panel, "Retry the 10 questions you missed"));
            });
        } finally { SwingUtilities.invokeAndWait(() -> ref.get().close()); }
    }

    @Test public void compactQuizChoicesWrapAndRemainReachable() throws Exception {
        Library library = Library.load(); UserStore user = new UserStore(temp.getRoot().toPath().resolve("user.json"));
        AtomicReference<GuidePanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> { panel.set(new GuidePanel(library, user)); panel.get().navigate("quiz"); button(panel.get(), "Start quiz").doClick(); button(panel.get(), "Settings").doClick(); combo(panel.get(), "Text size").setSelectedItem("Larger"); panel.get().getActionMap().get("back").actionPerformed(null); });
        try {
            for (int width : new int[]{1180, 760, 1180}) {
                for (int pass = 0; pass < 3; pass++) SwingUtilities.invokeAndWait(() -> { panel.get().setSize(width, 700); layout(panel.get()); });
                SwingUtilities.invokeAndWait(() -> {
                    for (AbstractButton choice : options(panel.get())) {
                        assertTrue(choice.getWidth() > 100); assertTrue(choice.getHeight() >= 44);
                        assertTrue(choice.getY() + choice.getHeight() <= choice.getParent().getHeight());
                    }
                    assertTrue(button(panel.get(), "Check answer").getHeight() >= 44);
                });
            }
        } finally { SwingUtilities.invokeAndWait(() -> panel.get().close()); }
    }
    private static void layout(Container root) { root.doLayout(); for (Component c : root.getComponents()) if (c instanceof Container) layout((Container) c); }
    private static List<AbstractButton> options(Container root) {
        List<AbstractButton> result = new ArrayList<>();
        for (Component c : root.getComponents()) {
            if (c instanceof JRadioButton || c instanceof JCheckBox) result.add((AbstractButton) c);
            else if (c instanceof Container) result.addAll(options((Container) c));
        }
        return result;
    }
    private static String text(Container root) {
        StringBuilder result = new StringBuilder();
        for (Component c : root.getComponents()) {
            if (c instanceof JTextArea) result.append(((JTextArea) c).getText()).append('\n');
            if (c instanceof Container) result.append(text((Container) c));
        }
        return result.toString();
    }
    private static AbstractButton button(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton && name.equals(c.getAccessibleContext().getAccessibleName())) return (AbstractButton) c;
            if (c instanceof Container) { AbstractButton found = button((Container) c, name); if (found != null) return found; }
        }
        return null;
    }
    private static JComboBox<?> combo(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (c instanceof JComboBox && name.equals(c.getAccessibleContext().getAccessibleName())) return (JComboBox<?>) c;
            if (c instanceof Container) { JComboBox<?> found = combo((Container) c, name); if (found != null) return found; }
        }
        return null;
    }
}
