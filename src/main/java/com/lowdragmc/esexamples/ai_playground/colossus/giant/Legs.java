package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Rig;
import java.util.HashMap;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Keeps the giant's feet from sliding while it turns further than its clip does: walking it turns on the foot that
 * carries it, and with both on the ground it sets them round one after the other.
 */
final class Legs {

    static final int LEFT = 0;
    static final int RIGHT = 1;

    private static final String[] SIDES = {".L", ".R"};
    /** How high a foot is lifted that is set round. */
    private static final float LIFTS = 0.7f;

    private final Rig rig;
    private final Body body;
    private final Takes takes;
    private final int[] thigh = new int[2];
    private final int[] shin = new int[2];
    private final int[] foot = new int[2];
    /** Where the feet are in each tick of a clip, from the giant's own place, facing north. */
    private final Map<String, Vector3f[][]> feet = new HashMap<>();

    Legs(Rig rig, Body body, Takes takes) {
        this.rig = rig;
        this.body = body;
        this.takes = takes;
        for (int side = 0; side < 2; side++) {
            thigh[side] = rig.indexOf("thigh" + SIDES[side]);
            shin[side] = rig.indexOf("shin" + SIDES[side]);
            foot[side] = rig.indexOf("foot" + SIDES[side]);
        }
    }

    /** Whether the giant lifts one foot after the other in a clip: it can turn on the other one then. */
    boolean steps(String clip) {
        Body.Clip info = body.clip(clip);
        return info.moments().containsKey("step_left") || info.bone() != null && info.bone().startsWith("foot");
    }

    /** The foot that carries the giant at a tick of such a clip: the lower one. */
    int carries(String clip, int frame) {
        return foot(clip, frame, LEFT).y <= foot(clip, frame, RIGHT).y ? LEFT : RIGHT;
    }

    /** How free it is to turn then, 0 to 1: not at all with both feet on the ground. */
    float turns(String clip, int frame) {
        float lifted = Math.abs(foot(clip, frame, LEFT).y - foot(clip, frame, RIGHT).y);
        return Math.clamp((lifted - 0.06f) / 0.4f, 0f, 1f);
    }

    /** Where a foot is, from the giant's own place, facing north. */
    Vector3f foot(String clip, int frame, int side) {
        Vector3f[][] all = feet.computeIfAbsent(clip, name -> new Vector3f[body.clip(name).ticks() + 1][]);
        if (all[frame] == null) {
            all[frame] = new Vector3f[] {trace(clip, frame, LEFT), trace(clip, frame, RIGHT)};
        }
        return all[frame][side];
    }

    private Vector3f trace(String clip, int frame, int side) {
        Take take = takes.take(clip, frame);
        Vector3f at = new Vector3f();
        int bone = foot[side];
        for (; rig.parent(bone) >= 0; bone = rig.parent(bone)) {
            at.add(take.at[bone]);
            take.turn[rig.parent(bone)].transform(at);
        }
        return at.rotateY(-Poser.facing(rig, take.turn[bone])).add(0f, take.at[bone].y, 0f);
    }

    /**
     * The feet of a giant that turns by {@code turn} over {@code ticks} where it stands, {@code gone} of them ago: each
     * stays, and is lifted round in its time.
     */
    void setRound(Vector3f[] at, Quaternionf[] turned, Poser.Place place, float turn, int ticks, int gone) {
        float whole = turn * Poser.smooth(gone / (float) ticks);
        int first = turn > 0 ? LEFT : RIGHT;
        for (int side = 0; side < 2; side++) {
            float part = gone / (float) ticks * 1.8f - (side == first ? 0f : 0.8f);
            float own = turn * Poser.smooth(part) - whole;
            Vector3f to = new Vector3f(at[foot[side]]).sub(place.x(), 0f, place.z()).rotateY(own).add(place.x(), 0f, place.z());
            if (part > 0f && part < 1f) {
                to.y += LIFTS * Math.min(1f, 2f * Math.abs(turn)) * (float) StrictMath.sin(Math.PI * part);
            }
            reach(at, turned, thigh[side], shin[side], foot[side], to);
            turned[foot[side]].premul(new Quaternionf().rotationY(own));
        }
    }

    /** Bends a limb at its middle joint and turns it in its first until its end is at {@code to}; that keeps its turn. */
    static void reach(Vector3f[] at, Quaternionf[] turned, int first, int middle, int end, Vector3f to) {
        Vector3f top = at[first];
        Vector3f upper = new Vector3f(at[middle]).sub(top);
        Vector3f lower = new Vector3f(at[end]).sub(at[middle]);
        Vector3f wanted = new Vector3f(to).sub(top);
        float a = upper.length();
        float b = lower.length();
        float far = Math.clamp(wanted.length(), Math.abs(a - b) + 0.01f, a + b - 0.01f);
        Vector3f axis = new Vector3f(upper).cross(lower);
        if (axis.lengthSquared() < 1e-4f) {
            turned[first].transform(axis.set(1f, 0f, 0f));
        }
        axis.normalize();
        float bends = upper.angle(lower);
        float bend = (float) StrictMath.acos(Math.clamp((far * far - a * a - b * b) / (2f * a * b), -1f, 1f));
        Quaternionf joint = new Quaternionf().rotationAxis(bend - bends, axis);
        joint.transform(lower);
        turned[middle].premul(joint);
        Quaternionf whole = new Quaternionf().rotationTo(new Vector3f(upper).add(lower), wanted);
        turned[first].premul(whole);
        turned[middle].premul(whole);
        at[middle].set(whole.transform(upper)).add(top);
        at[end].set(whole.transform(lower)).add(at[middle]);
    }
}
