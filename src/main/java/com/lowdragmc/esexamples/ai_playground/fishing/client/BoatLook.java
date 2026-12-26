package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Hull;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Rocking;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Rower;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import java.util.ArrayDeque;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A boat as this client shows it: who rows it here has it answer at once ({@link Rower}), for all others it goes between
 * the places the server told. How it lies in the water is nobody's news: it is worked out here, over the water as it is
 * shown, so the boat, the water and those in the boat always fit.
 */
final class BoatLook {

    private record Heard(int tick, Hull hull) {}

    private static final float SWEEP = 0.55f;
    /** Seconds after a stroke in which another is still expected. */
    private static final float RESTS = 0.6f;

    private final Place place;
    private final PrefabInstance tree;
    private final ArrayDeque<Heard> heard = new ArrayDeque<>();
    final Rower rower = new Rower();
    private Report.Boat last;

    private final Hull before = new Hull();
    final Hull now = new Hull();
    private final Rocking rockedBefore = new Rocking();
    final Rocking rocked = new Rocking();
    private boolean known;
    private int planks = Voyage.PLANKS;
    private float sinks;
    /** To the side of −x and of +x: how far each oar is round and up, radians. */
    private final ESObject[] oars = new ESObject[2];
    private final float[] sweeps = new float[2];
    private final float[] dips = {0.12f, 0.12f};
    /** Seconds since the last stroke. */
    private float rests = 99f;

    BoatLook(Level level, Place place) {
        this.place = place;
        tree = LocalPrefabs.spawn(level, Parts.BOAT, place.origin(), new Quaternionf(), null);
        oars[0] = tree.root().findByName(Parts.OAR + "L");
        oars[1] = tree.root().findByName(Parts.OAR + "R");
    }

    void hear(int tick, Report.Boat news, Hull other) {
        last = news;
        heard.addLast(new Heard(tick, news.hull()));
        while (heard.size() > 20) {
            heard.removeFirst();
        }
        if (rower.knows()) {
            rower.hear(news.done(), news.hull(), news.pull(), other);
        }
    }

    /** What was told of it so far counts for nothing any more. */
    void forget() {
        heard.clear();
    }

    boolean isKnown() {
        return known;
    }

    /** This client's player sits down at the oars, or gets up. */
    void rows(boolean mine) {
        if (mine && !rower.knows() && last != null) {
            rower.begin(last.hull());
        } else if (!mine && rower.knows()) {
            rower.end();
        }
    }

    /**
     * One tick.
     *
     * @param show the tick of the voyage that is shown
     */
    void tick(double show, float weather, int planks) {
        before.set(now);
        rockedBefore.set(rocked);
        if (rower.knows()) {
            rower.shown(now);
        } else if (!heard.isEmpty()) {
            between(show);
        } else {
            return;
        }
        if (!known || Math.hypot(now.x - before.x, now.z - before.z) > 3) {
            known = true;
            before.set(now);
            rocked.settle(now, show, weather);
            rockedBefore.set(rocked);
        } else {
            rocked.step(now, show, weather, 0f, 0.05f);
        }
        holds(planks);
    }

    /** So many planks are whole; without one it goes down. */
    private void holds(int planks) {
        if (planks != this.planks) {
            this.planks = planks;
            for (int i = 0; i < Voyage.PLANKS; i++) {
                ESObject plank = tree.root().findByName(Parts.PLANK + i);
                if (plank != null) {
                    plank.setVisible(i < planks);
                }
            }
        }
        sinks = Math.clamp(sinks + (planks <= 0 ? 0.03f : -0.1f), 0f, 2.5f);
    }

    /** Between the two that were told round that time, by where each of them was going. */
    private void between(double show) {
        Heard from = heard.peekFirst();
        Heard to = null;
        for (Heard one : heard) {
            if (one.tick <= show) {
                from = one;
            } else {
                to = one;
                break;
            }
        }
        while (heard.peekFirst() != from && heard.size() > 2) {
            heard.removeFirst();
        }
        now.set(from.hull);
        double since = show - from.tick;
        if (to == null) {
            // no news yet: on as it went, for a moment
            float t = (float) Math.clamp(since, 0, 5) / 20f;
            now.x += from.hull.vx * t;
            now.z += from.hull.vz * t;
            now.yaw += from.hull.spin * t;
            return;
        }
        double ticks = to.tick - from.tick;
        if (ticks > 6) {
            // it lay still, and was told again only as it went
            double wait = ticks - 2;
            if (since < wait) {
                return;
            }
            since -= wait;
            ticks = 2;
        }
        float s = (float) Math.clamp(since / ticks, 0, 1);
        float t = (float) ticks / 20f;
        now.x = bow(from.hull.x, from.hull.vx * t, to.hull.x, to.hull.vx * t, s);
        now.z = bow(from.hull.z, from.hull.vz * t, to.hull.z, to.hull.vz * t, s);
        now.yaw = bow(from.hull.yaw, from.hull.spin * t, to.hull.yaw, to.hull.spin * t, s);
        now.spin = Mth.lerp(s, from.hull.spin, to.hull.spin);
        now.vx = Mth.lerp(s, from.hull.vx, to.hull.vx);
        now.vz = Mth.lerp(s, from.hull.vz, to.hull.vz);
        if (from.hull.stroke > 0) {
            now.stroke = Math.min(Hull.STROKE - 1, from.hull.stroke + (int) since);
        }
    }

    private static float bow(float a, float da, float b, float db, float s) {
        float s2 = s * s;
        float s3 = s2 * s;
        return (2 * s3 - 3 * s2 + 1) * a + (s3 - 2 * s2 + s) * da + (3 * s2 - 2 * s3) * b + (s3 - s2) * db;
    }

    /** It lies at {@code at}, whole, and nobody rows it. */
    void moored(Hull at, double show) {
        holds(Voyage.PLANKS);
        heard.clear();
        before.set(at);
        now.set(at);
        rockedBefore.set(rocked);
        if (known) {
            rocked.step(now, show, 0f, 0f, 0.05f);
        } else {
            known = true;
            rocked.settle(now, show, 0f);
            rockedBefore.set(rocked);
        }
    }

    /** Its middle, as it is drawn. */
    Vector3f at(float partial) {
        return new Vector3f(Mth.lerp(partial, before.x, now.x), Mth.lerp(partial, rockedBefore.y, rocked.y) - sinks, Mth.lerp(partial, before.z, now.z));
    }

    void frame(float seconds, float partial) {
        if (!known) {
            return;
        }
        tree.place(place.level(at(partial)), lies(partial));
        oars(seconds, partial);
    }

    /** How it lies in the level. */
    Quaternionf lies(float partial) {
        return place.facing(yaw(partial), pitch(partial), roll(partial) + sinks * 0.3f);
    }

    /** A place of its prefab, in the rules' places, as it is drawn. */
    Vector3f on(Vector3f prefab, float partial) {
        Vector3f off = new Quaternionf(place.turned()).conjugate().mul(lies(partial)).transform(new Vector3f(prefab));
        return off.add(at(partial));
    }

    /** Where the hand is that has the oar to the side of +x or of −x, in the rules' places. */
    Vector3f oarGrip(int side, float partial) {
        return onOar(side, Parts.OAR_GRIP, partial);
    }

    Vector3f blade(int side, float partial) {
        return onOar(side, Parts.OAR_BLADE, partial);
    }

    private Vector3f onOar(int side, Vector3f place, float partial) {
        ESObject oar = oars[side > 0 ? 1 : 0];
        Vector3f at = new Vector3f(side * place.x, place.y, place.z);
        return on(oar == null ? at : oar.transform().localRotation().transform(at).add(oar.transform().localPosition()), partial);
    }

    /** Whether the oars are in a stroke, or were just now. */
    boolean isRowed() {
        return rests < RESTS;
    }

    /** How far who rows leans into the stroke, −1 to 1: ahead when the grips are farthest from them. */
    float leans() {
        return -(sweeps[0] + sweeps[1]) / 2f / SWEEP;
    }

    float yaw(float partial) {
        return Mth.lerp(partial, before.yaw, now.yaw);
    }

    float pitch(float partial) {
        return Mth.lerp(partial, rockedBefore.pitch, rocked.pitch);
    }

    float roll(float partial) {
        return Mth.lerp(partial, rockedBefore.roll, rocked.roll);
    }

    /** The oars by the stroke they are in: back, in, through, out; from one to the other as fast as arms are. */
    private void oars(float seconds, float partial) {
        float at = now.stroke == 0 ? 0f : now.stroke - 1 + partial;
        rests = at > 0f ? 0f : rests + seconds;
        float round = at / Hull.STROKE * Mth.TWO_PI;
        for (int i = -1; i <= 1; i += 2) {
            int n = i > 0 ? 1 : 0;
            // a turn towards x is rowed by the other side alone; on the model, which looks the other way, +x is that side
            float strong = now.ahead != 0 ? now.ahead : now.turn * i > 0 ? 1f : now.turn * i < 0 ? -0.6f : 0f;
            float sweep = at == 0f ? 0f : (float) Math.cos(round) * SWEEP * strong;
            float dip = at == 0f ? 0.12f : at > Hull.DIPS && at < Hull.LIFTS ? -0.16f : 0.16f;
            float follows = 1f - (float) Math.exp(-(at == 0f ? 7f : 24f) * seconds);
            sweeps[n] += (sweep - sweeps[n]) * follows;
            dips[n] += (dip - dips[n]) * follows;
            if (oars[n] != null) {
                oars[n].transform().localRotation(new Quaternionf().rotateY(i * sweeps[n]).rotateZ(i * dips[n]));
            }
        }
    }

    /** The eye of who sits on that seat, in the rules' places, at the end of this tick. */
    Vector3f eye(int seat) {
        float[] at = Voyage.SEAT[seat];
        Vector3f eye = new Vector3f(at[0], at[1] + Voyage.EYE, at[2]);
        // it leans with the boat, but keeps its head up better than the planks do
        eye.rotateX(-rocked.pitch * 0.8f).rotateZ(-rocked.roll * 0.7f).rotateY(now.yaw);
        return eye.add(now.x, rocked.y, now.z);
    }

    void dress(Board board) {
        board.show(tree.root());
    }

    void close() {
        LocalPrefabs.destroy(tree);
    }
}
