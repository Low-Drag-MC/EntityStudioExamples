package com.lowdragmc.esexamples.ai_playground.band.rules;

import java.util.List;

/** One player's points: every ten notes in a row they count for one time more, and twice that while the great croak lasts. */
public final class Tally {

    public static final int MOST_TIMES = 4;
    private static final int ROW = 10;
    /** What a long note gives for each second it is held. */
    private static final int HOLDING = 60;
    /** How many perfect notes the great croak takes, and how many seconds it lasts. */
    public static final float CROAK_NEEDS = 24f;
    public static final float CROAKS = 8f;
    /** The share of all points from which each star is given. */
    private static final float[] STARS = {0.12f, 0.30f, 0.50f, 0.68f, 0.84f};

    private final int[] hits = new int[Grade.values().length];
    private float score;
    private int row;
    private int longest;
    private int missed;
    private int strays;
    private float croak;
    private float croaking;

    /** @return what the hit gave */
    public int hit(Grade grade) {
        row++;
        longest = Math.max(longest, row);
        hits[grade.ordinal()]++;
        int points = grade.points * times();
        score += points;
        if (croaking <= 0f) {
            croak = Math.min(1f, croak + grade.croaks / CROAK_NEEDS);
        }
        return points;
    }

    public void miss() {
        missed++;
        row = 0;
    }

    /** @param breaks whether that ends the row */
    public void stray(boolean breaks) {
        strays++;
        if (breaks) {
            row = 0;
        }
    }

    public void drop() {
        row = 0;
    }

    /** {@code seconds} go by, with {@code holds} long notes being held. */
    public void advance(float seconds, int holds) {
        score += HOLDING * seconds * holds * times();
        croaking = Math.max(0f, croaking - seconds);
    }

    /** Lets out the great croak; false when it is not ready. */
    public boolean croak() {
        if (!isReady()) {
            return false;
        }
        croak = 0f;
        croaking = CROAKS;
        return true;
    }

    /** How many times a note counts now. */
    public int times() {
        return rowTimes(row) * (croaking > 0f ? 2 : 1);
    }

    private static int rowTimes(int row) {
        return Math.min(MOST_TIMES, 1 + row / ROW);
    }

    /** How far it is to the next time more: 0 to 1, and 1 when there is none. */
    public float toNext() {
        return rowTimes(row) == MOST_TIMES ? 1f : (row % ROW) / (float) ROW;
    }

    public int score() {
        return Math.round(score);
    }

    public int row() {
        return row;
    }

    public int longest() {
        return longest;
    }

    public int count(Grade grade) {
        return hits[grade.ordinal()];
    }

    public int missed() {
        return missed;
    }

    public int strays() {
        return strays;
    }

    public int hits() {
        int all = 0;
        for (int count : hits) {
            all += count;
        }
        return all;
    }

    /** How full the great croak is: 0 to 1. */
    public float charge() {
        return croaking > 0f ? croaking / CROAKS : croak;
    }

    public boolean isReady() {
        return croak >= 1f - 1e-4f && croaking <= 0f;
    }

    public boolean isCroaking() {
        return croaking > 0f;
    }

    /** What a chart gives when every note of it is perfect, without the great croak. */
    public static int most(List<Note> notes) {
        float sum = 0f;
        for (int i = 0; i < notes.size(); i++) {
            sum += (Grade.PERFECT.points + HOLDING * notes.get(i).hold()) * rowTimes(i + 1);
        }
        return Math.round(sum);
    }

    /** How many notes of a chart have come by {@code time}. */
    public static int due(List<Note> notes, float time) {
        int due = 0;
        while (due < notes.size() && notes.get(due).at() <= time) {
            due++;
        }
        return due;
    }

    /** How many of five stars {@code score} is, of at best {@code most}. */
    public static int stars(int score, int most) {
        int stars = 0;
        while (stars < STARS.length && score >= STARS[stars] * most) {
            stars++;
        }
        return stars;
    }

    /** The points from which star number {@code star}, from 0, is given. */
    public static int needs(int star, int most) {
        return (int) Math.ceil(STARS[star] * most);
    }
}
