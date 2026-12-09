package com.mg.biosecurityguide.android;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import com.mg.biosecurityguide.data.*;
import java.util.*;
import java.util.function.Consumer;

/** Owns one practice attempt; creating views never draws or consumes new questions. */
final class QuizScreen {
    private enum Stage { SETUP, QUESTION, RESULTS, REVIEW }
    private final Activity activity;
    private final Library library;
    private final UserStore user;
    private final QuizBank bank;
    private final Runnable refresh;
    private final Consumer<String> navigate;
    private QuizSession session;
    private final List<Set<String>> selections = new ArrayList<>();
    private final Set<String> recorded = new HashSet<>();
    private boolean[] submitted = new boolean[0];
    private Stage stage = Stage.SETUP;
    private String trackId = "general-biosecurity-awareness", restoreMessage = "";
    private String sessionTrackId = "general-biosecurity-awareness";
    private int requestedCount = 10, sessionCount = 10, position;
    private boolean revealFeedback;
    private Skin skin;
    private int foreground, muted, surface, primary, border;

    QuizScreen(Activity activity, Library library, UserStore user, QuizBank bank,
               Runnable refresh, Consumer<String> navigate, Bundle saved) {
        this.activity = activity; this.library = library; this.user = user; this.bank = bank;
        this.refresh = refresh; this.navigate = navigate;
        if (saved != null) restore(saved);
    }

    View view(Skin skin) {
        this.skin = skin; foreground = skin.fg; muted = skin.muted; surface = skin.surface;
        primary = skin.primary; border = skin.border;
        LinearLayout page = column();
        if (bank == null) {
            heading(page, "Test your knowledge", 27);
            text(page, "The bundled practice questions could not be loaded. You can still browse the guide.", 15, false, muted);
            return page;
        }
        switch (stage) {
            case SETUP: setup(page); break;
            case QUESTION: question(page); break;
            case RESULTS: results(page); break;
            case REVIEW: review(page); break;
        }
        return page;
    }

    private void setup(LinearLayout page) {
        overline(page, "PRACTICE QUIZ");
        heading(page, "Test your knowledge", 27);
        text(page, "Practise what you have read, one question at a time.", 15, false, muted);
        if (!restoreMessage.isEmpty()) text(page, restoreMessage, 14, false, muted);
        LinearLayout settings = card(page);
        text(settings, "Choose a quiz", 14, true, foreground);
        List<String> trackIds = new ArrayList<>(), labels = new ArrayList<>();
        for (QuizTrack item : bank.tracks()) { trackIds.add(item.id); labels.add(item.title); }
        Spinner tracks = spinner(labels, "Quiz selection");
        tracks.setSelection(Math.max(0, trackIds.indexOf(trackId)));
        settings.addView(tracks, new LinearLayout.LayoutParams(-1, -2));
        TextView description = text(settings, "", 13, false, muted);
        text(settings, "Number of questions", 14, true, foreground);
        Spinner counts = spinner(Arrays.asList("10 questions", "20 questions"), "Number of quiz questions");
        counts.setSelection(requestedCount == 20 ? 1 : 0);
        settings.addView(counts, new LinearLayout.LayoutParams(-1, -2));
        TextView available = text(settings, "", 13, false, muted);
        Runnable updateCount = () -> {
            int total = bank.trackCount(trackId), drawn = Math.min(requestedCount, total);
            available.setText(activity.getString(R.string.quiz_question_counts, drawn, total));
            for (QuizTrack track : bank.tracks()) if (track.id.equals(trackId)) description.setText(track.description);
        };
        tracks.setOnItemSelectedListener(selected(index -> { trackId = trackIds.get(index); updateCount.run(); }));
        counts.setOnItemSelectedListener(selected(index -> { requestedCount = index == 0 ? 10 : 20; updateCount.run(); }));
        updateCount.run();
        if (session != null && !complete()) {
            text(page, "Your " + sessionTitle() + " attempt is paused. Starting a new quiz replaces it.", 13, false, muted);
            page.addView(button("Resume quiz", () -> { stage = Stage.QUESTION; refresh.run(); }));
        }
        if (session != null && complete()) page.addView(button("View previous results", () -> { stage = Stage.RESULTS; refresh.run(); }));
        page.addView(skin.pill(session == null ? "Start quiz" : "Start new quiz", true, this::start));
        text(page, bank.questions().size() + " questions across three quizzes. Questions and answer choices are shuffled within your selected quiz. "
            + "Questions do not repeat within a round; unseen questions are preferred for new rounds.", 13, false, muted);
        text(page, "After you have seen every question in a quiz, older questions can return for revision. "
            + "Practice uses the source editions bundled with this guide and is not an accreditation assessment.", 13, false, muted);
    }

    private void start() {
        sessionTrackId = trackId; sessionCount = requestedCount;
        begin(QuizSession.createForTrack(bank, trackId, requestedCount, new Random(), user.quizHistory()));
    }
    /** A round of only the missed questions; the track and round size stay those of the round it follows. */
    private void retryMissed() {
        List<String> missed = new ArrayList<>();
        for (int i = 0; i < submitted.length; i++) if (!session.check(i, selections.get(i)).correct) missed.add(session.questions().get(i).question.id);
        if (!missed.isEmpty()) begin(QuizSession.retry(bank, missed, new Random()));
    }
    private void begin(QuizSession next) {
        session = next;
        selections.clear(); recorded.clear();
        for (int i = 0; i < session.questions().size(); i++) selections.add(new LinkedHashSet<>());
        submitted = new boolean[session.questions().size()]; position = 0; restoreMessage = "";
        stage = Stage.QUESTION; rememberCurrent(); refresh.run();
    }

    private void rememberCurrent() {
        String id = session.questions().get(position).question.id;
        if (recorded.add(id)) user.rememberQuizQuestions(Collections.singletonList(id));
    }
    private void retry() {
        trackId = sessionTrackId; requestedCount = sessionCount; start();
    }

    private void question(LinearLayout page) {
        QuizSession.QuestionView current = session.questions().get(position);
        QuizQuestion question = current.question;
        overline(page, "QUESTION " + (position + 1) + " OF " + session.questions().size());
        ProgressBar progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(session.questions().size()); progress.setProgress(position + 1);
        progress.setProgressTintList(ColorStateList.valueOf(primary)); progress.setProgressBackgroundTintList(ColorStateList.valueOf(skin.control));
        progress.setContentDescription("Question " + (position + 1) + " of " + session.questions().size());
        page.addView(progress, new LinearLayout.LayoutParams(-1, dp(10)));
        Category section = library.category(question.category);
        text(page, sessionTitle(), 14, true, foreground);
        if (section != null) text(page, section.title, 13, false, muted);
        heading(page, question.prompt, 22);
        text(page, question.multiple ? "Multiple answers · Select all that apply" : "Single answer · Select one", 14, true, primary);
        if (submitted[position]) {
            showChoices(page, current, position);
            LinearLayout explanation = feedback(page, current, position);
            if (revealFeedback) {
                revealFeedback = false;
                explanation.post(() -> explanation.requestRectangleOnScreen(
                    new android.graphics.Rect(0, 0, explanation.getWidth(), Math.min(explanation.getHeight(), dp(260))), false));
            }
            page.addView(skin.pill(position + 1 == session.questions().size() ? "See results" : "Next question", true, () -> {
                if (position + 1 == session.questions().size()) stage = Stage.RESULTS;
                else { position++; rememberCurrent(); }
                refresh.run();
            }));
        } else {
            Button submit = skin.pill("Check answer", true, () -> {
                if (selections.get(position).isEmpty()) return;
                submitted[position] = true; revealFeedback = true; refresh.run();
            });
            enableSubmit(submit, !selections.get(position).isEmpty());
            if (question.multiple) {
                for (QuizQuestion.Choice option : current.choices) {
                    CheckBox choice = new CheckBox(activity); styleChoice(choice, option.text);
                    choice.setChecked(selections.get(position).contains(option.id));
                    choice.setOnCheckedChangeListener((view, checked) -> {
                        if (checked) selections.get(position).add(option.id); else selections.get(position).remove(option.id);
                        enableSubmit(submit, !selections.get(position).isEmpty());
                    });
                    addChoice(page, choice);
                }
            } else {
                RadioGroup choices = new RadioGroup(activity); choices.setOrientation(LinearLayout.VERTICAL);
                Map<Integer, String> ids = new HashMap<>();
                for (QuizQuestion.Choice option : current.choices) {
                    RadioButton choice = new RadioButton(activity); styleChoice(choice, option.text);
                    choice.setId(View.generateViewId()); ids.put(choice.getId(), option.id);
                    choice.setChecked(selections.get(position).contains(option.id)); addChoice(choices, choice);
                }
                choices.setOnCheckedChangeListener((group, id) -> {
                    String choice = ids.get(id); if (choice == null) return;
                    selections.get(position).clear(); selections.get(position).add(choice); enableSubmit(submit, true);
                });
                page.addView(choices);
            }
            page.addView(submit);
        }
        page.addView(button("Quiz settings", () -> { stage = Stage.SETUP; refresh.run(); }));
    }

    private void showChoices(LinearLayout parent, QuizSession.QuestionView view, int index) {
        QuizSession.Answer result = session.check(index, selections.get(index));
        for (QuizQuestion.Choice option : view.choices) {
            boolean correct = result.correctChoiceIds.contains(option.id), chosen = selections.get(index).contains(option.id);
            LinearLayout row = card(parent);
            // The outline repeats the verdict that the label below states in words.
            if (correct) row.setBackground(skin.shape(skin.successTint, skin.success, Skin.CONTROL, 2));
            else if (chosen) row.setBackground(skin.shape(skin.amberTint, skin.amber, Skin.CONTROL, 2));
            else row.setBackground(skin.shape(surface, border, Skin.CONTROL));
            text(row, option.text, 15, chosen, foreground);
            String label = correct ? (chosen ? "Your selection · Correct answer" : "Correct answer · Not selected")
                : (chosen ? "Your selection · Incorrect" : "Not selected");
            text(row, label, 12, correct || chosen, correct ? skin.success : chosen ? skin.amber : muted);
        }
    }

    private LinearLayout feedback(LinearLayout parent, QuizSession.QuestionView view, int index) {
        QuizSession.Answer answer = session.check(index, selections.get(index));
        LinearLayout feedback = card(parent);
        TextView verdict = text(feedback, answer.correct ? "Correct" : "Review this answer", 18, true, answer.correct ? skin.success : skin.amber);
        if (android.os.Build.VERSION.SDK_INT >= 28) verdict.setAccessibilityHeading(true);
        text(feedback, answer.explanation, 15, false, foreground);
        text(feedback, view.question.reference, 12, false, muted);
        text(feedback, "Check current directions and approval conditions before applying this guidance.", 12, false, muted);
        for (String id : view.question.topics) {
            Topic topic = library.topic(id);
            if (topic != null) feedback.addView(button("Read guide: " + topic.title, () -> navigate.accept("topic:" + topic.id)));
        }
        return feedback;
    }

    private void results(LinearLayout page) {
        QuizResult result = QuizResult.of(correctCount(), session.questions().size());
        overline(page, "PRACTICE COMPLETE");
        heading(page, "Your results", 27);
        text(page, sessionTitle(), 15, true, muted);
        LinearLayout score = card(page);
        score.setBackground(skin.shape(result.passed ? skin.successTint : skin.amberTint, result.passed ? skin.success : skin.amber, Skin.CARD));
        TextView outcome = text(score, result.passed ? "SUCCESS" : "NOT YET PASSED", 22, true, result.passed ? skin.success : skin.amber);
        outcome.setLetterSpacing(0.1f); if (android.os.Build.VERSION.SDK_INT >= 28) outcome.setAccessibilityHeading(true);
        heading(score, String.format(Locale.ROOT, "%.1f%%", result.percentage), 38);
        text(score, result.correct + " / " + result.total + " correct", 17, true, foreground);
        text(score, "Pass mark: at least " + QuizResult.PASS_PERCENT + "% correct.", 14, true, muted);
        text(score, "Questions answered correctly. Multiple-answer questions require the complete correct selection.", 14, false, muted);
        text(page, "Use the explanations and linked guides to review anything you missed.", 15, false, foreground);
        page.addView(skin.pill("Review answers", true, () -> { stage = Stage.REVIEW; refresh.run(); }));
        int missed = result.total - result.correct;
        if (missed > 0) page.addView(button(missed == 1 ? "Retry the question you missed" : "Retry the " + missed + " questions you missed", this::retryMissed));
        page.addView(button("Try new questions", this::retry));
        page.addView(button("Choose another quiz", () -> { stage = Stage.SETUP; refresh.run(); }));
        text(page, "This is a learning exercise, not an accreditation assessment or certificate.", 12, false, muted);
    }

    private void review(LinearLayout page) {
        heading(page, "Review your answers", 27);
        text(page, correctCount() + " of " + session.questions().size() + " correct", 15, true, primary);
        for (int index = 0; index < session.questions().size(); index++) {
            QuizSession.QuestionView view = session.questions().get(index);
            overline(page, "QUESTION " + (index + 1)); heading(page, view.question.prompt, 20);
            showChoices(page, view, index); feedback(page, view, index);
        }
        page.addView(button("Back to results", () -> { stage = Stage.RESULTS; refresh.run(); }));
        page.addView(button("Try new questions", this::retry));
    }

    private int correctCount() {
        int correct = 0;
        for (int i = 0; i < submitted.length; i++) if (submitted[i] && session.check(i, selections.get(i)).correct) correct++;
        return correct;
    }
    private String sessionTitle() {
        QuizTrack track = QuizTrack.find(sessionTrackId);
        return track == null ? "Quiz" : track.title;
    }
    private boolean complete() { for (boolean answer : submitted) if (!answer) return false; return submitted.length > 0; }

    boolean handleBack() {
        if (stage == Stage.REVIEW) { stage = Stage.RESULTS; refresh.run(); return true; }
        return false;
    }

    Bundle save() {
        Bundle saved = new Bundle(); saved.putString("track", trackId); saved.putInt("count", requestedCount);
        saved.putString("stage", stage.name()); saved.putInt("position", position);
        saved.putStringArrayList("recorded", new ArrayList<>(recorded));
        if (session != null) {
            saved.putString("sessionTrack", sessionTrackId);
            saved.putInt("sessionCount", sessionCount);
            saved.putStringArrayList("questionIds", new ArrayList<>(session.questionIds())); saved.putBooleanArray("submitted", submitted);
            for (int i = 0; i < session.questions().size(); i++) {
                ArrayList<String> choices = new ArrayList<>();
                for (QuizQuestion.Choice choice : session.questions().get(i).choices) choices.add(choice.id);
                saved.putStringArrayList("choices-" + i, choices); saved.putStringArrayList("selected-" + i, new ArrayList<>(selections.get(i)));
            }
        }
        return saved;
    }

    private void restore(Bundle saved) {
        trackId = saved.getString("track", "general-biosecurity-awareness"); requestedCount = saved.getInt("count", 10) == 20 ? 20 : 10;
        if (bank == null) return;
        boolean validTrack = false;
        for (QuizTrack track : bank.tracks()) if (track.id.equals(trackId)) validTrack = true;
        if (!validTrack) trackId = "general-biosecurity-awareness";
        ArrayList<String> ids = saved.getStringArrayList("questionIds"); if (ids == null) return;
        try {
            List<List<String>> order = new ArrayList<>();
            for (int i = 0; i < ids.size(); i++) order.add(saved.getStringArrayList("choices-" + i));
            session = QuizSession.restore(bank, ids, order); position = saved.getInt("position", 0);
            sessionTrackId = saved.getString("sessionTrack", trackId);
            sessionCount = saved.getInt("sessionCount", ids.size() > 10 ? 20 : 10) == 20 ? 20 : 10;
            QuizTrack activeTrack = QuizTrack.find(sessionTrackId);
            if (activeTrack == null) throw new IllegalArgumentException();
            for (QuizSession.QuestionView view : session.questions())
                if (!activeTrack.categories.contains(view.question.category)) throw new IllegalArgumentException();
            submitted = saved.getBooleanArray("submitted"); stage = Stage.valueOf(saved.getString("stage", "QUESTION"));
            if (position < 0 || position >= ids.size() || submitted == null || submitted.length != ids.size()) throw new IllegalArgumentException();
            for (int i = 0; i < ids.size(); i++) {
                ArrayList<String> choices = saved.getStringArrayList("selected-" + i);
                Set<String> selected = choices == null ? new LinkedHashSet<>() : new LinkedHashSet<>(choices);
                session.check(i, selected);
                if ((!session.questions().get(i).question.multiple && selected.size() > 1) || (submitted[i] && selected.isEmpty())) throw new IllegalArgumentException();
                selections.add(selected);
            }
            if ((stage == Stage.RESULTS || stage == Stage.REVIEW) && !complete()) throw new IllegalArgumentException();
            ArrayList<String> seen = saved.getStringArrayList("recorded"); if (seen != null) recorded.addAll(seen);
        } catch (RuntimeException invalid) {
            session = null; stage = Stage.SETUP; selections.clear(); submitted = new boolean[0]; recorded.clear();
            restoreMessage = "The previous quiz is not available in this guide edition. Start a new quiz.";
        }
    }

    private LinearLayout column() { LinearLayout layout = new LinearLayout(activity); layout.setOrientation(LinearLayout.VERTICAL); return layout; }
    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = column(); card.setPadding(dp(18), dp(14), dp(18), dp(14)); card.setBackground(skin.shape(surface, border, Skin.CARD));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = dp(8); params.bottomMargin = dp(10);
        parent.addView(card, params); return card;
    }
    private TextView text(LinearLayout parent, String value, int size, boolean bold, int color) {
        TextView text = new TextView(activity); text.setText(value); text.setTextSize(size * user.scale()); text.setTextColor(color);
        text.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL)); text.setLineSpacing(dp(3), 1f);
        text.setPadding(0, dp(7), 0, dp(8)); text.setTextIsSelectable(true); parent.addView(text); return text;
    }
    private void heading(LinearLayout parent, String value, int size) {
        TextView heading = text(parent, value, size, true, foreground);
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
    }
    private void overline(LinearLayout parent, String value) {
        TextView label = text(parent, value, 11, true, primary); label.setLetterSpacing(0.12f); label.setTextIsSelectable(false);
    }
    private Button button(String label, Runnable action) { return skin.pill(label, false, action); }
    private void enableSubmit(Button button, boolean enabled) {
        button.setEnabled(enabled); button.setAlpha(enabled ? 1f : 0.45f);
    }
    private void styleChoice(CompoundButton choice, String label) {
        choice.setText(label); choice.setTextSize(15 * user.scale()); choice.setTextColor(foreground);
        choice.setButtonTintList(ColorStateList.valueOf(primary)); choice.setPadding(dp(10), dp(12), dp(12), dp(12));
        choice.setMinHeight(dp(56)); choice.setBackground(skin.selectable(Skin.CONTROL));
    }
    private void addChoice(LinearLayout parent, CompoundButton choice) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = dp(5); params.bottomMargin = dp(5); parent.addView(choice, params);
    }
    private Spinner spinner(List<String> labels, String accessibleName) {
        Spinner spinner = new Spinner(activity); spinner.setMinimumHeight(dp(52)); spinner.setContentDescription(accessibleName); spinner.setPadding(dp(8), 0, dp(8), 0); spinner.setBackground(skin.shape(surface, skin.control, Skin.CONTROL));
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(activity, android.R.layout.simple_spinner_item, labels) {
            @Override public View getView(int position, View old, android.view.ViewGroup parent) {
                TextView view = (TextView) super.getView(position, old, parent); view.setTextColor(foreground); view.setTextSize(14 * user.scale());
                view.setSingleLine(false); view.setPadding(dp(8), dp(10), dp(8), dp(10)); view.setCompoundDrawablesWithIntrinsicBounds(null, null, new GuideIcon("down", primary, dp(18)), null); return view;
            }
            @Override public View getDropDownView(int position, View old, android.view.ViewGroup parent) {
                TextView view = (TextView) super.getDropDownView(position, old, parent); view.setTextColor(foreground); view.setBackgroundColor(surface);
                // The platform row has a fixed height: vertical padding would clip the text, so the row is made taller instead.
                view.setPadding(dp(12), 0, dp(12), 0); if (view.getLayoutParams() != null) view.getLayoutParams().height = dp(52); return view;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); spinner.setAdapter(adapter); return spinner;
    }
    private AdapterView.OnItemSelectedListener selected(java.util.function.IntConsumer action) {
        return new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int index, long id) { action.accept(index); }
            public void onNothingSelected(AdapterView<?> parent) { }
        };
    }
    private int dp(int size) { return Math.round(size * activity.getResources().getDisplayMetrics().density); }
}
