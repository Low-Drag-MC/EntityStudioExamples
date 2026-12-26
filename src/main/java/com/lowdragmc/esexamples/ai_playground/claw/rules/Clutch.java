package com.lowdragmc.esexamples.ai_playground.claw.rules;

import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;

/** The claw as somebody: what it feels and what it looks at, from what the machine does. */
public final class Clutch {
    /** Looks at whoever steers it. */
    public static final int AT_PLAYER = 0;
    /** Looks away, ashamed or offended. */
    public static final int AWAY = 1;
    /** Any other number is the toy it looks at. */
    public static final int FIRST_TOY = 2;

    private static final int SLEEPS_AFTER = 20 * 25;
    private static final int PROUD_TICKS = 70;
    private static final int SORRY_TICKS = 55;
    /** Now and then it looks up at the player, for so long. */
    private static final int GLANCES_EVERY = 90;
    private static final int GLANCE = 22;

    private Mood mood = Mood.SLEEPY;
    private int lookAt = AWAY;
    private int lasts;
    private int ticks;
    private int quiet;

    public Mood mood() {
        return mood;
    }

    public int lookAt() {
        return lookAt;
    }

    /**
     * @param under the toy below the claw, or -1
     * @param held the toy in the claw, or -1
     * @param visited whether anybody is near
     */
    public void tick(Phase phase, int under, int held, boolean visited) {
        ticks++;
        if (lasts > 0) {
            lasts--;
        }
        quiet = visited || phase != Phase.IDLE ? 0 : quiet + 1;
        boolean glances = ticks % GLANCES_EVERY < GLANCE;
        switch (phase) {
            case SULK -> feel(Mood.SULKING, AWAY, 0);
            case STEER -> feel(Mood.CURIOUS, glances || under < 0 ? AT_PLAYER : under, 0);
            case LOWER -> feel(Mood.CURIOUS, under < 0 ? AT_PLAYER : under, 0);
            case CLOSE -> feel(Mood.STRAINING, under < 0 ? AWAY : under, 0);
            case LIFT -> {
                if (held >= 0) {
                    feel(Mood.STRAINING, held, 0);
                }
            }
            case CARRY -> {
                if (held >= 0) {
                    feel(Mood.PROUD, glances ? AT_PLAYER : held, 0);
                }
            }
            default -> {
                if (lasts == 0) {
                    feel(quiet > SLEEPS_AFTER ? Mood.SLEEPY : Mood.CURIOUS, quiet > SLEEPS_AFTER ? AWAY : AT_PLAYER, 0);
                }
            }
        }
    }

    /** What it held is gone: at first it looks after it, then nowhere. */
    public void lost(int toy) {
        feel(Mood.SORRY, toy, SORRY_TICKS);
    }

    public void empty() {
        feel(Mood.SORRY, AWAY, SORRY_TICKS);
    }

    public void won() {
        feel(Mood.PROUD, AT_PLAYER, PROUD_TICKS);
    }

    private void feel(Mood next, int at, int forTicks) {
        mood = next;
        lookAt = at;
        lasts = Math.max(lasts, forTicks);
        if (forTicks > 0) {
            lasts = forTicks;
        }
    }
}
