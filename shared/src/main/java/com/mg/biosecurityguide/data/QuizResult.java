package com.mg.biosecurityguide.data;

/** Practice outcome: the exact score, not its rounded display, determines success. */
public final class QuizResult {
    public static final int PASS_PERCENT = 80;
    public final int correct, total;
    public final double percentage;
    public final boolean passed;
    private QuizResult(int correct, int total) {
        this.correct = correct; this.total = total;
        percentage = 100.0 * correct / total;
        passed = (long) correct * 100 >= (long) total * PASS_PERCENT;
    }
    public static QuizResult of(int correct, int total) {
        if (total < 1 || correct < 0 || correct > total) throw new IllegalArgumentException("Invalid quiz score");
        return new QuizResult(correct, total);
    }
}
