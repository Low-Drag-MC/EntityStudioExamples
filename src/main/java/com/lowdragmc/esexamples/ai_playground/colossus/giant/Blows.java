package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Frame;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Rig;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Tuning;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Whom the giant's acts strike. A blow is worked out from the acts alone, for the stretch of the giant's time somebody has
 * just lived through: they are struck by what they saw, however late the server hears of it.
 */
public final class Blows {

    /** The shock wave of a stomp: how fast it runs, from where, and how far. */
    public static final float RING_SPEED = 13f;

    public static final float RING_FROM = 2.5f;
    public static final float RING_TO = 17f;
    /** Feet higher than this over the floor let it pass. */
    public static final float RING_HIGH = 0.55f;

    public static final float RING_HARM = 22f;
    public static final float CRUSH = 2.4f;
    public static final float CRUSH_HARM = 45f;

    public static final float SLAM = 3.4f;
    public static final float SLAM_HARM = 45f;

    public static final float SWEEP = 2.2f;
    public static final float SWEEP_HARM = 28f;

    public static final float SWAT = 3.2f;
    public static final float SWAT_HARM = 18f;
    /** For somebody hanging on: harm, and strength. */
    public static final float SWAT_HELD_HARM = 8f;

    public static final float SWAT_HELD_GRIP = 40f;

    /** Ticks a boulder flies, and how high over the straight way it rises half way. */
    public static final int BOULDER_TICKS = 28;

    public static final float BOULDER_RISE = 5f;
    public static final float BOULDER = 4f;
    public static final float BOULDER_HARM = 38f;
    public static final float BOULDER_SIZE = 1.3f;

    public static final float STEP = 1.9f;
    public static final float STEP_HARM = 12f;

    public static final float KNEE = 2.6f;

    public enum Kind {
        RING,
        CRUSH,
        SLAM,
        SWEEP,
        SWAT,
        BOULDER,
        STEP
    }

    /**
     * @param id      known by it: nobody takes the same twice
     * @param throwing how fast they fly from it, blocks a second
     * @param grip    strength it costs
     * @param loosens whether it throws them off the giant
     */
    public record Blow(int id, Kind kind, float harm, Vector3f throwing, float grip, boolean loosens) {}

    /** Where somebody is: their feet, in the arena's space. */
    public record Whom(Vector3fc feet, boolean onGiant, boolean braced, boolean rolling, int lastBlow) {}

    private final Body body;
    private final Rig rig;
    private final Poser poser;
    private final Timeline timeline;

    public Blows(Body body, Poser poser) {
        this.body = body;
        this.poser = poser;
        this.rig = poser.rig();
        this.timeline = poser.timeline();
    }

    /** The tick a moment of an act comes at, or −1 when the act is over before, or begins after it. */
    public int tickOf(int index, float moment) {
        List<Act> acts = timeline.acts();
        Act act = acts.get(index);
        int into = Math.round(moment * 20f);
        int tick = act.start() + into - act.from();
        boolean cut = index + 1 < acts.size() && acts.get(index + 1).start() <= tick;
        return into < act.from() || cut ? -1 : tick;
    }

    private int tickOf(int index, String moment) {
        return tickOf(index, body.clip(timeline.acts().get(index).clip()).moment(moment));
    }

    /** Where what strikes in a clip is at {@code tick}, in the arena's space. */
    public Vector3f striker(String clip, int tick) {
        Body.Clip info = body.clip(clip);
        int bone = rig.indexOf(info.bone());
        return poser.frame(tick).toArena(bone, rig.into(bone, info.at()), new Vector3f());
    }

    /** The first blow that finds {@code whom} after tick {@code from} and up to {@code to}, or null. */
    @Nullable
    public Blow against(Whom whom, int from, int to) {
        List<Act> acts = timeline.acts();
        for (int i = 0; i < acts.size(); i++) {
            Blow blow = against(acts.get(i), i, whom, from, to);
            if (blow != null && blow.id != whom.lastBlow) {
                return blow;
            }
        }
        return null;
    }

    private Blow against(Act act, int index, Whom whom, int from, int to) {
        if (act.start() > to) {
            return null;
        }
        return switch (act.clip()) {
            case "stomp" -> stomp(act, index, whom, from, to);
            case "slam" -> {
                int hit = tickOf(index, "hit");
                yield within(hit, from, to) && !whom.onGiant
                        ? burst(act, Kind.SLAM, 0, striker(act.clip(), hit), whom, SLAM, SLAM_HARM, 9f)
                        : null;
            }
            case "sweep" -> sweep(act, index, whom, from, to);
            case "swat" -> swat(act, index, whom, from, to);
            case "throw" -> boulder(act, index, whom, from, to);
            case "kneel" -> {
                int hit = tickOf(index, "hit");
                yield within(hit, from, to) && !whom.onGiant
                        ? burst(act, Kind.STEP, 0, striker(act.clip(), hit), whom, KNEE, STEP_HARM, 7f)
                        : null;
            }
            case "walk", "turn_left", "turn_right" -> step(act, index, whom, from, to);
            default -> null;
        };
    }

    private static boolean within(int tick, int from, int to) {
        return tick >= 0 && tick > from && tick <= to;
    }

    private static Vector3f away(Vector3fc from, Vector3fc to, float fast, float up) {
        Vector3f way = new Vector3f(to).sub(from);
        way.y = 0f;
        if (way.lengthSquared() < 1e-4f) {
            way.set(0f, 0f, 1f);
        }
        return way.normalize(fast).add(0f, up, 0f);
    }

    private static float level(Vector3fc a, Vector3fc b) {
        return (float) Math.sqrt((a.x() - b.x()) * (a.x() - b.x()) + (a.z() - b.z()) * (a.z() - b.z()));
    }

    /** All within {@code radius} on the ground. */
    private Blow burst(Act act, Kind kind, int part, Vector3f at, Whom whom, float radius, float harm, float fast) {
        if (level(at, whom.feet) > radius || whom.feet.y() > at.y + 2.5f) {
            return null;
        }
        return new Blow(act.id() * 8 + part, kind, harm, away(at, whom.feet, fast, 6f), 0f, false);
    }

    private Blow stomp(Act act, int index, Whom whom, int from, int to) {
        int hit = tickOf(index, "hit");
        if (hit < 0 || to < hit || whom.onGiant) {
            return null;
        }
        Vector3f at = striker(act.clip(), hit);
        at.y = 0f;
        if (within(hit, from, to)) {
            Blow crushed = burst(act, Kind.CRUSH, 0, at, whom, CRUSH, CRUSH_HARM, 8f);
            if (crushed != null) {
                return crushed;
            }
        }
        float far = level(at, whom.feet);
        boolean passes = ring(hit, from) < far && ring(hit, to) >= far && far <= RING_TO && far > CRUSH;
        if (!passes || whom.feet.y() > RING_HIGH || whom.rolling) {
            return null;
        }
        return new Blow(act.id() * 8 + 1, Kind.RING, RING_HARM, away(at, whom.feet, 6f, 6f), 0f, false);
    }

    /** How far a stomp's ring has run at {@code tick}. */
    public static float ring(int hit, int tick) {
        return tick <= hit ? 0f : RING_FROM + (tick - hit) * RING_SPEED / 20f;
    }

    private Blow sweep(Act act, int index, Whom whom, int from, int to) {
        if (whom.onGiant || whom.rolling) {
            return null;
        }
        int begins = tickOf(index, "from");
        int ends = tickOf(index, "to");
        for (int tick = Math.max(from + 1, begins); begins >= 0 && tick <= Math.min(to, ends); tick++) {
            Frame frame = poser.frame(tick);
            Vector3f elbow = frame.at[rig.indexOf("forearm.R")];
            Vector3f fist = striker(act.clip(), tick);
            Vector3f middle = new Vector3f(whom.feet).add(0f, 0.9f, 0f);
            if (segment(elbow, fist, middle) < SWEEP) {
                Vector3f way = new Vector3f(fist).sub(striker(act.clip(), tick - 1));
                way.y = 0f;
                if (way.lengthSquared() < 1e-6f) {
                    way.set(1f, 0f, 0f);
                }
                return new Blow(
                        act.id() * 8, Kind.SWEEP, SWEEP_HARM, way.normalize(12f).add(0f, 6.5f, 0f), 0f, false);
            }
        }
        return null;
    }

    private static float segment(Vector3f a, Vector3f b, Vector3f p) {
        Vector3f along = new Vector3f(b).sub(a);
        float t = new Vector3f(p).sub(a).dot(along) / Math.max(1e-6f, along.lengthSquared());
        return along.mul(Math.max(0f, Math.min(1f, t))).add(a).distance(p);
    }

    private Blow swat(Act act, int index, Whom whom, int from, int to) {
        int hit = tickOf(index, "hit");
        if (!within(hit, from, to) || !whom.onGiant) {
            return null;
        }
        Vector3f palm = striker(act.clip(), hit);
        Vector3f chest = new Vector3f(whom.feet).add(0f, Tuning.CHEST, 0f);
        if (palm.distance(chest) > SWAT) {
            return null;
        }
        Vector3f way = away(palm, chest, 7f, 5f);
        return whom.braced
                ? new Blow(act.id() * 8, Kind.SWAT, SWAT_HELD_HARM, way, SWAT_HELD_GRIP, false)
                : new Blow(act.id() * 8, Kind.SWAT, SWAT_HARM, way, 0f, true);
    }

    private Blow step(Act act, int index, Whom whom, int from, int to) {
        if (whom.onGiant) {
            return null;
        }
        Body.Clip clip = body.clip(act.clip());
        for (String side : new String[] {"R", "L"}) {
            float moment = clip.moment(side.equals("R") ? "step_right" : "step_left");
            int hit = tickOf(index, moment);
            if (within(hit, from, to)) {
                Vector3f foot = new Vector3f(poser.frame(hit).at[rig.indexOf("foot." + side)]);
                foot.y = 0f;
                Blow blow = burst(act, Kind.STEP, side.equals("R") ? 0 : 1, foot, whom, STEP, STEP_HARM, 7f);
                if (blow != null) {
                    return blow;
                }
            }
        }
        return null;
    }

    // ---- the boulder

    /** A boulder's way: from {@code from} at tick {@code start} to {@code to} at tick {@code end}, there or before a stone. */
    public record Flight(int start, int end, Vector3f from, Vector3f to, Vector3f stopped) {

        /** Where it is at a tick. */
        public Vector3f at(float tick) {
            float t = Math.max(0f, Math.min(1f, (tick - start) / BOULDER_TICKS));
            Vector3f place = new Vector3f(from).lerp(to, t);
            place.y += 4f * BOULDER_RISE * t * (1f - t);
            return place;
        }
    }

    /** The boulder of a throwing act, or null when it never lets go of one. */
    @Nullable
    public Flight flight(int index) {
        Act act = timeline.acts().get(index);
        int release = act.clip().equals("throw") ? tickOf(index, "release") : -1;
        if (release < 0) {
            return null;
        }
        Vector3f from = striker(act.clip(), release);
        Flight free = new Flight(
                release, release + BOULDER_TICKS, from, new Vector3f(act.targetX(), 0.5f, act.targetZ()), null);
        for (int tick = release + 1; tick < free.end; tick++) {
            Vector3f at = free.at(tick);
            if (Ground.blocked(at.x, at.y - BOULDER_SIZE * 0.5f, at.z, BOULDER_SIZE * 0.6f)) {
                return new Flight(release, tick, from, free.to, at);
            }
        }
        return free;
    }

    private Blow boulder(Act act, int index, Whom whom, int from, int to) {
        Flight flight = whom.onGiant ? null : flight(index);
        if (flight == null || !within(flight.end, from, to)) {
            return null;
        }
        Vector3f at = flight.at(flight.end);
        float far = level(at, whom.feet);
        if (far > BOULDER || whom.feet.y() > at.y + 2f || flight.stopped != null && Ground.hides(at.x, at.z, whom.feet.x(), whom.feet.z())) {
            return null;
        }
        float harm = BOULDER_HARM * (1f - 0.6f * far / BOULDER);
        return new Blow(act.id() * 8, Kind.BOULDER, harm, away(at, whom.feet, 8f, 6f), 0f, false);
    }

    // ---- shaking

    /** Whether the giant lies or falls for good: it carries whoever is on it down, and nobody tires. */
    public boolean carries(int tick) {
        String does = timeline.at(tick).clip();
        return does.equals("fall") || does.equals("dead") || does.equals("sleep");
    }

    /** How hard {@code bone} is shaken at a tick: 1 so that nobody stays on without hanging on. */
    public float shaking(int tick, int bone) {
        int index = timeline.indexAt(tick);
        Act act = timeline.acts().get(index);
        List<Body.Shaken> parts = body.clip(act.clip()).shaken();
        float hard = 0f;
        for (Body.Shaken part : parts) {
            float into = (tick - act.start() + act.from()) / 20f;
            if (into >= part.from() && into <= part.to() && hard < part.hard() && isOn(part.bones(), bone)) {
                hard = part.hard();
            }
        }
        return hard;
    }

    private boolean isOn(List<String> tops, int bone) {
        for (int b = bone; b >= 0; b = rig.parent(b)) {
            if (tops.contains(rig.name(b))) {
                return true;
            }
        }
        return false;
    }

    /** Applies {@code blow} to somebody's state: the harm, and what it costs them. */
    public static void take(Climb c, Blow blow) {
        c.blow = blow.id;
        c.harm += blow.harm;
        c.grip = Math.max(0f, c.grip - blow.grip);
        c.charge = 0;
    }
}
