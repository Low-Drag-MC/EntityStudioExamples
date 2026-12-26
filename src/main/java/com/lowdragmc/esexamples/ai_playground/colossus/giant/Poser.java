package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Frame;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Rig;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where the giant's bones are at a tick, out of its timeline. The same acts give the same bones on every machine. One is
 * one side's: it keeps the frames it has worked out.
 */
public final class Poser {

    private static final int KEPT = 128;
    private static final String FIST = "hand.R";

    private final Rig rig;
    private final Body body;
    private final Takes takes;
    private final Timeline timeline;
    private final Legs legs;
    private final Frame[] frames = new Frame[KEPT];
    private final int[] ticks = new int[KEPT];
    private int version = -1;

    private final int spine;
    private final int chest;
    private final int neck;
    private final int head;
    private final int hand;

    public Poser(Rig rig, Body body, Takes takes, Timeline timeline) {
        this.rig = rig;
        this.body = body;
        this.takes = takes;
        this.timeline = timeline;
        legs = new Legs(rig, body, takes);
        spine = rig.indexOf("spine");
        chest = rig.indexOf("chest");
        neck = rig.indexOf("neck");
        head = rig.indexOf("head");
        hand = rig.indexOf(FIST);
    }

    public Rig rig() {
        return rig;
    }

    public Timeline timeline() {
        return timeline;
    }

    /** Where the giant stands and which way it faces. */
    public record Place(float x, float z, float yaw) {

        Place to(Place other, float part) {
            return new Place(
                    x + (other.x - x) * part, z + (other.z - z) * part, yaw + wrap(other.yaw - yaw) * part);
        }
    }

    /** Everything of a moment that is blended. */
    private static final class Mix {
        final Take take;
        Place place;
        float lean;
        /** How much the fist is kept as high as the clip has it, however far the giant bends to reach further or less. */
        float level;
        float gazeYaw;
        float gazePitch;

        Mix(int bones) {
            take = new Take(bones);
        }
    }

    public Frame frame(int tick) {
        if (version != timeline.version()) {
            version = timeline.version();
            java.util.Arrays.fill(frames, null);
        }
        int slot = Math.floorMod(tick, KEPT);
        if (frames[slot] == null || ticks[slot] != tick) {
            frames[slot] = pose(tick);
            ticks[slot] = tick;
        }
        return frames[slot];
    }

    /** Where the act on at {@code tick} has brought the giant, of itself: what the next one begins from. */
    public Place place(int tick) {
        int index = timeline.indexAt(tick);
        return place(timeline.acts().get(index), tick);
    }

    private Frame pose(int tick) {
        Mix mix = mix(timeline.indexAt(tick), tick);
        int bones = rig.size();
        Vector3f[] at = new Vector3f[bones];
        Quaternionf[] turn = new Quaternionf[bones];
        Quaternionf stands = new Quaternionf().rotationY(mix.place.yaw);
        for (int i = 0; i < bones; i++) {
            int parent = rig.parent(i);
            if (parent < 0) {
                turn[i] = new Quaternionf(stands).mul(mix.take.turn[i]);
                at[i] = stands.transform(new Vector3f(mix.take.at[i])).add(mix.place.x, 0f, mix.place.z);
                continue;
            }
            turn[i] = new Quaternionf(turn[parent]).mul(mix.take.turn[i]);
            at[i] = turn[parent].transform(new Vector3f(mix.take.at[i])).add(at[parent]);
            if ((i == spine || i == chest) && mix.lean != 0f) {
                turned(turn[i], stands, 0f, -mix.lean / 2);
            }
            if ((i == neck || i == head) && (mix.gazeYaw != 0f || mix.gazePitch != 0f)) {
                turned(turn[i], stands, mix.gazeYaw / 2, mix.gazePitch / 2);
            }
        }
        if (mix.level > 0f && mix.lean != 0f) {
            Vector3f to = new Vector3f(at[hand]);
            to.y += (upright(mix, hand).y - to.y) * mix.level;
            Legs.reach(at, turn, rig.parent(rig.parent(hand)), rig.parent(hand), hand, to);
        }
        Act act = timeline.at(tick);
        int gone = tick - act.start();
        if (gone > 0 && gone < act.turnTicks() && act.turn() != 0f && !legs.steps(act.clip())) {
            legs.setRound(at, turn, mix.place, act.turn(), act.turnTicks(), gone);
        }
        return new Frame(at, turn);
    }

    /** Where a bone would be if the giant did not bend. */
    private Vector3f upright(Mix mix, int bone) {
        Vector3f at = new Vector3f();
        for (int i = bone; i >= 0; i = rig.parent(i)) {
            at.add(mix.take.at[i]);
            if (rig.parent(i) >= 0) {
                mix.take.turn[rig.parent(i)].transform(at);
            }
        }
        return at;
    }

    /** Turns {@code bone} further, about the giant's own up and its own right. */
    private static void turned(Quaternionf bone, Quaternionf stands, float left, float up) {
        Quaternionf by = new Quaternionf(stands).rotateY(left).rotateX(up).mul(new Quaternionf(stands).conjugate());
        bone.premul(by);
    }

    private Mix mix(int index, int tick) {
        Act act = timeline.acts().get(index);
        Mix mix = new Mix(rig.size());
        int frame = frame(act, tick - act.start());
        mix.take.set(takes.take(act.clip(), frame));
        Quaternionf root = mix.take.turn[0];
        root.premul(new Quaternionf().rotationY(-facing(root)));
        mix.take.at[0].x = 0f;
        mix.take.at[0].z = 0f;
        mix.place = place(act, tick);
        mix.lean = act.lean();
        mix.level = act.lean() != 0f && FIST.equals(body.clip(act.clip()).bone()) ? 1f : 0f;
        mix.gazeYaw = act.gazeYaw();
        mix.gazePitch = act.gazePitch();
        int gone = tick - act.start();
        if (index == 0 || gone >= act.blend()) {
            return mix;
        }
        Mix was = mix(index - 1, tick);
        float part = smooth(gone / (float) act.blend());
        for (int i = 0; i < rig.size(); i++) {
            was.take.at[i].lerp(mix.take.at[i], part, mix.take.at[i]);
            was.take.turn[i].slerp(mix.take.turn[i], part, mix.take.turn[i]);
        }
        mix.place = was.place.to(mix.place, part);
        mix.lean = was.lean + (mix.lean - was.lean) * part;
        mix.level = was.level + (mix.level - was.level) * part;
        mix.gazeYaw = was.gazeYaw + (mix.gazeYaw - was.gazeYaw) * part;
        mix.gazePitch = was.gazePitch + (mix.gazePitch - was.gazePitch) * part;
        return mix;
    }

    /** The clip's tick {@code gone} ticks into {@code act}. */
    private int frame(Act act, int gone) {
        Body.Clip clip = body.clip(act.clip());
        int into = Math.max(0, gone) + act.from();
        return clip.loop() ? into % clip.ticks() : Math.min(into, clip.ticks());
    }

    private Place place(Act act, int tick) {
        int gone = Math.max(0, tick - act.start());
        if (act.turn() != 0f && legs.steps(act.clip())) {
            return steered(act, gone);
        }
        Place moved = moved(act, gone);
        float extra = extra(act, gone);
        Vector3f way = new Vector3f(moved.x, 0f, moved.z).rotateY(act.yaw() + extra);
        return new Place(act.x() + way.x, act.z() + way.z, act.yaw() + extra + moved.yaw);
    }

    /** How far {@code act} has turned the giant besides what its clip turns. */
    private float extra(Act act, int gone) {
        int over = turnTicks(act);
        return act.turn() * (act.turnTicks() > 0 ? smooth(gone / (float) over) : Math.min(1f, gone / (float) over));
    }

    private int turnTicks(Act act) {
        return act.turnTicks() > 0 ? act.turnTicks() : Math.max(1, body.clip(act.clip()).ticks() - act.from());
    }

    /** Going on foot and turning: while one foot is in the air, about the other, which so stays where it is. */
    private Place steered(Act act, int gone) {
        int over = turnTicks(act);
        float all = 0f;
        for (int i = 1; i <= over; i++) {
            all += legs.turns(act.clip(), frame(act, i));
        }
        Vector3f at = new Vector3f(act.x(), 0f, act.z());
        Vector3f way = new Vector3f();
        Place was = new Place(0f, 0f, 0f);
        float turned = 0f;
        for (int i = 1; i <= Math.min(gone, over); i++) {
            Place now = moved(act, i);
            int frame = frame(act, i);
            float more = act.turn() * (all > 0f ? legs.turns(act.clip(), frame) / all : 1f / over);
            at.add(way.set(now.x - was.x, 0f, now.z - was.z).rotateY(act.yaw() + turned));
            Vector3f foot = new Vector3f(legs.foot(act.clip(), frame, legs.carries(act.clip(), frame)));
            foot.y = 0f;
            foot.rotateY(act.yaw() + turned + now.yaw);
            at.add(foot).sub(foot.rotateY(more));
            turned += more;
            was = now;
        }
        Place now = moved(act, gone);
        at.add(way.set(now.x - was.x, 0f, now.z - was.z).rotateY(act.yaw() + turned));
        return new Place(at.x, at.z, act.yaw() + turned + now.yaw);
    }

    /** How far {@code act}'s clip itself has brought the giant, from the arena's middle, facing north. */
    private Place moved(Act act, int gone) {
        Body.Clip clip = body.clip(act.clip());
        int into = gone + act.from();
        Place now;
        if (clip.loop()) {
            Place round = after(new Place(0f, 0f, 0f), travel(act.clip(), 0), travel(act.clip(), clip.ticks()));
            now = travel(act.clip(), into % clip.ticks());
            for (int i = into / clip.ticks(); i > 0; i--) {
                now = after(round, new Place(0f, 0f, 0f), now);
            }
        } else {
            now = travel(act.clip(), Math.min(into, clip.ticks()));
        }
        return after(new Place(0f, 0f, 0f), travel(act.clip(), act.from()), now);
    }

    /** How far the clip's own root has gone at a frame. */
    private Place travel(String clip, int frame) {
        Take take = takes.take(clip, frame);
        return new Place(take.at[0].x, take.at[0].z, facing(take.turn[0]));
    }

    /** Where something that went from {@code a} to {@code b} ends, when it sets out from {@code base}. */
    private static Place after(Place base, Place a, Place b) {
        Vector3f way = new Vector3f(b.x - a.x, 0f, b.z - a.z).rotateY(base.yaw - a.yaw);
        return new Place(base.x + way.x, base.z + way.z, base.yaw + wrap(b.yaw - a.yaw));
    }

    /** Which way the giant faces with its first bone so turned: that bone's own axes are the model's affair. */
    private float facing(Quaternionf root) {
        return facing(rig, root);
    }

    static float facing(Rig rig, Quaternionf root) {
        return heading(new Quaternionf(root).mul(new Quaternionf(rig.turn(0)).conjugate()));
    }

    /** Which way a turned front points along the ground, to the left from north. */
    public static float heading(Quaternionf turn) {
        Vector3f front = turn.transform(new Vector3f(0f, 0f, -1f));
        return bearing(front.x, front.z);
    }

    /** Which way something lies along the ground, to the left from north. */
    public static float bearing(float x, float z) {
        return (float) StrictMath.atan2(-x, -z);
    }

    public static float wrap(float angle) {
        float turns = (float) Math.floor(angle / (2 * Math.PI) + 0.5);
        return (float) (angle - turns * 2 * Math.PI);
    }

    static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }
}
