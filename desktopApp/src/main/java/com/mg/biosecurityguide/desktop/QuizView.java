package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import javax.swing.*;
import java.awt.*;
import java.beans.PropertyChangeListener;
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
    private String returnLink;
    private int returnScroll;
    private final PropertyChangeListener followFocus = event -> {
        if (event.getNewValue() instanceof JComponent target && SwingUtilities.isDescendingFrom(target, this)) {
            Rectangle visible = new Rectangle(0, 0, target.getWidth(), target.getHeight());
            JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, target);
            if (viewport != null) visible.height = Math.min(visible.height, viewport.getHeight());
            target.scrollRectToVisible(visible);
        }
    };

    @Override public void addNotify() {
        super.addNotify();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addPropertyChangeListener("focusOwner", followFocus);
    }

    @Override public void removeNotify() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removePropertyChangeListener("focusOwner", followFocus);
        super.removeNotify();
    }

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
        int y = returnLink == null ? scroll.getVerticalScrollBar().getValue() : returnScroll;
        Component previousFocus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        boolean hadFocus = previousFocus != null && SwingUtilities.isDescendingFrom(previousFocus, this);
        String focusName = returnLink != null ? returnLink : (hadFocus ? focusKey(previousFocus) : null);
        returnLink = null;
        preferredFocus = null;
        scale = user.scale();
        page = new Page();
        scroll.getViewport().setBackground(Ui.background(dark));
        scroll.setViewportView(page);
        JTextArea overline = copy("PRACTICE QUIZ", 11, true, true);
        overline.setFont(Ui.overlineFont(11)); overline.setForeground(Ui.accent(dark)); page.add(overline);
        page.add(copy("Test your knowledge", 30, true, false));
        if (loadError != null) page.add(copy(loadError, 15, false, false));
        else if (stage.equals("setup")) setup();
        else if (stage.equals("results")) results();
        else question();
        if (user.error() != null) page.add(copy(user.error(), 13, false, true));
        revalidate(); repaint();
        SwingUtilities.invokeLater(() -> {
            scroll.getVerticalScrollBar().setValue(preservePosition ? y : 0);
            if (!preservePosition || hadFocus || focusName != null) {
                JComponent target = preservePosition && focusName != null ? findFocus(page, focusName) : null;
                if (target == null || !target.isEnabled()) target = preferredFocus;
                if (target != null && target.requestFocusInWindow()) target.scrollRectToVisible(new Rectangle(0, 0, target.getWidth(), target.getHeight()));
            }
        });
    }

    private void setup() {
        page.add(copy("Practise with source-linked explanations, single-answer and multiple-answer questions. This is a study aid, not an accreditation assessment.", 15, false, true));
        FlowColumn settings = card();
        settings.add(copy("Choose a quiz", 19, true, false));
        ButtonGroup tracks = new ButtonGroup();
        JTextArea availability = copy(poolDescription(), 14, false, true);
        for (QuizTrack track : bank.tracks()) {
            JRadioButton choice = new OptionRadio("<html><b>" + Html.escape(track.title) + "</b><br><span style='color:" + Ui.hex(Ui.muted(dark)) + "'>"
                + Html.escape(track.description) + "<br>" + bank.trackCount(track.id) + " questions available</span></html>");
            choice.setFont(Ui.font(Font.PLAIN, 14 * scale));
            choice.setForeground(Ui.foreground(dark));
            choice.getAccessibleContext().setAccessibleName(track.title);
            choice.setSelected(track.id.equals(trackId)); tracks.add(choice); settings.add(choice);
            if (choice.isSelected()) preferredFocus = choice;
            choice.addActionListener(e -> { trackId = track.id; availability.setText(poolDescription()); settings.revalidate(); });
        }
        settings.add(copy("Number of questions", 13, true, true));
        JComboBox<Integer> count = new JComboBox<>(new Integer[]{10, 20});
        count.setSelectedItem(requestedCount); count.getAccessibleContext().setAccessibleName("Number of questions");
        count.setPreferredSize(new Dimension(120, 38)); count.putClientProperty(FlowColumn.NATURAL_WIDTH, true); settings.add(count);
        settings.add(availability);
        count.addActionListener(e -> { requestedCount = (Integer) count.getSelectedItem(); availability.setText(poolDescription()); settings.revalidate(); });
        settings.add(pill(session == null ? "Start quiz" : "Start new quiz", "arrow", Ui.Pill.Kind.PRIMARY, this::start));
        if (session != null) {
            settings.add(pill(stageForSession().equals("results") ? "View previous results" : "Resume quiz", "back", Ui.Pill.Kind.TONAL, () -> { stage = stageForSession(); render(false); }));
            settings.add(copy("Starting a new quiz replaces the current one.", 13, false, true));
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
    private void start() { begin(QuizSession.createForTrack(bank, trackId, requestedCount, random, user.quizHistory()), trackId); }
    private void begin(QuizSession next, String track) {
        session = next; sessionTrack = track;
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
        page.add(copy(QuizTrack.find(sessionTrack).title, 17, true, false));
        page.add(copy("QUESTION " + (current + 1) + " OF " + session.questions().size() + "  ·  " + library.category(q.category).title, 12, true, true));
        JProgressBar progress = new JProgressBar(0, session.questions().size());
        progress.setValue(current + (submitted[current] ? 1 : 0)); progress.setForeground(Ui.accent(dark)); progress.setPreferredSize(new Dimension(100, 6));
        progress.getAccessibleContext().setAccessibleName("Questions checked: " + progress.getValue()); page.add(progress);
        FlowColumn card = card();
        card.add(copy(q.multiple ? "MULTIPLE ANSWERS · Select all that apply" : "SINGLE ANSWER · Select one", 12, true, true));
        card.add(copy(q.prompt, 21, true, false));
        ButtonGroup group = new ButtonGroup();
        JButton check = pill("Check answer", "check", Ui.Pill.Kind.PRIMARY, () -> { submitted[current] = true; render(false); });
        check.setEnabled(!selections.get(current).isEmpty());
        for (QuizQuestion.Choice choice : view.choices) {
            boolean right = submitted[current] && q.answers.contains(choice.id);
            int verdict = !submitted[current] ? LIVE : right ? CORRECT : selections.get(current).contains(choice.id) ? WRONG : LOCKED;
            AbstractButton option = q.multiple ? new OptionCheck(verdict) : new OptionRadio(verdict);
            if (!q.multiple) group.add(option);
            String prefix = submitted[current] && q.answers.contains(choice.id) ? "Correct answer · " : "";
            option.setText("<html>" + (right ? "<b>" : "") + Html.escape(prefix + choice.text) + (right ? "</b>" : "") + "</html>");
            option.setFont(Ui.font(Font.PLAIN, 15 * scale));
            option.setForeground(Ui.foreground(dark));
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
            JTextArea verdict = copy(answer.correct ? "Correct" : "Review this answer", 19, true, false);
            verdict.setForeground(answer.correct ? Ui.success(dark) : Ui.amber(dark)); card.add(verdict);
            card.add(copy("Your answer: " + choiceText(q, selections.get(current)), 14, false, true));
            card.add(copy("Correct answer" + (q.multiple ? "s" : "") + ": " + choiceText(q, new LinkedHashSet<>(q.answers)), 14, true, false));
            addExplanation(card, q);
            JButton next = pill(current == submitted.length - 1 ? "See results" : "Next question", "arrow", Ui.Pill.Kind.PRIMARY, () -> {
                if (current == submitted.length - 1) { finished = true; stage = "results"; }
                else { current++; markDisplayed(); }
                render(false);
            });
            card.add(next); preferredFocus = next;
        }
        page.add(card);
        page.add(button("Quiz settings", "clipboard", () -> { stage = "setup"; render(false); }));
    }

    private void results() {
        int correct = 0;
        for (int i = 0; i < submitted.length; i++) if (submitted[i] && session.check(i, selections.get(i)).correct) correct++;
        Ui.Surface score = card();
        QuizResult result = QuizResult.of(correct, submitted.length);
        score.add(copy(QuizTrack.find(sessionTrack).title, 16, true, false));
        JTextArea outcome = copy(result.passed ? "SUCCESS" : "NOT YET PASSED", 30, true, false);
        outcome.setFont(Ui.overlineFont(30 * scale)); outcome.setForeground(result.passed ? Ui.success(dark) : Ui.amber(dark));
        score.colors(result.passed ? Ui.successTint(dark) : Ui.amberTint(dark), result.passed ? Ui.success(dark) : Ui.amber(dark));
        score.add(outcome);
        score.add(copy(String.format(Locale.ROOT, "%.1f%% · %d / %d correct", result.percentage, result.correct, result.total), 23, true, false));
        score.add(copy("Pass mark: at least " + QuizResult.PASS_PERCENT + "%. "
            + (result.passed ? "Quiz completed successfully." : "Review the explanations and try another quiz."), 14, false, true));
        score.add(copy("For multiple-answer questions, every correct choice must be selected and no incorrect choice selected. Review the explanations below.", 14, false, true));
        JButton another = pill("Choose another quiz", "arrow", Ui.Pill.Kind.PRIMARY, () -> { stage = "setup"; render(false); });
        score.add(another); preferredFocus = another;
        List<String> missed = new ArrayList<>();
        for (int i = 0; i < submitted.length; i++) if (!session.check(i, selections.get(i)).correct) missed.add(session.questions().get(i).question.id);
        if (!missed.isEmpty()) score.add(pill(missed.size() == 1 ? "Retry the question you missed" : "Retry the " + missed.size() + " questions you missed", "arrow", Ui.Pill.Kind.TONAL,
            () -> begin(QuizSession.retry(bank, missed, random), sessionTrack)));
        page.add(score);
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
        for (String id : q.topics) {
            String key = q.id + "/" + id;
            JButton link = button("Read guide: " + library.topic(id).title, "book", () -> {
                returnLink = key;
                returnScroll = scroll.getVerticalScrollBar().getValue();
                open.accept("topic:" + id);
            });
            link.setName(key);
            target.add(link);
        }
    }
    private static String choiceText(QuizQuestion question, Set<String> ids) {
        List<String> labels = new ArrayList<>();
        for (QuizQuestion.Choice choice : question.choices) if (ids.contains(choice.id)) labels.add(choice.text);
        return labels.isEmpty() ? "No selection" : String.join("; ", labels);
    }
    private static String focusKey(Component component) {
        if (component.getName() != null) return component.getName();
        return component.getAccessibleContext() == null ? null : component.getAccessibleContext().getAccessibleName();
    }
    private static JComponent findFocus(Container root, String name) {
        for (Component child : root.getComponents()) {
            if (child instanceof JComponent && name.equals(focusKey(child))) return (JComponent) child;
            if (child instanceof Container) { JComponent found = findFocus((Container) child, name); if (found != null) return found; }
        }
        return null;
    }
    private JButton button(String label, String icon, Runnable action) {
        JButton b = Ui.link(label, icon, dark, action);
        b.setText("<html>" + Html.escape(label) + "</html>");
        b.getAccessibleContext().setAccessibleName(label);
        b.setFont(Ui.font(Font.BOLD, 14 * scale));
        b.setMargin(new Insets(9, 10, 9, 12)); return b;
    }
    private JButton pill(String label, String icon, Ui.Pill.Kind kind, Runnable action) {
        Ui.Pill b = new Ui.Pill(label, icon, kind, dark, action);
        b.setFont(Ui.font(Font.BOLD, 14 * scale)); b.getAccessibleContext().setAccessibleName(label); return b;
    }
    private JTextArea copy(String value, int size, boolean bold, boolean muted) {
        JTextArea text = new JTextArea(value);
        text.setEditable(false); text.setLineWrap(true); text.setWrapStyleWord(true); text.setOpaque(false);
        text.setBorder(BorderFactory.createEmptyBorder());
        text.setFont(Ui.font(bold ? Font.BOLD : Font.PLAIN, size * scale));
        text.setForeground(muted ? Ui.muted(dark) : Ui.foreground(dark)); text.setCaretColor(Ui.foreground(dark));
        text.getAccessibleContext().setAccessibleName(value); return text;
    }
    private Ui.Surface card() { return new Ui.Surface(14, Ui.surface(dark), Ui.line(dark)); }

    // An answer row is one large target; after checking, its outline carries the verdict alongside the text.
    private static final int LIVE = 0, LOCKED = 1, CORRECT = 2, WRONG = 3;
    private void paintOption(AbstractButton option, int verdict, Graphics graphics) {
        Graphics2D g = Ui.smooth(graphics); int w = option.getWidth(), h = option.getHeight();
        boolean chosen = option.isSelected(), over = option.getModel().isRollover() && option.isEnabled();
        Color fill = verdict == WRONG ? Ui.amberTint(dark) : verdict == CORRECT ? Ui.successTint(dark) : chosen && verdict == LIVE ? Ui.tint(dark) : Ui.surface(dark);
        Color stroke = verdict == WRONG ? Ui.amber(dark) : verdict == CORRECT ? Ui.success(dark) : chosen && verdict == LIVE ? Ui.accent(dark) : over ? Ui.control(dark) : Ui.line(dark);
        float weight = verdict == CORRECT || verdict == WRONG || option.isFocusOwner() ? 2f : 1f;
        g.setColor(fill); g.fill(new java.awt.geom.RoundRectangle2D.Float(1, 1, w - 2, h - 2, 14, 14));
        g.setColor(option.isFocusOwner() ? Ui.accent(dark) : stroke); g.setStroke(new BasicStroke(weight));
        g.draw(new java.awt.geom.RoundRectangle2D.Float(1, 1, w - 2, h - 2, 14, 14)); g.dispose();
    }
    private void styleOption(AbstractButton option) {
        option.setOpaque(false); option.setFocusPainted(false); option.setRolloverEnabled(true); option.setIconTextGap(12);
        option.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
    }
    private final class OptionRadio extends JRadioButton {
        private final int verdict;
        OptionRadio(int verdict) { this.verdict = verdict; styleOption(this); }
        OptionRadio(String text) { super(text); verdict = LIVE; styleOption(this); }
        @Override protected void paintComponent(Graphics g) { paintOption(this, verdict, g); super.paintComponent(g); }
    }
    private final class OptionCheck extends JCheckBox {
        private final int verdict;
        OptionCheck(int verdict) { this.verdict = verdict; styleOption(this); }
        @Override protected void paintComponent(Graphics g) { paintOption(this, verdict, g); super.paintComponent(g); }
    }
    private final class Page extends FlowColumn implements Scrollable {
        Page() { super(18); setOpaque(true); setBackground(Ui.background(dark)); }
        @Override public Insets getInsets() { return Ui.columnInsets(this); }
        public Dimension getPreferredScrollableViewportSize() { return new Dimension(800, 650); }
        public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 24; }
        public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return Math.max(24, r.height - 24); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
