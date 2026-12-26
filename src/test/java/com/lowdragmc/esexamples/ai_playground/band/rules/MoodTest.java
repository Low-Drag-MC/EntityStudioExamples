package com.lowdragmc.esexamples.ai_playground.band.rules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MoodTest {

    /** After so many notes, of ten of which so many are missed and every second other is perfect. */
    private static float after(Level level, int notes, int missedOfTen) {
        float mood = Mood.BEGINS;
        for (int i = 0; i < notes; i++) {
            boolean missed = i % 10 < missedOfTen;
            boolean perfect = !missed && i % 2 == 0;
            mood = Mood.after(mood, level, perfect ? 1 : 0, missed || perfect ? 0 : 1, 0, missed ? 1 : 0, 0, 1);
        }
        return mood;
    }

    @Test
    void whoPlaysNothingIsBooedOffButNotOnEasy() {
        assertTrue(Mood.isOver(after(Level.NORMAL, 100, 10), Level.NORMAL));
        assertTrue(Mood.isOver(after(Level.HARD, 100, 10), Level.HARD));
        assertFalse(Mood.isOver(after(Level.EASY, 300, 10), Level.EASY));
    }

    @Test
    void whoHitsMostStays() {
        assertTrue(after(Level.NORMAL, 200, 2) > Mood.BEGINS);
        assertTrue(after(Level.HARD, 280, 1) > Mood.BEGINS);
        assertTrue(after(Level.NORMAL, 200, 0) > Mood.RAVES);
    }

    @Test
    void ofMoreWhoPlayEachIsAPart() {
        float alone = Mood.after(0.5f, Level.NORMAL, 0, 0, 0, 5, 0, 1);
        float four = Mood.after(0.5f, Level.NORMAL, 0, 0, 0, 5, 0, 4);
        assertTrue(alone < four && four < 0.5f);
    }
}
