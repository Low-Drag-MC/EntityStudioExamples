package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Rig;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/** Turns and bends the giant so that what strikes in a clip comes down where it is meant to. */
public final class Aim {

    private static final float LEAST_LEAN = -0.2f;
    private static final float MOST_LEAN = 0.3f;
    private static final int LEANS = 11;

    /** Where a clip strikes when it is begun at the arena's middle, facing north: for one lean after the other. */
    private final Map<String, Vector3f[]> lands = new HashMap<>();

    private final Body body;
    private final Legs legs;

    public Aim(Body body, Rig rig, Takes takes, String... clips) {
        this.body = body;
        legs = new Legs(rig, body, takes);
        Timeline scratch = new Timeline();
        Poser poser = new Poser(rig, body, takes, scratch);
        Blows blows = new Blows(body, poser);
        for (String clip : clips) {
            Vector3f[] at = new Vector3f[LEANS];
            for (int i = 0; i < LEANS; i++) {
                scratch.set(List.of(Act.of(clip, 0).leaning(lean(i))));
                at[i] = blows.striker(clip, Math.round(body.clip(clip).moment("hit") * 20f));
            }
            lands.put(clip, at);
        }
    }

    private static float lean(float i) {
        return LEAST_LEAN + (MOST_LEAN - LEAST_LEAN) * i / (LEANS - 1);
    }

    private static float far(Vector3f at) {
        return (float) Math.sqrt(at.x * at.x + at.z * at.z);
    }

    /** What the giant turns about in {@code clip}, from its own place, facing north. */
    private Vector3f pivot(String clip) {
        if (!legs.steps(clip)) {
            return new Vector3f();
        }
        int hit = body.clip(clip).tick("hit");
        return new Vector3f(legs.foot(clip, hit / 2, legs.carries(clip, hit / 2))).mul(1f, 0f, 1f);
    }

    /** Where {@code clip} strikes unbent, from the giant's own place, facing north. */
    public Vector3f lands(String clip) {
        return lands(clip, 0f);
    }

    public Vector3f lands(String clip, float lean) {
        Vector3f[] at = lands.get(clip);
        float i = Math.clamp((lean - LEAST_LEAN) / (MOST_LEAN - LEAST_LEAN), 0f, 1f) * (LEANS - 1);
        int low = Math.min(LEANS - 2, (int) i);
        return new Vector3f(at[low]).lerp(at[low + 1], i - low);
    }

    /** The nearest and the furthest a clip reaches along the ground. */
    public float least(String clip) {
        return far(lands.get(clip)[LEANS - 1]) < far(lands.get(clip)[0]) ? far(lands.get(clip)[LEANS - 1]) : far(lands.get(clip)[0]);
    }

    public float most(String clip) {
        return Math.max(far(lands.get(clip)[LEANS - 1]), far(lands.get(clip)[0]));
    }

    /**
     * {@code act}, begun with the giant at {@code from}, turned by no more than {@code turn} and bent so that it strikes
     * as near {@code x}, {@code z} as it can.
     */
    public Act at(Act act, Poser.Place from, float x, float z, float turn, int turnTicks) {
        float wanted = (float) Math.sqrt((x - from.x()) * (x - from.x()) + (z - from.z()) * (z - from.z()));
        float lean = 0f;
        float best = Float.MAX_VALUE;
        for (int i = 0; i <= 40; i++) {
            float tried = lean(i * (LEANS - 1) / 40f);
            float off = Math.abs(far(lands(act.clip(), tried)) - wanted);
            if (off < best - 1e-4f) {
                best = off;
                lean = tried;
            }
        }
        Vector3f lands = lands(act.clip(), lean);
        Vector3f pivot = pivot(act.clip());
        Vector3f to = new Vector3f(x - from.x(), 0f, z - from.z()).rotateY(-from.yaw()).sub(pivot);
        float by = Poser.wrap(Poser.bearing(to.x, to.z) - Poser.bearing(lands.x - pivot.x, lands.z - pivot.z));
        return act.leaning(lean).turning(Math.clamp(by, -turn, turn), turnTicks);
    }
}
