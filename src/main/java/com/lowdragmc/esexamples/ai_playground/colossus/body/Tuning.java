package com.lowdragmc.esexamples.ai_playground.colossus.body;

/** Every number of how somebody moves over the giant, and of what it costs them. Blocks, seconds. */
public final class Tuning {

    private Tuning() {}

    /** Of the ball that touches the giant. */
    public static final float BALL = 0.35f;
    /** From the feet up to the ball, on foot and hanging. */
    public static final float FOOT = BALL;

    public static final float CHEST = 1.05f;
    /** Room round the chest of who stands: nearer than this the giant pushes them away, and so fast at most. */
    public static final float SHOULDERS = 0.28f;

    public static final float PUSHED = 4f;
    /** What the hands reach further than the ball: on foot, and in the air. */
    public static final float REACH = 0.35f;

    /** How high over the feet the hands reach an edge to pull oneself up on, jumping. */
    public static final float MOUNT = 1.9f;

    /** How high something in the way is gone over without a jump. */
    public static final float VAULT = 1.3f;

    public static final float CLIMB_SPEED = 2.5f;
    public static final float WALK_SPEED = 4.3f;
    /** With the sword up, on foot. */
    public static final float RAISED_SPEED = 1.4f;

    public static final float JUMP = 8.4f;
    /** Off a wall: away from it and up. */
    public static final float KICK_OUT = 4.5f;

    public static final float KICK_UP = 6.5f;

    public static final float HOP = 3.0f;
    public static final float SHORTEST_HOP = 0.9f;
    public static final int HOP_TICKS = 9;

    /** A walked-down step no higher than this is stepped, not a drop. */
    public static final float STEP = 0.5f;
    /** Ticks of pushing against moss before it is gripped. */
    public static final int PRESS_TICKS = 3;

    /** And of pushing over an edge before one climbs down it; at once while hanging on is asked for. */
    public static final int EDGE_TICKS = 7;

    public static final int SLIDE_TICKS = 9;
    public static final float SLIDE_SPEED = 3.5f;

    // what strength it costs, a second

    public static final float GRIP = 100f;
    public static final float HANG_COST = 3f;
    public static final float CLIMB_COST = 7f;
    /** Hanging on tight while it shakes, on a wall and on foot. */
    public static final float BRACE_COST = 14f;

    public static final float BRACE_FOOT_COST = 14f;
    public static final float RAISE_COST = 8f;
    /** Once. */
    public static final float HOP_COST = 12f;

    public static final float REST = 35f;
    /** Standing on moss. */
    public static final float REST_ON_MOSS = 12f;
    /** Ticks on foot before strength comes back. */
    public static final int REST_AFTER = 8;

    /** Ticks of shaking that throw off whoever does not hang on. */
    public static final int LOOSE_TICKS = 7;
    /** Of its shaking, what one can walk through. */
    public static final float SHAKEN = 0.3f;

    /** Ticks nothing is gripped after letting go, after a kick off a wall, and after being thrown off. */
    public static final int LET_GO_TICKS = 7;

    public static final int KICK_TICKS = 5;
    public static final int THROWN_TICKS = 14;

    /** Ticks to raise the sword all the way, and the fewest that make a plunge. */
    public static final int CHARGE_TICKS = 24;

    public static final int CHARGE_LEAST = 4;
    public static final int RECOVER_TICKS = 10;
    /** How near the chest a seal must be to be struck. */
    public static final float STRIKE_REACH = 1.9f;

    public static final int ROLL_TICKS = 11;
    public static final int ROLL_AGAIN = 22;
    public static final float ROLL_SPEED = 7.5f;
    /** A roll asked for no longer than this before landing breaks the fall. */
    public static final int ROLL_BREAKS = 8;

    /** Landing faster than this hurts, and how much for each block a second over it. */
    public static final float SAFE_FALL = 13f;

    public static final float FALL_HARM = 3.6f;
    /** What is left of a fall's harm after a roll, and on something soft. */
    public static final float ROLLED = 0.35f;

    public static final float SOFT = 0.1f;

    /** How fast the body catches up with a change of footing, of its distance a second. */
    public static final float CATCH_UP = 11f;
    /** And how fast it turns: of the angle a second. */
    public static final float TURN_RATE = 12f;
}
