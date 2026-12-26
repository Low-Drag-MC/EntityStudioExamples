package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb.Phase;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Frame;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Tuning;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Want;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Plays by the keys a person has: works out what to press to get somewhere on the giant from where one is. */
public final class Bot {

    private static final Vector3fc UP = new Vector3f(0f, 1f, 0f);

    private final ArenaComponent arena;
    private final Vector3f was = new Vector3f();
    private int stuck;
    private int jumped;

    public Bot(ArenaComponent arena) {
        this.arena = arena;
    }

    /** Where a place of the resting body is at a tick, in the arena's space. */
    public Vector3f place(String bone, float x, float y, float z, int tick) {
        int index = arena.model().rig().indexOf(bone);
        return arena.frame(tick).toArena(index, arena.model().rig().into(index, new Vector3f(x, y, z)), new Vector3f());
    }

    /**
     * One tick on the way to {@code target}: what to press goes into {@code want}. Hangs on while the giant shakes, and
     * jumps where it gets no further.
     *
     * @param feet where one is, in the arena's space
     */
    public void go(Climb c, Vector3fc feet, Vector3fc target, int tick, Want want) {
        want.jump = false;
        want.drop = false;
        want.strike = false;
        want.ahead = 0f;
        want.right = 0f;
        want.hold = c.on() && (arena.shaking(tick, c.bone) > Tuning.SHAKEN || arena.shaking(tick + 8, c.bone) > Tuning.SHAKEN);
        jumped = Math.max(0, jumped - 1);
        if (want.hold || c.phase == Phase.HOP) {
            was.set(0f, -99f, 0f);
            stuck = 0;
            return;
        }
        Frame frame = arena.frame(tick);
        Vector3f chest = new Vector3f(feet).add(0f, Tuning.CHEST, 0f);
        Vector3f here = c.on() ? frame.toBone(c.bone, chest, new Vector3f()) : chest;
        stuck = here.distance(was) < 0.05f ? stuck + 1 : Math.max(0, stuck - 1);
        was.set(here);
        if (c.phase == Phase.CLIMB) {
            climb(c, frame, target, want);
        } else {
            Vector3f way = new Vector3f(target).sub(feet);
            look(way, want);
            want.ahead = Math.hypot(way.x, way.z) > 0.25 ? 1f : 0f;
            boolean above = way.y > 1.2f && Math.hypot(way.x, way.z) < 2.2;
            boolean there = Math.hypot(way.x, way.z) < 0.4 && Math.abs(way.y) < 0.8f;
            stuck = there ? 0 : stuck;
            boolean below = c.on() && way.y < -0.6f; // over the edge, by pushing on
            want.jump = jumped == 0 && (stuck > (below ? 24 : 6) || above && !c.on());
        }
        if (want.jump) {
            jumped = 14;
            stuck = 0;
        }
    }

    private void climb(Climb c, Frame frame, Vector3fc target, Want want) {
        Vector3f into = frame.turn[c.bone].transform(c.turn.transform(new Vector3f(0f, 0f, -1f)));
        Vector3f ball = frame.toArena(c.bone, c.at, new Vector3f());
        Vector3f way = new Vector3f(target).sub(ball);
        if (into.y < -0.5f) {
            look(way, want); // nearly lying on it: ahead is ahead
            want.ahead = 1f;
        } else {
            look(into, want);
            Vector3f up = new Vector3f(UP).fma(-into.y, into).normalize();
            Vector3f across = new Vector3f(into).cross(up);
            float rises = way.dot(up);
            float right = way.dot(across);
            float most = Math.max(Math.abs(rises), Math.abs(right));
            want.ahead = Math.abs(rises) > 0.35f * most ? Math.signum(rises) : 0f;
            want.right = Math.abs(right) > 0.35f * most ? Math.signum(right) : 0f;
            if (stuck > 5) {
                want.ahead = Math.abs(rises) >= Math.abs(right) ? Math.signum(rises) : 0f;
                want.right = Math.abs(rises) >= Math.abs(right) ? 0f : Math.signum(right);
            }
        }
        want.jump = stuck > 7 && jumped == 0 && want.ahead >= 0f;
    }

    /** Turns the view that way along the ground. */
    private static void look(Vector3f way, Want want) {
        if (way.x * way.x + way.z * way.z > 1e-4f) {
            want.yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        }
    }
}
