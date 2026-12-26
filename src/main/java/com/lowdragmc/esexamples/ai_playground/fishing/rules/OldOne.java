package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fight.Gear;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Moment.Type;
import java.util.List;
import java.util.Random;
import org.joml.Vector3f;

/**
 * The biggest, who swallowed the message: it takes a lure, drags the boat through the bottle, comes at it, dives, leaps over
 * it, and is tired at last. Only its head is reckoned with; the body goes where the head went.
 */
public final class OldOne {

    public enum Phase {
        /** Down in the deep, going round, its light to be seen. */
        LURKS,
        /** To the lure. */
        COMES,
        DRAGS,
        /** Off to a distance, and round towards the boat. */
        TURNS,
        /** Stands and looks at it. From {@link #FIXED} on it does not change its aim. */
        AIMS,
        RAMS,
        DIVES,
        /** Comes up from below, over the boat, and down on the other side. */
        LEAPS,
        /** Lies beside the boat with its mouth open. */
        TIRED,
        /** The message is out: it goes home. */
        GIVES,
        GONE
    }

    private static final float DT = 0.05f;
    /** From nose to tail, blocks. */
    public static final float LONG = 14f;
    public static final int AIM = 34;
    /** So many ticks into aiming the line of the ram is fixed. */
    public static final int FIXED = 16;
    public static final int LEAP = 54;
    private static final float RAM = 11f;
    /**
     * How fast a line goes that is too tight, a part of it each second: at once a little, and more by how much too tight.
     * Far slower than with a fish: its surge comes at once, and who sees it late has to have the time to give line.
     */
    private static final float FRAYS = 0.10f;
    private static final float SNAPS = 1.2f;
    /** How much one surge may be stronger than another. */
    private static final float SURGE = 1.0f;
    /** The leap: how high its head goes over the water, and how deep it is again at its end. */
    private static final float TOP = 5.0f;
    private static final float LANDS = -3.2f;
    private static final float FALLS = 0.4f;
    /** Off its line by so much the boat is safe. */
    public static final float WIDE = 1.75f;

    public Phase phase = Phase.LURKS;
    public int since;
    private int lasts;
    public final Vector3f at = new Vector3f(0f, -8f, 48f);
    public float yaw;
    public float pitch;
    public float speed = 2f;
    public float turns;
    public float stamina = 1f;
    /** Who has it at the line, and in which boat; −1 for nobody. */
    public int who = -1;
    public int boat = -1;
    public float out;
    public float tension;
    public float strain;
    public float snap;
    public int side = 1;
    public Track told;
    private int rounds;
    private int sideFor;
    private boolean hit;
    private int bites;
    private float surge;
    final Vector3f from = new Vector3f();
    final Vector3f towards = new Vector3f();
    private final Vector3f goal = new Vector3f(0f, -7f, 40f);
    private final Vector3f to = new Vector3f();
    private final Vector3f away = new Vector3f();
    private final Random random;
    private final List<Moment> news;

    OldOne(Random random, List<Moment> news) {
        this.random = random;
        this.news = news;
    }

    private void become(Phase next, int lasts) {
        phase = next;
        since = 0;
        this.lasts = lasts;
    }

    private void tell(Type type, float much) {
        news.add(Moment.of(type, boat, 0, much, at));
    }

    public boolean isOn() {
        return who >= 0;
    }

    /** How fast it tires, 1 is as it was made; and one line more in it, and it tires faster. */
    float tires = 1f;
    int helpers;
    /** Seconds by which who rows sees the boat farther on than it is here: a ram is judged by the boat they see. */
    float ahead;

    /**
     * One tick while nobody has it at the line.
     *
     * @param lure where a lure hangs that it may take, or null
     * @return whether it takes it with this step
     */
    boolean lurk(Vector3f lure) {
        since++;
        switch (phase) {
            case LURKS -> {
                if (at.distance(goal) < 3f || since % 200 == 0) {
                    float turn = random.nextFloat() * 6.28f;
                    goal.set(7f * (float) Math.sin(turn), -6.5f - 2f * random.nextFloat(), 32f + 14f * (float) Math.cos(turn));
                }
                swim(goal, 2.6f, 0.9f);
                bites = lure == null ? 0 : bites + 1;
                if (bites > 90) {
                    become(Phase.COMES, 0);
                }
            }
            case COMES -> {
                if (lure == null) {
                    become(Phase.LURKS, 0);
                    bites = 0;
                } else {
                    swim(lure, 4.5f, 1.8f);
                    return at.distance(lure) < 1.6f || since > 160;
                }
            }
            case GIVES -> {
                goal.set(0f, -9.5f, 54f);
                swim(goal, 3.5f, 1.2f);
                if (since > 200) {
                    become(Phase.GONE, 0);
                }
            }
            default -> {
            }
        }
        return false;
    }

    /** It has the lure of {@code who}, who is in {@code boat}. */
    void take(int who, int boat, Vector3f tip) {
        this.who = who;
        this.boat = boat;
        out = at.distance(tip) + 1f;
        snap = 0f;
        tension = 0f;
        become(Phase.DRAGS, 240);
        surge = 1f;
        tell(Type.ROARS, 0f);
    }

    /** The line is off, or the boat went down. */
    void free(float gains) {
        who = -1;
        boat = -1;
        tension = 0f;
        bites = -160;
        stamina = Math.min(1f, stamina + gains);
        become(Phase.LURKS, 0);
    }

    void pluck() {
        tell(Type.PLUCKED, 0f);
        who = -1;
        boat = -1;
        tension = 0f;
        become(Phase.GIVES, 0);
    }

    /** How well the rod is leant, −1 to 1. */
    public float leans(float lean) {
        return phase == Phase.DRAGS ? -side * Math.clamp(lean, -1f, 1f) : 0f;
    }

    public float pull() {
        float now = switch (phase) {
            case DRAGS -> 1.10f + 1.0f * surge;
            case DIVES -> 1.9f;
            case TURNS -> 0.45f;
            case LEAPS -> 0.55f;
            case TIRED -> 0.12f;
            default -> 0f;
        };
        return now * (0.62f + 0.38f * stamina);
    }

    /**
     * One tick at the line. True while it is still on; the line snapped when not.
     *
     * @param boat the boat it has to do with
     */
    boolean fight(Vector3f tip, Hull boat, float lean, boolean reel, boolean give, Gear gear, double tick, float weather) {
        since++;
        surge = Math.max(0f, surge - DT / 0.9f);
        float well = leans(lean);
        float held = pull() * (1f - 0.20f * well);
        float wants = give ? Math.min(held, 0.2f) : held + (reel ? 0.34f + 0.10f * (gear.reels() - 1.6f) : 0f);
        tension += (wants - tension) * 0.28f;
        strain = tension / gear.bears();
        if (strain > 1f) {
            snap += (FRAYS + (strain - 1f) * SNAPS) * DT;
        } else {
            snap = Math.max(0f, snap - 0.5f * DT);
        }
        if (phase == Phase.DRAGS || phase == Phase.DIVES || phase == Phase.TURNS) {
            float work = give ? 0.3f : (reel ? 1.35f : 0.75f) * (1f + 0.35f * well);
            stamina = Math.max(0f, stamina - 0.0078f * tires * work * (1f + 0.4f * helpers) * DT);
        }
        boat(tip, boat, tick, weather);
        out = Math.max(2f, at.distance(tip));
        return snap < 1f;
    }

    private void boat(Vector3f tip, Hull boat, double tick, float weather) {
        to.set(at.x - boat.x, 0f, at.z - boat.z);
        float far = to.length();
        switch (phase) {
            case DRAGS -> {
                if (--sideFor <= 0) {
                    sideFor = 50 + random.nextInt(50);
                    side = -side;
                    surge = 0.5f + SURGE * random.nextFloat();
                }
                if (at.distance(goal) < 5f || since % 90 == 1) {
                    // on to the end of the bottle that is farther
                    float end = at.z > 34f ? 19f + random.nextFloat() * 5f : 50f - random.nextFloat() * 6f;
                    goal.set((random.nextFloat() * 2f - 1f) * 8f, -2.5f - 2.5f * random.nextFloat(), end);
                }
                // to the side it leans to, seen from the boat
                to.normalize();
                away.set(goal).add(to.z * side * 4f, 0f, -to.x * side * 4f);
                swim(away, 5.2f * Math.clamp((17f - far) / 6f, 0.3f, 1f), 1.5f);
                if (stamina <= 0f) {
                    become(Phase.TIRED, 0);
                } else if (since > lasts) {
                    rounds++;
                    if (rounds % 3 == 0) {
                        dive(boat);
                    } else {
                        become(Phase.TURNS, 90);
                    }
                }
            }
            case TURNS -> {
                // off, then round
                if (far < 11f && since < lasts) {
                    if (since == 1 || at.distance(goal) < 2f) {
                        goal.set(-boat.x * 0.5f, -1.6f, boat.z > 33f ? boat.z - 17f : boat.z + 17f);
                    }
                    swim(goal, 6.5f, 2.2f);
                } else {
                    become(Phase.AIMS, AIM);
                    news.add(Moment.of(Type.AIMS, this.boat, 0, AIM, at));
                }
            }
            case AIMS -> {
                if (since <= FIXED) {
                    towards.set(boat.x + boat.vx * 0.5f - at.x, 0f, boat.z + boat.vz * 0.5f - at.z).normalize();
                }
                float wants = (float) Math.atan2(towards.x, towards.z);
                turns = Math.clamp(Sea.wrap(wants - yaw) * 8f, -5f, 5f);
                yaw = Sea.wrap(yaw + turns * DT);
                pitch *= 0.8f;
                speed *= 0.8f;
                at.y += (-0.7f - at.y) * 0.1f;
                if (since >= lasts) {
                    yaw = wants;
                    turns = 0f;
                    pitch = 0f;
                    speed = RAM;
                    hit = false;
                    from.set(at);
                    become(Phase.RAMS, 46);
                }
            }
            case RAMS -> {
                at.fma(RAM * DT, towards);
                at.y = -0.7f;
                yaw = (float) Math.atan2(towards.x, towards.z);
                float x = at.x - boat.x - boat.vx * ahead;
                float z = at.z - boat.z - boat.vz * ahead;
                float past = x * towards.x + z * towards.z;
                float beside = Math.abs(x * towards.z - z * towards.x);
                if (!hit && Math.abs(past) < 1.6f && beside < WIDE) {
                    hit = true;
                    tell(Type.RAMS, 0f);
                    boat.vx += towards.x * 3.5f;
                    boat.vz += towards.z * 3.5f;
                    boat.spin += (random.nextBoolean() ? 1.6f : -1.6f);
                }
                boolean wall = Bottle.clear(at, away) < 1.2f;
                if (past > 7f || since > lasts || wall && past > 0f) {
                    if (!hit) {
                        tell(Type.MISSES, 0f);
                        stamina = Math.max(0f, stamina - 0.05f);
                    }
                    speed = 5f;
                    if (rounds % 3 == 1) {
                        drag();
                    } else {
                        dive(boat);
                    }
                }
            }
            case DIVES -> {
                swim(goal, 6f, 2.4f);
                if (since > lasts || since > 50 && at.distance(goal) < 2f) {
                    leap(boat);
                }
            }
            case LEAPS -> {
                float t = since / (float) LEAP;
                Vector3f before = new Vector3f(at);
                from.lerp(towards, t, at);
                at.y += 4f * t * (1f - t) * (TOP - (from.y + LANDS) / 2f);
                at.sub(before, to);
                float fast = to.length();
                speed = fast / DT;
                pitch = (float) Math.asin(Math.clamp(to.y / Math.max(1e-3f, fast), -1f, 1f));
                yaw = (float) Math.atan2(to.x, to.z);
                turns = 0f;
                if (before.y < 0f && at.y >= 0f) {
                    tell(Type.BREACH, 0f);
                }
                if (before.y > 0f && at.y <= 0f) {
                    tell(Type.CRASH, 0f);
                    surge = 0f;
                }
                if (since >= LEAP) {
                    speed = 5f;
                    drag();
                }
            }
            case TIRED -> {
                // up beside the boat, its head towards it
                float sin = (float) Math.sin(boat.yaw);
                float cos = (float) Math.cos(boat.yaw);
                float flank = (at.x - boat.x) * cos - (at.z - boat.z) * sin >= 0f ? 1f : -1f;
                goal.set(boat.x + cos * flank * 2.3f, Water.high(at.x, at.z, tick, weather) - 0.25f, boat.z - sin * flank * 2.3f);
                goal.sub(at, to);
                float there = to.length();
                speed = Math.min(3f, there * 1.5f);
                if (there > 0.05f) {
                    at.fma(Math.min(1f, speed * DT / there), to);
                }
                float wants = (float) Math.atan2(boat.x - at.x, boat.z - at.z);
                turns = Math.clamp(Sea.wrap(wants - yaw) * 3f, -1.5f, 1.5f);
                yaw = Sea.wrap(yaw + turns * DT);
                pitch += (0.12f - pitch) * 0.1f;
            }
            default -> {
            }
        }
    }

    public boolean mayBePlucked() {
        return phase == Phase.TIRED && since > 40;
    }

    private void drag() {
        become(Phase.DRAGS, 200 + random.nextInt(100));
        sideFor = 0;
        goal.set(at);
    }

    /** Down, to where it will come up from: across the bottle from the boat if there is room, else along it. */
    private void dive(Hull boat) {
        float turn = boat.yaw + (float) Math.PI / 2 + (random.nextFloat() - 0.5f) * 0.6f;
        for (int i = 0; i < 8; i++) {
            float x = 8f * (float) Math.sin(turn);
            float z = 8f * (float) Math.cos(turn);
            if (at.distanceSquared(boat.x + x, at.y, boat.z + z) > at.distanceSquared(boat.x - x, at.y, boat.z - z)) {
                x = -x;
                z = -z;
            }
            goal.set(boat.x + x, -7.5f, boat.z + z);
            if (fits(boat.x + x, boat.z + z) && fits(boat.x - x, boat.z - z)) {
                break;
            }
            turn += 0.45f;
        }
        inside(goal);
        become(Phase.DIVES, 100);
        surge = 1f;
        tell(Type.DIVES, 0f);
    }

    private void leap(Hull boat) {
        from.set(at);
        to.set(boat.x - at.x, 0f, boat.z - at.z);
        float far = Math.max(1f, to.length());
        towards.set(boat.x, LANDS, boat.z).fma(8.5f / far, to);
        inside(towards);
        become(Phase.LEAPS, LEAP);
    }

    private static boolean fits(float x, float z) {
        return z > 14f && z < 53f && Math.abs(x) < 11.5f;
    }

    private static void inside(Vector3f p) {
        p.z = Math.clamp(p.z, 13f, 54f);
        p.x = Math.clamp(p.x, -11.5f, 11.5f);
    }

    private void swim(Vector3f goal, float fast, float nimble) {
        float was = at.y;
        Vector3f way = goal.sub(at, new Vector3f());
        way.normalize();
        Vector3f nose = new Vector3f(at.x + 2.5f * (float) Math.sin(yaw), at.y, at.z + 2.5f * (float) Math.cos(yaw));
        float free = Bottle.clear(nose, away);
        if (free < 2.2f) {
            way.fma((2.2f - free) * 0.7f, away);
        }
        float turn = Sea.wrap((float) Math.atan2(way.x, way.z) - yaw);
        float wants = Math.clamp(turn * 2f, -nimble, nimble);
        turns += Math.clamp(wants - turns, -0.25f, 0.25f);
        yaw = Sea.wrap(yaw + turns * DT);
        pitch += Math.clamp(Math.clamp((float) Math.atan2(way.y, Math.hypot(way.x, way.z)), -0.8f, 0.8f) - pitch, -0.06f, 0.06f);
        speed += Math.clamp(fast - speed, -0.3f, 0.3f);
        float flat = speed * (float) Math.cos(pitch) * DT;
        at.add(flat * (float) Math.sin(yaw), speed * (float) Math.sin(pitch) * DT, flat * (float) Math.cos(yaw));
        Bottle.pushOut(at, 0.9f);
        // whose line went in the middle of its leap falls back
        at.y = Math.min(at.y, was > -0.6f ? Math.max(-0.6f, was - FALLS) : -0.6f);
        if (was > 0f && at.y <= 0f) {
            tell(Type.DIVES, 0f);
        }
    }
}
