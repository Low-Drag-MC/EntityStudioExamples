package com.lowdragmc.esexamples.ai_playground.colossus.climb;

import com.lowdragmc.entitystudio.runtime.camera.CameraView;
import com.lowdragmc.entitystudio.runtime.camera.CameraViewer;
import com.lowdragmc.entitystudio.runtime.camera.SpringArmComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Frame;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Hull;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The arm the camera hangs from, kept out of the giant too: its body is known to this game alone, not to the level. */
public final class GiantArm extends SpringArmComponent {

    public static final String TYPE = ColossusExample.NS + ":arm";

    /** Of the ball that must fit between the camera and the giant. */
    private static final float ROOM = 0.45f;

    /** How fast, blocks a second, the arm reaches out again, and draws in. */
    private static final float REACHES_OUT = 5f;

    private static final float DRAWS_IN = 14f;
    /** How far off the wall the point is that the view turns round while one climbs: clear of the lips over the head. */
    private static final float OFF_WALL = 0.8f;
    /** So much of the giant may be between the camera and them: it is seen through ({@code ValleyLook.Board#WATCHED}). */
    private static final float THROUGH = 4f;
    /** Where there is less room than this behind them, the camera swings round to where there is more. */
    private static final float ENOUGH = 3f;

    private static final int LOOKS = 16;

    private static final float SWINGS = 3.5f;
    /** Where there may be room: off the wall and a little up, down, to both sides; on foot over them, and round them. */
    private static final List<Vector3fc> OPEN = List.of(
            new Vector3f(0f, 0.25f, 1f), new Vector3f(0f, -0.8f, 1f), new Vector3f(1f, 0f, 0.7f), new Vector3f(-1f, 0f, 0.7f));

    private static final List<Vector3fc> OPEN_STANDING = List.of(
            new Vector3f(0f, 1f, 0f), new Vector3f(1f, 0.4f, 0f), new Vector3f(-1f, 0.4f, 0f), new Vector3f(0f, 0.4f, 1f),
            new Vector3f(0f, 0.4f, -1f));

    private final transient Hull.Near near = new Hull.Near();
    private transient float reach = Float.MAX_VALUE;
    /** That, as it comes and goes: the view must not jump with a change of footing. */
    private final transient Vector3f off = new Vector3f();
    /** How it has swung from where they look from. */
    private final transient Quaternionf aside = new Quaternionf();

    /** How far the camera is from what it looks at, blocks. */
    public float reach() {
        return reach;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public CameraView place(CameraViewer viewer, CameraView dest) {
        super.place(viewer, dest);
        ESObject kit = owner() == null || owner().tree() == null ? null : owner().tree().root();
        ClimberMovement mover = kit == null ? null : kit.getComponent(ClimberMovement.class);
        ArenaComponent arena = mover == null ? null : mover.arena();
        if (arena == null || !viewer.detached) {
            reach = Float.MAX_VALUE;
            off.zero();
            aside.identity();
            return dest;
        }
        Vec3 origin = arena.origin();
        Frame frame = arena.frame(arena.clock());
        Hull hull = arena.hull();
        Vector3f from = new Vector3f(
                (float) (dest.pivot.x - origin.x), (float) (dest.pivot.y - origin.y), (float) (dest.pivot.z - origin.z));
        Vector3f way = new Vector3f(
                (float) (dest.position.x - dest.pivot.x),
                (float) (dest.position.y - dest.pivot.y),
                (float) (dest.position.z - dest.pivot.z));
        float full = way.length();
        if (full < 0.01f) {
            return dest;
        }
        way.div(full);
        Climb c = mover.climb();
        if (viewer.live) {
            Vector3f wants = new Vector3f();
            if (c.on() && c.phase != Climb.Phase.STAND) {
                frame.turn[c.bone].transform(c.turn.transform(wants.set(0f, 0f, OFF_WALL)));
            }
            off.lerp(wants, 1f - (float) Math.exp(-8f * viewer.lagSeconds));
        }
        if (!c.on() || c.phase == Climb.Phase.HOP || !reachUp(hull, frame, c, from)) {
            from.add(off);
        }
        for (int i = 0; i < 3; i++) {
            hull.near(frame, from, ROOM, near);
            if (near.any.found() && near.any.distance < ROOM) {
                from.fma(ROOM + 0.02f - near.any.distance, near.any.normal);
            }
        }
        // in a corner there is less room to begin with
        float room = room(hull, frame, from);
        if (viewer.live) {
            Vector3f to = c.on() ? swing(hull, frame, c, from, way, full) : way;
            aside.slerp(new Quaternionf().rotationTo(way, to), 1f - (float) Math.exp(-SWINGS * viewer.lagSeconds));
        }
        aside.transform(way);
        dest.rotation.premul(aside);
        float clear = Math.max(open(hull, frame, from, way, full), hull.cast(frame, from, way, full, room, near));
        if (viewer.live) {
            if (reach == Float.MAX_VALUE) {
                reach = clear;
            }
            reach += Math.clamp(clear - reach, -DRAWS_IN * viewer.lagSeconds, REACHES_OUT * viewer.lagSeconds);
            clear = Math.min(reach, full);
        }
        dest.pivot.set(origin.x + from.x, origin.y + from.y, origin.z + from.z);
        dest.position.set(dest.pivot).add(way.x * clear, way.y * clear, way.z * clear);
        return dest;
    }

    /** The way nearest to where they look from in which it has room enough, or the one in which it has most. */
    private Vector3f swing(Hull hull, Frame frame, Climb c, Vector3f from, Vector3f way, float full) {
        float enough = Math.min(ENOUGH, full);
        float most = open(hull, frame, from, way, full);
        Vector3f best = way;
        if (most >= enough) {
            return best;
        }
        boolean stands = c.phase == Climb.Phase.STAND;
        for (int i = 1; i <= 6; i++) {
            for (Vector3fc each : stands ? OPEN_STANDING : OPEN) {
                Vector3f to = new Vector3f(each);
                if (!stands) {
                    frame.turn[c.bone].transform(c.turn.transform(to));
                }
                to.lerp(way, 1f - i / 6f).normalize();
                float clear = open(hull, frame, from, to, full);
                if (clear >= enough) {
                    return to;
                }
                if (clear > most + 0.3f) {
                    most = clear;
                    best = to;
                }
            }
        }
        return best;
    }

    /** How far off that way the farthest place is that is clear of the giant and has not too much of it before it; 0 for none. */
    private float open(Hull hull, Frame frame, Vector3f from, Vector3f way, float full) {
        Vector3f at = new Vector3f();
        float best = 0f;
        float solid = 0f;
        for (int i = 1; i <= LOOKS && solid <= THROUGH; i++) {
            float gone = full * i / LOOKS;
            hull.near(frame, at.set(way).mul(gone).add(from), ROOM, near);
            if (!near.any.found() || near.any.distance >= ROOM) {
                best = gone;
            } else if (near.any.distance < 0f) {
                solid += full / LOOKS;
            }
        }
        return best;
    }

    private float room(Hull hull, Frame frame, Vector3f at) {
        hull.near(frame, at, ROOM, near);
        return near.any.found() ? Math.clamp(near.any.distance - 0.03f, 0.05f, ROOM) : ROOM;
    }

    /**
     * Under a ledge the eyes may be inside it, but never the chest: from there it goes off the wall and then up, as far
     * as there is room. False where nothing is in the way: then the eyes' own place is the smoother one.
     */
    private boolean reachUp(Hull hull, Frame frame, Climb c, Vector3f eyes) {
        Vector3f at = frame.toArena(c.bone, c.at, new Vector3f());
        Vector3f up = new Vector3f(eyes).sub(at);
        if (up.length() > 3f || go(hull, frame, at, off) & go(hull, frame, at, up)) {
            return false;
        }
        eyes.set(at);
        return true;
    }

    /** Moves {@code at} by {@code way} or as much of it as there is room for; whether that was all. */
    private boolean go(Hull hull, Frame frame, Vector3f at, Vector3f way) {
        float far = way.length();
        if (far < 0.01f) {
            return true;
        }
        Vector3f along = new Vector3f(way).div(far);
        float gone = hull.cast(frame, at, along, far, 0.6f * room(hull, frame, at), near);
        at.fma(gone, along);
        return gone >= far - 0.001f;
    }
}
