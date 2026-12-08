package com.mg.biosecurityguide.data;

import org.junit.Test;
import static org.junit.Assert.*;

public class QuizResultTest {
    @Test public void eightyPercentIsTheInclusiveSuccessBoundary() {
        assertFalse(QuizResult.of(7, 10).passed); assertTrue(QuizResult.of(8, 10).passed);
        assertFalse(QuizResult.of(15, 20).passed); assertTrue(QuizResult.of(16, 20).passed);
        assertFalse(QuizResult.of(79, 99).passed);
        assertTrue(QuizResult.of(80, 100).passed);
        assertEquals(80.0, QuizResult.of(8, 10).percentage, 0.00001);
        assertEquals(8, QuizResult.of(8, 10).correct); assertEquals(10, QuizResult.of(8, 10).total);
    }
    @Test public void validatesScoresAndAvoidsOverflowOrRoundedPasses() {
        assertFalse(QuizResult.of(0, 1).passed); assertTrue(QuizResult.of(1, 1).passed);
        assertFalse(QuizResult.of(799, 1000).passed);
        assertTrue(QuizResult.of(Integer.MAX_VALUE, Integer.MAX_VALUE).passed);
        assertThrows(IllegalArgumentException.class, () -> QuizResult.of(0, 0));
        assertThrows(IllegalArgumentException.class, () -> QuizResult.of(-1, 10));
        assertThrows(IllegalArgumentException.class, () -> QuizResult.of(11, 10));
    }
}
