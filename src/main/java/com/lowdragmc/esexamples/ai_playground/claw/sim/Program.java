package com.lowdragmc.esexamples.ai_playground.claw.sim;

/**
 * What the claw does in one try, a tick at a time: it is steered, comes down, closes, goes up, drives to the chute and
 * opens. The player's keys come in as they were held; nothing here is a matter of luck.
 */
public final class Program {

    public enum Phase {
        /** Waits over the chute for a coin. */
        IDLE,
        STEER,
        LOWER,
        CLOSE,
        LIFT,
        CARRY,
        OPEN,
        /** Tilted: the claw hangs limp. */
        SULK
    }

    /** Ticks one may steer before it comes down by itself. */
    public static final int STEER_TICKS = 400;
    /** A second press lets the claw close early, but not at once. */
    private static final int EARLY_AFTER = 5;
    private static final int CLOSE_LEAST = 10;
    private static final int CLOSE_MOST = 24;
    private static final int CARRY_MOST = 130;
    private static final int OPEN_TICKS = 26;
    public static final int SULK_TICKS = 100;
    /** How much of its speed the player's keys may add while it carries. */
    private static final float SWING = 0.6f;
    private static final float LOWEST = Machine.RAIL - 0.2f;

    private final Cabinet cabinet;
    private final Crane crane;
    private final Tuning tuning;
    private Phase phase = Phase.IDLE;
    private int ticks;
    private int still;
    private float winch;
    private float pace = 1f;

    public Program(Cabinet cabinet) {
        this.cabinet = cabinet;
        crane = cabinet.crane;
        tuning = cabinet.tuning;
    }

    public Phase phase() {
        return phase;
    }

    /** Ticks in this phase. */
    public int ticks() {
        return ticks;
    }

    /** A coin went in. */
    public boolean start() {
        if (phase != Phase.IDLE) {
            return false;
        }
        go(Phase.STEER);
        return true;
    }

    /** Too much shaking: whatever it holds is let go. */
    public void sulk() {
        crane.fingers(Crane.Fingers.LIMP);
        go(Phase.SULK);
    }

    /** How fast it lifts, times its usual speed: slower with the Big One. */
    public void pace(float times) {
        pace = times;
    }

    private void go(Phase next) {
        phase = next;
        ticks = 0;
        still = 0;
    }

    /**
     * One tick of keys, then the world's.
     *
     * @param right -1 to 1
     * @param back -1 to 1, towards the player positive
     * @param pressed whether the button went down in this tick
     * @param moves whether the carriage goes on while it is steered; not while it waits for keys that are late
     */
    public void tick(float right, float back, boolean pressed, boolean moves) {
        boolean waits = !moves && (phase == Phase.STEER || phase == Phase.CARRY);
        act(right, back, pressed, waits);
        cabinet.tick();
        // the time one has is counted in one's own ticks
        ticks += waits ? 0 : 1;
    }

    public void tick(float right, float back, boolean pressed) {
        tick(right, back, pressed, true);
    }

    /**
     * The carriage's part of a tick, which depends on nothing else: the driver's own client runs it ahead over the keys
     * that have not come back yet.
     *
     * @return whether it stands over the chute
     */
    public static boolean drive(Rail rail, Phase phase, int ticks, float right, float back, Tuning tuning) {
        switch (phase) {
            case STEER -> rail.drive(right, back, tuning.carriageSpeed, tuning.carriageAcceleration);
            case IDLE -> {
                return rail.driveTo(Machine.HOME_X, Machine.HOME_Z, tuning.homeSpeed, tuning.carriageAcceleration);
            }
            case CARRY -> {
                if (right == 0f && back == 0f || ticks >= CARRY_MOST) {
                    return rail.driveTo(Machine.HOME_X, Machine.HOME_Z, tuning.homeSpeed, tuning.carriageAcceleration * 0.6f);
                }
                float wayX = Machine.HOME_X - rail.x;
                float wayZ = Machine.HOME_Z - rail.z;
                float way = Math.max(0.05f, (float) Math.sqrt(wayX * wayX + wayZ * wayZ));
                rail.drive(wayX / way * 0.5f + right * SWING, wayZ / way * 0.5f + back * SWING, tuning.homeSpeed,
                        tuning.carriageAcceleration);
            }
            default -> rail.drive(0f, 0f, tuning.carriageSpeed, tuning.carriageAcceleration);
        }
        return false;
    }

    private void act(float right, float back, boolean pressed, boolean waits) {
        float top = tuning.cableTop;
        boolean home = !waits && drive(crane.rail, phase, ticks, right, back, tuning);
        switch (phase) {
            case IDLE -> {
                crane.fingers(Crane.Fingers.OPEN);
                reel(top);
            }
            case STEER -> {
                reel(top);
                if (pressed || ticks >= STEER_TICKS) {
                    go(Phase.LOWER);
                    winch = 0f;
                }
            }
            case LOWER -> {
                still = crane.slack() > 0.04f ? still + 1 : 0;
                if (still >= 2 || crane.cable() >= LOWEST || pressed && ticks >= EARLY_AFTER) {
                    // what hangs loose stays so: it sinks in as the fingers push the toys aside
                    crane.fingers(Crane.Fingers.CLOSE);
                    go(Phase.CLOSE);
                } else {
                    winch = Math.min(tuning.lowerSpeed, winch + 5f * Rail.TICK);
                    crane.cable(crane.cable() + winch * Rail.TICK);
                }
            }
            case CLOSE -> {
                still = crane.fingersStill() ? still + 1 : 0;
                if (ticks >= CLOSE_LEAST && still >= 3 || ticks >= CLOSE_MOST) {
                    crane.cable(crane.cable() - crane.slack());
                    crane.fingers(Crane.Fingers.HOLD);
                    winch = 0f;
                    go(Phase.LIFT);
                }
            }
            case LIFT -> {
                float way = crane.cable() - top;
                float speed = Math.min(tuning.liftSpeed * pace, (float) Math.sqrt(2f * tuning.liftAcceleration * Math.max(0f, way)) + 0.05f);
                winch = Math.min(speed, winch + tuning.liftAcceleration * Rail.TICK);
                crane.cable(Math.max(top, crane.cable() - winch * Rail.TICK));
                if (crane.cable() <= top + 1e-4f) {
                    go(Phase.CARRY);
                }
            }
            case CARRY -> {
                if (home && ++still >= 6) {
                    crane.fingers(Crane.Fingers.OPEN);
                    go(Phase.OPEN);
                }
            }
            case OPEN -> {
                if (ticks >= OPEN_TICKS) {
                    go(Phase.IDLE);
                }
            }
            case SULK -> {
                reel(top);
                if (ticks >= SULK_TICKS) {
                    go(Phase.IDLE);
                }
            }
        }
    }

    private void reel(float to) {
        float step = tuning.liftSpeed * Rail.TICK;
        crane.cable(crane.cable() + Math.clamp(to - crane.cable(), -step, step));
    }
}
