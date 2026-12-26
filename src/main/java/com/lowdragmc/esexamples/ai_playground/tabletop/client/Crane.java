package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The view of who commands: over the floor and round a little. A camera of this client's own, looked through while the board is open. */
final class Crane {

    private static final float FOV = 40f;
    private static final float OPENS = 0.8f;
    /** The f-number for each block it is away: so everything looks as small from everywhere. */
    private static final float LENS = 0.12f;
    private static final float NEAREST = 3.2f;
    private static final float FARTHEST = 16f;
    private static final float USUAL = 8.5f;
    /** The wall is behind the floor's far edge: from there one would look through it. */
    private static final float ROUND = 1.0f;
    private static final float FOLLOWS = 11f;
    private static final float GLIDES = 1.7f;
    /** How far the view goes in a second, for each block it is away. */
    private static final float PANS = 0.95f;

    private final Level level;
    private final Place place;
    @Nullable
    private PrefabInstance rig;
    @Nullable
    private CameraComponent lens;

    private boolean open;
    /** From the player's own eyes, 0, to this camera, 1. */
    private float weight;
    private float x;
    private float z;
    private float yaw;
    private float far = USUAL;
    private float xTo;
    private float zTo;
    private float yawTo;
    private float farTo = far;
    private float trembles;
    /** How quickly it follows: at once, or as a camera does that shows something. */
    private float follows = FOLLOWS;
    private float time;

    Crane(Level level, Place place) {
        this.level = level;
        this.place = place;
    }

    boolean isOpen() {
        return open;
    }

    void open(float x, float z) {
        if (!open) {
            open = true;
            look(x, z);
            this.x = xTo;
            this.z = zTo;
        }
        if (rig == null) {
            ESObject root = new ESObject("crane");
            lens = root.addComponent(new CameraComponent());
            lens.fov = FOV;
            rig = LocalPrefabs.spawn(level, root, place.origin(), new Quaternionf(), null);
        }
    }

    void close() {
        open = false;
    }

    /** To a place of the floor slowly, until the player takes the view themselves. */
    void glide(float x, float z, float far, float turn) {
        look(x, z);
        farTo = far;
        yawTo = turn;
        follows = GLIDES;
    }

    /** From high over the whole room down to a place. */
    void swoop(float x, float z) {
        this.x = FloorPlan.WIDE / 2;
        this.z = FloorPlan.DEEP / 2;
        far = FARTHEST * 1.15f;
        yaw = x < FloorPlan.WIDE / 2 ? -0.55f : 0.55f;
        glide(x, z, USUAL, 0f);
    }

    /** At a place of the floor. */
    void look(float x, float z) {
        follows = FOLLOWS;
        xTo = Math.clamp(x, 0f, FloorPlan.WIDE);
        zTo = Math.clamp(z, 0f, FloorPlan.DEEP);
    }

    float x() {
        return xTo;
    }

    float z() {
        return zTo;
    }

    float far() {
        return far;
    }

    /** From as near as it gets, 0, to as far, 1. */
    float howFar() {
        return (far - NEAREST) / (FARTHEST - NEAREST);
    }

    /** To the right and towards who looks, each from -1 to 1, for {@code seconds}. */
    void pan(float right, float near, float seconds) {
        float step = PANS * farTo * seconds;
        float c = (float) Math.cos(yawTo);
        float s = (float) Math.sin(yawTo);
        look(xTo + (right * c + near * s) * step, zTo + (near * c - right * s) * step);
    }

    void nearer(float by) {
        follows = FOLLOWS;
        farTo = Math.clamp(farTo * by, NEAREST, FARTHEST);
    }

    void round(float by) {
        follows = FOLLOWS;
        yawTo = Math.clamp(yawTo + by, -ROUND, ROUND);
    }

    void straighten() {
        yawTo = 0f;
    }

    /** From the player's own eyes, 0, to who commands, 1. */
    float commands() {
        return weight * weight * (3 - 2 * weight);
    }

    void shake(float strength) {
        trembles = Math.max(trembles, strength);
    }

    /** The nearer the flatter: from afar one reads the floor, from near by one sees them fight. */
    private static float down(float far) {
        return 0.72f + 0.42f * (far - NEAREST) / (FARTHEST - NEAREST);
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
        float eased = 1f - (float) Math.exp(-follows * seconds);
        x += (xTo - x) * eased;
        z += (zTo - z) * eased;
        yaw += (yawTo - yaw) * eased;
        far += (farTo - far) * eased;
        Quaternionf look = new Quaternionf().rotationYXZ(yaw, -down(far), 0f);
        Vector3f from = look.transform(new Vector3f(0f, 0f, far)).add(FloorPlan.at(x, z, 0.2f));
        if (trembles > 0.01f) {
            float t = time * 34f;
            look.rotateX(0.010f * trembles * (float) Math.sin(t)).rotateZ(0.008f * trembles * (float) Math.sin(t * 0.83 + 4));
            trembles *= (float) Math.exp(-6.5 * seconds);
        }
        rig.place(place.level(from), new Quaternionf(place.turned()).mul(look));
        // what is near and what is far melts away, as if through a lens held close to something small
        lens.aperture = LENS * far;
        lens.focusDistance = far;
        SequenceEye.show(this, null, SequenceEye.Source.of(rig), commands(), true);
    }

    /** At once, however it stands: the board is gone. */
    void drop() {
        open = false;
        weight = 0f;
        SequenceEye.release(this);
        LocalPrefabs.destroy(rig);
        rig = null;
    }
}
