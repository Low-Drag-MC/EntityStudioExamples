package com.lowdragmc.esexamples.ai_playground.gravity.rules;

/** The points of a game. A kill by gravity counts double, and each further one of the same flip once more. */
public final class Score {

    /** How many kills one flip goes on counting up for. */
    public static final int MOST = 5;
    /** What a kill by gravity gives back to who turned the room. */
    public static final float HEALS = 8f;

    private int points;
    private int kills;
    private int byGravity;
    private int streak;
    /** How many this turn has killed. */
    private int fallen;
    private int longest;
    private int turns;
    private int ticks;

    public void reset() {
        points = 0;
        kills = 0;
        byGravity = 0;
        streak = 0;
        fallen = 0;
        longest = 0;
        turns = 0;
        ticks = 0;
    }

    /** A tick of the game has gone by. */
    void tick() {
        ticks++;
    }

    /** The room was turned: what falls from here on is this turn's. */
    public void flipped() {
        turns++;
        streak = 0;
        fallen = 0;
    }

    /** Counts a kill, and says what it was worth. */
    public int killed(FoeKind kind, Harm.Cause cause) {
        kills++;
        int worth = kind.points();
        if (cause.isGravity()) {
            byGravity++;
            streak = Math.min(MOST, streak + 1);
            longest = Math.max(longest, ++fallen);
            worth *= 1 + streak;
        }
        points += worth;
        return worth;
    }

    public int points() {
        return points;
    }

    public int kills() {
        return kills;
    }

    public int killsByGravity() {
        return byGravity;
    }

    /** How many times over the next kill of this turn would count, less one. */
    public int streak() {
        return streak;
    }

    /** The most that one turn has killed. */
    public int longest() {
        return longest;
    }

    public int turns() {
        return turns;
    }

    public int seconds() {
        return ticks / 20;
    }
}
