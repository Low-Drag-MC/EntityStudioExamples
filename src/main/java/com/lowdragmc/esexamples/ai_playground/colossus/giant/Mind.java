package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Seals;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What the giant does next: by where everybody is, how many of its seals are left, and what it did last. It thinks as an
 * act comes to its end; only what it feels cuts one short.
 */
public final class Mind {

    /** Which part of the giant somebody is on. */
    public enum Where {
        GROUND,
        LEGS,
        BODY,
        LEFT_ARM,
        RIGHT_ARM,
        HEAD
    }

    /**
     * @param vx     how fast they go, blocks a second
     * @param hidden whether a stone stands between them and the giant
     */
    public record Someone(int id, float x, float y, float z, float vx, float vz, Where where, boolean hidden) {

        boolean climbs() {
            return where != Where.GROUND;
        }
    }

    public enum Stage {
        ASLEEP,
        AWAKE,
        /** Brought to its knee. */
        DOWN,
        DEAD
    }

    /** Acts are told this many ticks before they begin, so that every client has them in time. */
    public static final int LEAD = 4;

    /** Somebody this near for so many ticks wakes it. */
    static final float WAKES = 20f;

    static final int WAKES_AFTER = 15;
    /** Ticks alone before it lies down again. */
    static final int ALONE = 240;

    /** Ticks it stands still after an attack, by how many seals are broken. */
    private static final int[] BREATH = {36, 26, 16};
    /** Ticks between two shakes with somebody on it: the fewest, and how many more at most. */
    private static final int[] CALM = {100, 75, 40};

    private static final int CALM_MORE = 40;
    /** And before one that answers a blow, and how long it is quiet after a shake even so: for one good plunge. */
    private static final int ANSWERS = 26;

    private static final int[] QUIET = {56, 48, 42};

    /** Ticks its fist stays in the ground, and how many more with somebody on that arm. */
    static final int STUCK = 100;

    static final int STUCK_MORE = 40;
    /** Ticks it stays on its knee, unless a seal is struck meanwhile. */
    public static final int KNEELS = 160;

    private static final int HALF_WALK = 36;
    private static final float HALF_WALK_FAR = 5f;
    /** The most it turns in that. */
    private static final float WALK_TURN = 0.7f;

    private static final float NEAR = 6.5f;
    private static final float SWEEP_LEAST = 6.8f;
    private static final float SWEEP_MOST = 11f;
    private static final float FAR = 17f;
    /** Bearings: what it strikes at, and what it turns round to rather than walk in a bow. */
    private static final float AHEAD = 0.85f;

    private static final float BEHIND = 1.2f;
    private static final float TURN_CLIP = (float) Math.toRadians(45);

    /** Ticks into a clip at which its aim is taken for good. */
    private static final int SLAM_AIMED = 24;

    private static final int THROW_AIMED = 32;

    private static final Map<String, Integer> WAITS =
            Map.of("stomp", 110, "slam", 170, "sweep", 130, "throw", 130, "swat", 150);

    /** An act, and how many ticks of it. */
    private record Step(Act act, int ticks) {}

    /** A step settled only when it comes to it. */
    private interface Later {
        Step at(int tick, List<Someone> people);
    }

    private final Body body;
    private final Timeline timeline;
    private final Poser poser;
    private final Aim aim;
    private final Seals seals;
    private final RandomGenerator random;

    private Stage stage = Stage.ASLEEP;
    /** When the act on ends, unless it is cut. */
    private int until;

    private final Deque<Later> plan = new ArrayDeque<>();
    private final Map<String, Integer> ready = new HashMap<>();
    private int nextShake;
    /** When the last shake ends or ended. */
    private int shaken;
    private int stirred;
    private int alone;

    public Mind(Body body, Poser poser, Aim aim, Seals seals, RandomGenerator random) {
        this.body = body;
        this.poser = poser;
        this.timeline = poser.timeline();
        this.aim = aim;
        this.seals = seals;
        this.random = random;
    }

    public Stage stage() {
        return stage;
    }

    /** The act to begin next, asked once a tick; null to go on. */
    @Nullable
    public Act think(int now, List<Someone> people) {
        alone = people.isEmpty() ? alone + 1 : 0;
        if (stage == Stage.ASLEEP) {
            return asleep(now, people);
        }
        if (now + LEAD < until || stage == Stage.DEAD && plan.isEmpty()) {
            return null;
        }
        int at = Math.max(until, now + LEAD);
        Step step;
        if (!plan.isEmpty()) {
            step = plan.poll().at(at, people);
        } else if (alone > ALONE) {
            stage = Stage.ASLEEP;
            stirred = 0;
            step = new Step(act("sleep").blending(40), 0);
        } else {
            stage = Stage.AWAKE;
            step = choose(at, people);
        }
        return begin(step, at);
    }

    private Act begin(Step step, int at) {
        until = at + step.ticks;
        return step.act.starting(at);
    }

    @Nullable
    private Act asleep(int now, List<Someone> people) {
        Poser.Place here = poser.place(now);
        boolean stirs = false;
        for (Someone each : people) {
            stirs |= each.climbs() || far(here, each) < WAKES;
        }
        stirred = stirs ? stirred + 1 : 0;
        if (stirred < WAKES_AFTER) {
            return null;
        }
        stage = Stage.AWAKE;
        nextShake = now + 240;
        return begin(whole(act("wake")), now + LEAD);
    }

    private static Act act(String clip) {
        return Act.of(clip, 0);
    }

    private Step whole(Act act) {
        return new Step(act, body.clip(act.clip()).ticks() - act.from());
    }

    /** What a table has for as many seals as are broken; its last once they all are. */
    private int byBroken(int[] table) {
        return table[Math.min(seals.broken(), table.length - 1)];
    }

    // ---- what it feels ----

    /** A seal is struck and holds: it shakes before long. */
    public void struck(int now) {
        nextShake = Math.min(nextShake, Math.max(now + ANSWERS, shaken + byBroken(QUIET)));
        String does = timeline.last().clip();
        boolean waits = does.equals("walk") || does.equals("idle") || does.startsWith("turn");
        if (stage == Stage.DOWN && does.equals("kneeling")) {
            until = Math.min(until, now + ANSWERS);
        } else if (stage == Stage.AWAKE && waits) {
            plan.clear();
            until = Math.min(until, Math.max(now + LEAD, nextShake));
        }
    }

    /** A seal has broken, and it drops what it does. */
    public void broke(int now, boolean kneels) {
        plan.clear();
        until = now + LEAD;
        nextShake = now + 150;
        if (seals.broken() == seals.count()) {
            stage = Stage.DEAD;
            plan.add((at, people) -> whole(act("fall").blending(12)));
            plan.add((at, people) -> new Step(act("dead").blending(12), 0));
        } else if (kneels) {
            stage = Stage.DOWN;
            plan.add((at, people) -> whole(act("kneel").blending(6)));
            plan.add((at, people) -> new Step(act("kneeling"), KNEELS));
            plan.add((at, people) -> whole(act("rise")));
        } else {
            plan.add((at, people) -> whole(act("hurt").blending(4)));
        }
    }

    // ---- what it chooses ----

    private Step choose(int at, List<Someone> people) {
        Poser.Place here = poser.place(at);
        Someone climber = null;
        Someone target = null;
        for (Someone each : people) {
            if (each.climbs()) {
                climber = climber == null || each.where.ordinal() > climber.where.ordinal() ? each : climber;
            } else if (target == null || worth(here, each) < worth(here, target)) {
                target = each;
            }
        }
        if (climber == null) {
            nextShake = Math.max(nextShake, at + 50);
        } else if (at >= nextShake) {
            return shake(climber, at);
        }
        return target == null ? wander(here, climber != null) : against(at, here, target);
    }

    /** The less, the sooner somebody is gone for. */
    private static float worth(Poser.Place here, Someone each) {
        return far(here, each) + 4f * Math.abs(bearing(here, each)) + (each.hidden ? 8f : 0f);
    }

    private static float far(Poser.Place here, Someone each) {
        float x = each.x - here.x();
        float z = each.z - here.z();
        return (float) Math.sqrt(x * x + z * z);
    }

    /** To its left of where it faces. */
    private static float bearing(Poser.Place here, Someone each) {
        return Poser.wrap(Poser.bearing(each.x - here.x(), each.z - here.z()) - here.yaw());
    }

    private boolean ready(String clip, int at) {
        return at >= ready.getOrDefault(clip, 0);
    }

    private void used(String clip, int at) {
        ready.put(clip, at + WAITS.get(clip));
    }

    private Step shake(Someone climber, int at) {
        Step step;
        if (climber.where == Where.HEAD) {
            step = whole(act("shake_head"));
        } else if (climber.where == Where.RIGHT_ARM && ready("swat", at)) {
            used("swat", at);
            step = whole(act("swat"));
        } else {
            step = whole(act("shake"));
        }
        shaken = at + step.ticks;
        nextShake = shaken + byBroken(CALM) + random.nextInt(CALM_MORE);
        return step;
    }

    private Step against(int at, Poser.Place here, Someone target) {
        float bearing = bearing(here, target);
        float far = far(here, target);
        boolean ahead = Math.abs(bearing) < AHEAD;
        boolean comes = staysIn(here, bearing);
        Map<String, Integer> could = new TreeMap<>();
        if (far < NEAR && ready("stomp", at)) {
            could.put("stomp", 3);
        }
        if (ahead && far > aim.least("slam") - 2f && far < aim.most("slam") + 2f && ready("slam", at)) {
            could.put("slam", 4);
        }
        if (ahead && far > SWEEP_LEAST && far < SWEEP_MOST && ready("sweep", at)) {
            could.put("sweep", 2);
        }
        // where it cannot follow, a stone does
        boolean away = far > FAR || !comes && far > aim.most("slam");
        if (ahead && away && !target.hidden && ready("throw", at)) {
            could.put("throw", 3);
        }
        int all = could.values().stream().mapToInt(Integer::intValue).sum();
        if (all > 0) {
            int pick = random.nextInt(all);
            for (Map.Entry<String, Integer> each : could.entrySet()) {
                pick -= each.getValue();
                if (pick < 0) {
                    used(each.getKey(), at);
                    return attack(each.getKey(), here, target, bearing);
                }
            }
        }
        if (Math.abs(bearing) > (comes ? BEHIND : AHEAD)) {
            return turnRound(bearing);
        }
        if (far > NEAR && comes) {
            return walk(bearing);
        }
        return new Step(gazing(act("idle"), here, target), 24);
    }

    private Step attack(String clip, Poser.Place here, Someone target, float bearing) {
        float turn = Math.clamp(bearing, -AHEAD, AHEAD);
        switch (clip) {
            case "slam" -> {
                plan.add((at, people) -> slamDown(at, here(people, target)));
                plan.add((at, people) -> new Step(act("slam_stuck").leaning(lastLean()), stuck(people)));
                plan.add((at, people) -> whole(act("slam_up").leaning(lastLean() / 2)));
                breathe(target.id);
                return new Step(aim.at(act(clip), here, target.x, target.z, AHEAD, SLAM_AIMED), SLAM_AIMED);
            }
            case "throw" -> {
                plan.add((at, people) -> letGo(at, here(people, target)));
                breathe(target.id);
                return new Step(act(clip).turning(turn, THROW_AIMED).at(target.x, target.z, target.id), THROW_AIMED);
            }
            case "stomp" -> {
                breathe(target.id);
                return whole(aim.at(act(clip), here, target.x, target.z, 0.5f, 24).leaning(0f));
            }
            default -> {
                breathe(target.id);
                return whole(act(clip).turning(turn, 24));
            }
        }
    }

    private float lastLean() {
        return timeline.last().lean();
    }

    /** Where somebody is by now, or was when they are gone from the list. */
    private static Someone here(List<Someone> people, Someone meant) {
        for (Someone each : people) {
            if (each.id == meant.id) {
                return each;
            }
        }
        return meant;
    }

    private Step slamDown(int at, Someone target) {
        Poser.Place here = poser.place(at);
        Act act = aim.at(act("slam"), here, target.x + target.vx * 0.3f, target.z + target.vz * 0.3f, 0.4f, 14);
        return whole(act.from(SLAM_AIMED));
    }

    private int stuck(List<Someone> people) {
        for (Someone each : people) {
            if (each.where == Where.RIGHT_ARM) {
                return STUCK + STUCK_MORE;
            }
        }
        return STUCK;
    }

    private Step letGo(int at, Someone target) {
        Poser.Place here = poser.place(at);
        float flies = 0.6f * Blows.BOULDER_TICKS / 20f;
        float turn = Math.clamp(bearing(here, target), -0.4f, 0.4f);
        return whole(act("throw")
                .turning(turn, 10)
                .from(THROW_AIMED)
                .at(target.x + target.vx * flies, target.z + target.vz * flies, target.id));
    }

    private void breathe(int looksAt) {
        plan.add((at, people) -> {
            Someone target = null;
            for (Someone each : people) {
                target = each.id == looksAt ? each : target;
            }
            Act act = act("idle");
            return new Step(target == null ? act : gazing(act, poser.place(at), target), byBroken(BREATH));
        });
    }

    private static Act gazing(Act act, Poser.Place here, Someone target) {
        if (target.climbs()) {
            return act;
        }
        float down = (float) Math.atan2(target.y - 21f, Math.max(4f, far(here, target)));
        return act.gazing(Math.clamp(bearing(here, target), -1f, 1f), Math.clamp(down, -0.7f, 0.2f));
    }

    private Step wander(Poser.Place here, boolean carries) {
        if (random.nextInt(carries ? 5 : 2) == 0) {
            return new Step(act("idle"), 40);
        }
        float turn = random.nextFloat(-WALK_TURN, WALK_TURN);
        if (!staysIn(here, turn)) {
            turn = Poser.wrap(Poser.bearing(-here.x(), -here.z()) - here.yaw());
            if (Math.abs(turn) > WALK_TURN) {
                return turnRound(turn);
            }
        }
        return walk(turn);
    }

    private Step turnRound(float bearing) {
        float more = Math.clamp(Math.abs(bearing) - TURN_CLIP, 0f, 0.8f);
        return whole(bearing > 0 ? act("turn_left").turning(more, 0) : act("turn_right").turning(-more, 0));
    }

    /** Walks on for a step, turning as it goes; from where the last one ended. */
    private Step walk(float turn) {
        Act last = timeline.last();
        boolean on = last.clip().equals("walk") && until > 0;
        int from = on ? (last.from() + HALF_WALK) % (2 * HALF_WALK) : 0;
        Act act = act("walk").turning(Math.clamp(turn, -WALK_TURN, WALK_TURN), HALF_WALK).from(from);
        return new Step(on ? act.blending(0) : act, HALF_WALK);
    }

    private static boolean staysIn(Poser.Place here, float turn) {
        float way = here.yaw() + Math.clamp(turn, -WALK_TURN, WALK_TURN) / 2;
        double x = here.x() - Math.sin(way) * HALF_WALK_FAR;
        double z = here.z() - Math.cos(way) * HALF_WALK_FAR;
        double now = here.x() * here.x() + here.z() * here.z();
        return x * x + z * z < Math.max(Ground.GIANT_RADIUS * Ground.GIANT_RADIUS, now - 1);
    }
}
