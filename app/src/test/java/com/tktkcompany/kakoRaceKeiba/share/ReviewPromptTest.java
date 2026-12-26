package com.tktkcompany.kakoRaceKeiba.share;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.concurrent.TimeUnit;

public class ReviewPromptTest {

    private static final long INSTALLED = TimeUnit.DAYS.toMillis(1000);

    private static long after(int days) {
        return INSTALLED + TimeUnit.DAYS.toMillis(days);
    }

    @Test
    public void notInTheFirstThreeDays() {
        assertFalse(ReviewPrompt.isDue(after(2), INSTALLED, 0, 10, true));
        assertTrue(ReviewPrompt.isDue(after(3), INSTALLED, 0, 1, true));
    }

    @Test
    public void withoutAGoodResultWaitsForFiveDaysOfUse() {
        assertFalse(ReviewPrompt.isDue(after(30), INSTALLED, 0, 4, false));
        assertTrue(ReviewPrompt.isDue(after(30), INSTALLED, 0, 5, false));
    }

    @Test
    public void asksAgainOnlyAfterNinetyDays() {
        assertFalse(ReviewPrompt.isDue(after(99), INSTALLED, after(10), 50, true));
        assertTrue(ReviewPrompt.isDue(after(100), INSTALLED, after(10), 50, true));
    }

    @Test
    public void goodResultIsTopThree() {
        assertTrue(ReviewPrompt.isGoodResult("1"));
        assertTrue(ReviewPrompt.isGoodResult(" 3 "));
        assertFalse(ReviewPrompt.isGoodResult("4"));
        assertFalse(ReviewPrompt.isGoodResult("10"));
        assertFalse(ReviewPrompt.isGoodResult("取消"));
        assertFalse(ReviewPrompt.isGoodResult(null));
    }

    @Test
    public void countsADayOnlyOnce() {
        assertEquals(1, ReviewPrompt.countDay(0, "", "20261226"));
        assertEquals(1, ReviewPrompt.countDay(1, "20261226", "20261226"));
        assertEquals(2, ReviewPrompt.countDay(1, "20261226", "20261227"));
    }
}
