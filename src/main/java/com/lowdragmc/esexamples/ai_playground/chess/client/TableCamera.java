package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import java.util.List;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The view of who plays from above: round the board by the mouse, and down among the pieces when they fight. A camera of
 * this client's own, looked through while the table is open and only then.
 */
final class TableCamera {

    /** Where a camera is and what it looks at, on the board, and how wide it sees. */
    private record View(Vector3f from, Vector3f at, float fov) {

        View to(View other, float part) {
            return new View(
                    new Vector3f(from).lerp(other.from, part), new Vector3f(at).lerp(other.at, part), fov + (other.fov - fov) * part);
        }
    }

    /** A view for a while: where it is after some seconds of it. */
    private interface Shot {
        View after(float seconds);
    }

    private static final float FOV = 42f;
    private static final float OPENS = 0.9f;
    private static final float CUTS = 0.55f;
    private static final float LOWEST = 0.42f;
    private static final float HIGHEST = 1.45f;
    /** How steeply down a shot may look, in radians. */
    private static final float[] RISES = {0.15f, 0.42f, 0.72f};
    /** About as wide, from its middle, and as high as a piece is. */
    private static final float BROAD = 0.85f;
    private static final float TALL = 2.6f;

    private final Level level;
    private final Place place;
    @Nullable
    private PrefabInstance rig;
    @Nullable
    private CameraComponent lens;

    private boolean open;
    /** From the player's own eyes, 0, to this camera, 1. */
    private float weight;

    private float yaw;
    private float down = 0.98f;
    private float far = 21f;
    private float yawTo;
    private float downTo = down;
    private float farTo = far;

    /** Whether it goes down to the pieces at all. */
    private boolean films = true;
    @Nullable
    private Shot shot;
    private float shotTime;
    private float shotWeight;
    private boolean released;
    /** What was seen as a shot took over from another. */
    @Nullable
    private View before;

    private float trembles;
    private float time;

    TableCamera(Level level, Place place) {
        this.level = level;
        this.place = place;
    }

    boolean isOpen() {
        return open;
    }

    boolean isFilming() {
        return shot != null && !released;
    }

    boolean films() {
        return films;
    }

    void films(boolean films) {
        this.films = films;
        if (!films) {
            release();
        }
    }

    /** Looks from behind {@code side}. */
    void open(Side side) {
        if (!open) {
            open = true;
            sitBehind(side);
            yaw = yawTo;
            down = downTo;
            far = farTo;
        }
        if (rig == null) {
            ESObject root = new ESObject("table_eye");
            lens = root.addComponent(new CameraComponent());
            lens.fov = FOV;
            rig = LocalPrefabs.spawn(level, root, place.origin(), new Quaternionf(), null);
        }
    }

    void sitBehind(Side side) {
        float to = side == Side.WHITE ? 0f : (float) Math.PI;
        // the shorter way round from where it is
        yawTo = yaw + (float) Math.IEEEremainder(to - yaw, 2 * Math.PI);
        downTo = 0.98f;
        farTo = 21f;
    }

    void close() {
        open = false;
        shot = null;
    }

    /** By the mouse: radians round and down, and a part of its distance. */
    void orbit(float round, float down, float nearer) {
        yawTo += round;
        downTo = Math.clamp(downTo + down, LOWEST, HIGHEST);
        farTo = Math.clamp(farTo * nearer, 8f, 30f);
    }

    void shake(float strength) {
        trembles = Math.max(trembles, strength);
    }

    // ---- shots

    /** Two who fight, from beside them and low, or over the heads of {@code others} where they stand in the way. */
    void watch(Vector3f striker, Vector3f prey, float wide, List<Vector3f> others) {
        Vector3f way = new Vector3f(prey).sub(striker).normalize();
        Vector3f middle = new Vector3f(striker).lerp(prey, 0.58f).add(0f, 1.25f, 0f);
        Vector3f aside = new Vector3f(way).rotateY((float) Math.PI / 2);
        Vector3f best = null;
        float steep = 0f;
        float least = Float.MAX_VALUE;
        for (float rise : RISES) {
            for (int i = 0; i < 24; i++) {
                Vector3f out = new Vector3f(way).rotateY((float) (2 * Math.PI * i / 24));
                Vector3f from = lifted(middle, out, wide, rise);
                // from the side the fight is seen; from behind one of the two the other is hidden
                float bad = 1.8f * Math.abs(Math.abs(out.dot(way)) - 0.35f) + 1.1f * rise
                        // rather from the sitting side than across from it
                        - 0.25f * out.dot(new Vector3f(0f, 0f, 1f).rotateY(yaw))
                        + hidden(from, striker, others) + hidden(from, prey, others) + astray(from, others);
                if (bad < least) {
                    least = bad;
                    best = out;
                    steep = rise;
                }
            }
        }
        Vector3f out = best;
        float rise = steep;
        float turn = out.dot(aside) > 0 ? 1f : -1f;
        take(seconds -> new View(
                lifted(middle, new Vector3f(out).rotateY(seconds * 0.075f * turn), wide - 0.35f * Math.min(seconds, 4f), rise),
                middle, 46f));
    }

    /** {@code wide} blocks out from {@code middle}, {@code rise} radians over it. */
    private static Vector3f lifted(Vector3f middle, Vector3f out, float wide, float rise) {
        return new Vector3f(middle)
                .fma(wide * (float) Math.cos(rise), out)
                .add(0f, wide * (float) Math.sin(rise), 0f);
    }

    /** How much of who stands at {@code whom} is behind {@code others}, seen from {@code from}. */
    private static float hidden(Vector3f from, Vector3f whom, List<Vector3f> others) {
        float hidden = 0f;
        for (float high : new float[] {0.6f, 1.5f}) {
            Vector3f ray = new Vector3f(whom).add(0f, high, 0f).sub(from);
            float flat = ray.x * ray.x + ray.z * ray.z;
            for (Vector3f other : others) {
                float part = Math.clamp(((other.x - from.x) * ray.x + (other.z - from.z) * ray.z) / flat, 0f, 1f);
                float off = (float) Math.hypot(from.x + ray.x * part - other.x, from.z + ray.z * part - other.z);
                float over = from.y + ray.y * part - other.y;
                if (off < BROAD && over < TALL) {
                    hidden += 0.9f * Math.min(1f, 2f * (BROAD - off) / BROAD);
                }
            }
        }
        return hidden;
    }

    /** Whether a camera there has a piece before its lens, or is among the columns round the court. */
    private static float astray(Vector3f from, List<Vector3f> others) {
        float bad = Math.max(0f, 1.5f * ((float) Math.hypot(from.x, from.z) - 12.5f));
        for (Vector3f other : others) {
            float off = (float) Math.hypot(from.x - other.x, from.z - other.z);
            if (off < 1.7f && from.y < other.y + TALL + 0.3f) {
                bad += 1.7f - off;
            }
        }
        return bad;
    }

    /** One alone, from before it, going slowly round. */
    void look(Vector3f at, float itsYaw, float wide, float seconds, List<Vector3f> others) {
        Vector3f middle = new Vector3f(at).add(0f, 1.25f, 0f);
        Vector3f before = new Vector3f(0f, 0f, -1f).rotateY(itsYaw);
        float start = 0f;
        float rise = 0f;
        float least = Float.MAX_VALUE;
        for (float up : RISES) {
            for (int i = -8; i <= 8; i++) {
                float round = i * 0.16f;
                Vector3f from = lifted(middle, new Vector3f(before).rotateY(round), wide, up);
                Vector3f last = lifted(middle, new Vector3f(before).rotateY(round - 0.4f), wide, up);
                float bad = 0.6f * Math.abs(round - 0.3f) + 1.1f * up
                        + hidden(from, at, others) + hidden(last, at, others) + astray(from, others) + astray(last, others);
                if (bad < least) {
                    least = bad;
                    start = round;
                    rise = up;
                }
            }
        }
        float from = start;
        float up = rise;
        take(time -> new View(
                lifted(middle, new Vector3f(before).rotateY(from - 0.4f * time / seconds), wide - 0.8f * time / seconds, up), middle, 44f));
    }

    /** Over the whole board, from low behind {@code side} up. */
    void sweep(Side side, float seconds) {
        float home = side == Side.WHITE ? 0f : (float) Math.PI;
        take(time -> {
            float part = Timeline.smooth(time / seconds);
            float round = home + (float) Math.PI + 0.9f - 0.9f * part;
            Vector3f out = new Vector3f(0f, 0f, 1f).rotateY(round);
            Vector3f middle = new Vector3f(0f, 1.2f, side == Side.WHITE ? 4f : -4f).lerp(new Vector3f(0f, 0.5f, 0f), part);
            return new View(new Vector3f(middle).fma(11f + 6f * part, out).add(0f, 3f + 6f * part, 0f), middle, 48f);
        });
    }

    private void take(Shot next) {
        if (!films || !open) {
            return;
        }
        if (shot != null && shotWeight > 0f) {
            before = shotWeight >= 1f && !released ? shot.after(shotTime) : seen();
            shotWeight = 0f;
        } else {
            before = null;
        }
        shot = next;
        shotTime = 0f;
        released = false;
    }

    /** Back up to the table. */
    void release() {
        released = true;
    }

    // ---- every frame

    private View table() {
        Quaternionf look = new Quaternionf().rotationYXZ(yaw, -down, 0f);
        Vector3f at = new Vector3f(0f, 0.3f, 0f).add(new Vector3f(0f, 0f, 0.9f).rotateY(yaw));
        return new View(look.transform(new Vector3f(0f, 0f, far)).add(at), at, FOV);
    }

    /** What is looked at now. */
    private View seen() {
        View view = table();
        if (shot != null) {
            View under = before == null ? view : before;
            view = under.to(shot.after(shotTime), Timeline.smooth(shotWeight));
        }
        return view;
    }

    void frame(float seconds) {
        time += seconds;
        weight = Math.clamp(weight + (open ? seconds : -seconds) / OPENS, 0f, 1f);
        if (rig == null) {
            return;
        }
        if (!open && weight == 0f) {
            drop();
            return;
        }
        float eased = 1f - (float) Math.exp(-9f * seconds);
        yaw += (yawTo - yaw) * eased;
        down += (downTo - down) * eased;
        far += (farTo - far) * eased;
        if (shot != null) {
            shotTime += seconds;
            if (released && before != null) {
                // back to the table from wherever it is
                before = null;
            }
            shotWeight = Math.clamp(shotWeight + (released ? -seconds : seconds) / CUTS, 0f, 1f);
            if (shotWeight >= 1f) {
                before = null;
            }
            if (released && shotWeight == 0f) {
                shot = null;
            }
        }
        View view = seen();
        Vector3f way = new Vector3f(view.at).sub(view.from);
        Quaternionf turned = new Quaternionf().rotationYXZ(
                (float) Math.atan2(-way.x, -way.z), (float) Math.atan2(way.y, Math.hypot(way.x, way.z)), 0f);
        if (trembles > 0.01f) {
            float t = time * 34f;
            turned.rotateX(0.012f * trembles * (float) Math.sin(t))
                    .rotateY(0.009f * trembles * (float) Math.sin(t * 1.31 + 2))
                    .rotateZ(0.010f * trembles * (float) Math.sin(t * 0.83 + 4));
            trembles *= (float) Math.exp(-6.5 * seconds);
        }
        lens.fov = view.fov;
        // what is far behind a fight is out of focus
        float close = shot == null ? 0f : Timeline.smooth(shotWeight) * (released ? 0f : 1f);
        lens.aperture = close > 0.5f ? 2.8f : 0f;
        lens.focusDistance = way.length();
        rig.place(place.world(view.from), new Quaternionf(place.turned()).mul(turned));
        SequenceEye.show(this, null, SequenceEye.Source.of(rig), Timeline.smooth(weight), true);
    }

    /** At once, however it stands: the board is gone. */
    void drop() {
        open = false;
        weight = 0f;
        shot = null;
        SequenceEye.release(this);
        LocalPrefabs.destroy(rig);
        rig = null;
    }
}
