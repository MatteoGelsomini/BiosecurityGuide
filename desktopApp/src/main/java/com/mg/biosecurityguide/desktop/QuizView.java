package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

/** Local practice: a drawn session survives navigation, source visits and appearance changes. */
final class QuizView extends JPanel {
    private final Library library;
    private final UserStore user;
    private final Consumer<String> open;
    private final QuizBank bank;
    private final String loadError;
    private final Random random = new Random();
    private final JScrollPane scroll;
    private final List<Set<String>> selections = new ArrayList<>();
    private final Set<String> displayed = new HashSet<>();
    private QuizSession session;
    private boolean[] submitted;
    private boolean finished;
    private int current;
    private String stage = "setup";
    private String trackId = "general-biosecurity-awareness";
    private String sessionTrack;
    private int requestedCount = 10;
    private boolean dark;
    private float scale;
    private Page page;
    private JComponent preferredFocus;

    QuizView(Library library, UserStore user, boolean dark, Consumer<String> open) {
        super(new BorderLayout());
        this.library = library; this.user = user; this.dark = dark; this.open = open;
        QuizBank loaded = null; String failure = null;
        try { loaded = QuizBank.load(library); }
        catch (IOException | IllegalArgumentException e) { failure = "The bundled question bank could not be loaded. Please reinstall this version of the app."; }
        bank = loaded; loadError = failure;
        scroll = Ui.scroll(null, dark); add(scroll);
        render(false);
    }

    void restyle(boolean nextDark) {
        dark = nextDark;
        SwingUtilities.updateComponentTreeUI(this);
        render(true);
    }

    private void render(boolean preservePosition) {
        int y = scroll.getVerticalScrollBar().getValue();
        Component previousFocus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        boolean hadFocus = previousFocus != null && SwingUtilities.isDescendingFrom(previousFocus, this);
        String focusName = hadFocus && previousFocus.getAccessibleContext() != null
            ? previousFocus.getAccessibleContext().getAccessibleName() : null;
        preferredFocus = null;
        scale = user.scale();
        page = new Page();
        scroll.getViewport().setBackground(Ui.background(dark));
        scroll.setViewportView(page);
        page.add(copy("KNOWLEDGE PRACTICE", 11, true, true));
        page.add(copy("Test your knowledge", 28, true, false));
        if (loadError != null) page.add(copy(loadError, 15, false, false));
        else if (stage.equals("setup")) setup();
        else if (stage.equals("results")) results();
        else question();
        if (user.error() != null) page.add(copy(user.error(), 13, false, true));
        revalidate(); repaint();
        SwingUtilities.invokeLater(() -> {
            scroll.getVerticalScrollBar().setValue(preservePosition ? y : 0);
            if (!preservePosition || hadFocus) {
                JComponent target = preservePosition && focusName != null ? findFocus(page, focusName) : null;
                if (target == null || !target.isEnabled()) target = preferredFocus;
                if (target != null && target.requestFocusInWindow()) target.scrollRectToVisible(new Rectangle(0, 0, target.getWidth(), target.getHeight()));
            }
        });
    }

    private void setup() {
        page.add(copy("Practise with source-linked explanations, single-answer and multiple-answer questions. This is a study aid, not an accreditation assessment.", 15, false, true));
        FlowColumn settings = card();
        settings.add(copy("Choose your quiz", 19, true, false));
        ButtonGroup tracks = new ButtonGroup();
        JTextArea availability = copy(poolDescription(), 14, false, true);
        for (QuizTrack track : bank.tracks()) {
            JRadioButton choice = new JRadioButton("<html><b>" + Html.escape(track.title) + "</b><br>"
                + Html.escape(track.description) + "<br>" + bank.trackCount(track.id) + " questions available</html>");
            choice.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, Math.round(14 * scale)));
            choice.setForeground(Ui.foreground(dark)); choice.setOpaque(false);
            choice.setBorder(BorderFactory.createEmptyBorder(10, 4, 10, 4));
            choice.getAccessibleContext().setAccessibleName(track.title);
            choice.setSelected(track.id.equals(trackId)); tracks.add(choice); settings.add(choice);
            if (choice.isSelected()) preferredFocus = choice;
            choice.addActionListener(e -> { trackId = track.id; availability.setText(poolDescription()); settings.revalidate(); });
        }
        settings.add(copy("Questions per round", 13, true, true));
        JComboBox<Integer> count = new JComboBox<>(new Integer[]{10, 20});
        count.setSelectedItem(requestedCount); count.getAccessibleContext().setAccessibleName("Questions per round"); settings.add(count);
        settings.add(availability);
        count.addActionListener(e -> { requestedCount = (Integer) count.getSelectedItem(); availability.setText(poolDescription()); settings.revalidate(); });
        settings.add(button(session == null ? "Start practice" : "Start a new round", "arrow", this::start));
        if (session != null) {
            settings.add(button(stageForSession().equals("results") ? "Return to results" : "Resume current round", "back", () -> { stage = stageForSession(); render(false); }));
            settings.add(copy("Starting a new round replaces the current attempt.", 13, false, true));
        }
        page.add(settings);
        page.add(copy("Questions and answer order are shuffled. A round has no repeated questions; later rounds prioritise questions you have not seen. Each quiz has its own question pool. Once that pool is used, questions will repeat, starting with the least recently seen.", 14, false, true));
        page.add(copy("Your recent question history stays on this device. The current desktop attempt stays available while the app is open.", 13, false, true));
    }

    private String poolDescription() {
        int available = bank.trackCount(trackId);
        return available + " questions available · This round: " + Math.min(available, requestedCount);
    }
    private String stageForSession() { return finished ? "results" : "question"; }
    private void start() {
        session = QuizSession.createForTrack(bank, trackId, requestedCount, random, user.quizHistory());
        sessionTrack = trackId;
        selections.clear(); displayed.clear();
        for (int i = 0; i < session.questions().size(); i++) selections.add(new LinkedHashSet<>());
        submitted = new boolean[session.questions().size()]; current = 0; finished = false; stage = "question";
        markDisplayed(); render(false);
    }
    private void markDisplayed() {
        String id = session.questions().get(current).question.id;
        if (displayed.add(id)) user.rememberQuizQuestions(Collections.singletonList(id));
    }

    private void question() {
        QuizSession.QuestionView view = session.questions().get(current);
        QuizQuestion q = view.question;
        page.add(copy(QuizTrack.find(sessionTrack).title, 16, true, false));
        page.add(copy("QUESTION " + (current + 1) + " OF " + session.questions().size() + "  ·  " + library.category(q.category).title, 12, true, true));
        JProgressBar progress = new JProgressBar(0, session.questions().size());
        progress.setValue(current + (submitted[current] ? 1 : 0)); progress.setForeground(Ui.accent(dark));
        progress.getAccessibleContext().setAccessibleName("Questions checked: " + progress.getValue()); page.add(progress);
        FlowColumn card = card();
        card.add(copy(q.multiple ? "MULTIPLE ANSWERS · Select all that apply" : "SINGLE ANSWER · Select one", 12, true, true));
        card.add(copy(q.prompt, 21, true, false));
        ButtonGroup group = new ButtonGroup();
        JButton check = button("Check answer", "badge", () -> { submitted[current] = true; render(false); });
        check.setEnabled(!selections.get(current).isEmpty());
        for (QuizQuestion.Choice choice : view.choices) {
            AbstractButton option = q.multiple ? new JCheckBox() : new JRadioButton();
            if (!q.multiple) group.add(option);
            String prefix = submitted[current] && q.answers.contains(choice.id) ? "Correct answer · " : "";
            option.setText("<html>" + Html.escape(prefix + choice.text) + "</html>");
            option.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, Math.round(15 * scale)));
            option.setForeground(Ui.foreground(dark)); option.setOpaque(false);
            option.setBorder(BorderFactory.createEmptyBorder(8, 4, 8, 4));
            option.setSelected(selections.get(current).contains(choice.id)); option.setEnabled(!submitted[current]);
            option.getAccessibleContext().setAccessibleName(prefix + choice.text);
            option.addActionListener(e -> {
                if (!q.multiple) selections.get(current).clear();
                if (option.isSelected()) selections.get(current).add(choice.id); else selections.get(current).remove(choice.id);
                check.setEnabled(!selections.get(current).isEmpty());
            });
            card.add(option);
            if (preferredFocus == null && !submitted[current]) preferredFocus = option;
        }
        if (!submitted[current]) card.add(check);
        else {
            QuizSession.Answer answer = session.check(current, selections.get(current));
            card.add(copy(answer.correct ? "Correct" : "Review this answer", 19, true, false));
            card.add(copy("Your answer: " + choiceText(q, selections.get(current)), 14, false, true));
            card.add(copy("Correct answer" + (q.multiple ? "s" : "") + ": " + choiceText(q, new LinkedHashSet<>(q.answers)), 14, true, false));
            addExplanation(card, q);
            JButton next = button(current == submitted.length - 1 ? "See results" : "Next question", "arrow", () -> {
                if (current == submitted.length - 1) { finished = true; stage = "results"; }
                else { current++; markDisplayed(); }
                render(false);
            });
            card.add(next); preferredFocus = next;
        }
        page.add(card);
        page.add(button("Practice settings", "clipboard", () -> { stage = "setup"; render(false); }));
    }

    private void results() {
        int correct = 0;
        for (int i = 0; i < submitted.length; i++) if (submitted[i] && session.check(i, selections.get(i)).correct) correct++;
        FlowColumn score = card();
        QuizResult result = QuizResult.of(correct, submitted.length);
        score.add(copy(QuizTrack.find(sessionTrack).title, 16, true, false));
        JTextArea outcome = copy(result.passed ? "SUCCESS" : "FAIL", 30, true, false);
        outcome.setForeground(result.passed ? Ui.accent(dark) : new Color(dark ? 0xffc89c : 0x9c4216));
        score.add(outcome);
        score.add(copy(String.format(Locale.ROOT, "%.1f%% · %d / %d correct", result.percentage, result.correct, result.total), 23, true, false));
        score.add(copy("Pass mark: at least " + QuizResult.PASS_PERCENT + "%. "
            + (result.passed ? "Practice completed successfully." : "Review the explanations and try another round."), 14, false, true));
        score.add(copy("For multiple-answer questions, every correct choice must be selected and no incorrect choice selected. Review the explanations below.", 14, false, true));
        JButton another = button("Choose another round", "arrow", () -> { stage = "setup"; render(false); });
        score.add(another); preferredFocus = another; page.add(score);
        for (int i = 0; i < submitted.length; i++) {
            QuizQuestion q = session.questions().get(i).question;
            FlowColumn review = card();
            review.add(copy("QUESTION " + (i + 1) + "  ·  " + (session.check(i, selections.get(i)).correct ? "Correct" : "Review"), 12, true, true));
            review.add(copy(q.prompt, 17, true, false));
            review.add(copy("Your answer: " + choiceText(q, selections.get(i)), 14, false, true));
            review.add(copy("Correct answer" + (q.multiple ? "s" : "") + ": " + choiceText(q, new LinkedHashSet<>(q.answers)), 14, true, false));
            addExplanation(review, q); page.add(review);
        }
    }
    private void addExplanation(FlowColumn target, QuizQuestion q) {
        target.add(copy(q.explanation, 15, false, false));
        target.add(copy("Source: " + q.reference, 12, false, true));
        for (String id : q.topics) target.add(button("Read guide: " + library.topic(id).title, "book", () -> open.accept("topic:" + id)));
    }
    private static String choiceText(QuizQuestion question, Set<String> ids) {
        List<String> labels = new ArrayList<>();
        for (QuizQuestion.Choice choice : question.choices) if (ids.contains(choice.id)) labels.add(choice.text);
        return labels.isEmpty() ? "No selection" : String.join("; ", labels);
    }
    private static JComponent findFocus(Container root, String name) {
        for (Component child : root.getComponents()) {
            if (child instanceof JComponent && child.getAccessibleContext() != null
                && name.equals(child.getAccessibleContext().getAccessibleName())) return (JComponent) child;
            if (child instanceof Container) { JComponent found = findFocus((Container) child, name); if (found != null) return found; }
        }
        return null;
    }
    private JButton button(String label, String icon, Runnable action) {
        JButton b = Ui.link(label, icon, dark, action);
        b.setText("<html>" + Html.escape(label) + "</html>");
        b.getAccessibleContext().setAccessibleName(label);
        b.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.round(14 * scale)));
        b.setMargin(new Insets(9, 10, 9, 10)); return b;
    }
    private JTextArea copy(String value, int size, boolean bold, boolean muted) {
        JTextArea text = new JTextArea(value);
        text.setEditable(false); text.setLineWrap(true); text.setWrapStyleWord(true); text.setOpaque(false);
        text.setBorder(BorderFactory.createEmptyBorder());
        text.setFont(new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, Math.round(size * scale)));
        text.setForeground(muted ? Ui.muted(dark) : Ui.foreground(dark)); text.setCaretColor(Ui.foreground(dark));
        text.getAccessibleContext().setAccessibleName(value); return text;
    }
    private FlowColumn card() {
        FlowColumn card = new FlowColumn(14);
        card.setOpaque(true); card.setBackground(Ui.surface(dark));
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Ui.line(dark)), BorderFactory.createEmptyBorder(22, 22, 22, 22)));
        return card;
    }
    private final class Page extends FlowColumn implements Scrollable {
        Page() { super(18); setOpaque(true); setBackground(Ui.background(dark)); setBorder(BorderFactory.createEmptyBorder(28, 32, 32, 32)); }
        public Dimension getPreferredScrollableViewportSize() { return new Dimension(800, 650); }
        public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 24; }
        public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return Math.max(24, r.height - 24); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
