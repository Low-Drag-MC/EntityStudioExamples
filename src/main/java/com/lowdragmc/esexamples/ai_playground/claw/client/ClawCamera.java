package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.claw.Place;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** This client's own eye at the machine: before the glass, leaning to where the mouse is, so that one sees how deep things lie. */
final class ClawCamera {

    private static final Vector3f FROM = new Vector3f(0f, 2.55f, 2.95f);
    private static final Vector3f AT = new Vector3f(0f, 1.80f, 0f);
    private static final Vector3f FLAP = new Vector3f(-0.35f, 0.75f, 0.9f);
    private static final float FOV = 52f;
    /** How far the head goes aside and up as the mouse is at the edge of the picture. */
    private static final float ASIDE = 1.25f;
    private static final float UP = 0.45f;
    /** Farther aside than this nobody is in the way. */
    private static final float BESIDE = 1.3f;
    private static final float OPENS = 0.6f;
    /** For so long it looks down at what comes out of the flap. */
    private static final float GLANCES = 1.3f;

    private final Level level;
    private final Place place;
    @Nullable
    private PrefabInstance rig;
    @Nullable
    private CameraComponent lens;
    private boolean open;
    /** From the player's own eyes, 0, to this camera, 1. */
    private float weight;
    private float toX;
    private float toY;
    private float x;
    private float y;
    private float glances;
    private float glanced;
    private float shaking;
    private float time;
    private final Vector3f claw = new Vector3f();

    ClawCamera(Level level, Place place) {
        this.level = level;
        this.place = place;
    }

    /** Whether it is this camera one looks through, not the player's eyes. */
    boolean isSeen() {
        return weight > 0f;
    }

    void open() {
        open = true;
    }

    void close() {
        open = false;
    }

    /** Where the mouse is, -1 to 1 from the middle of the picture. */
    void leans(float x, float y) {
        toX = Math.clamp(x, -1f, 1f);
        toY = Math.clamp(y, -1f, 1f);
    }

    void follow(Vector3f claw) {
        this.claw.set(claw);
    }

    void glance() {
        // what came out before one stood here is no news
        glances = open ? GLANCES : 0f;
    }

    void shakes(float strength) {
        shaking = Math.max(shaking, strength);
    }

    /** Whether a body there stands between this camera and the glass: whoever had the levers before, for one. */
    boolean isBlockedBy(Vec3 feet) {
        Vector3f at = place.local(feet);
        return isSeen() && Math.abs(at.x) < BESIDE && at.z > Machine.HALF && at.z < FROM.z + 0.6f;
    }

    void frame(float seconds) {
        time += seconds;
        weight = Math.clamp(weight + (open ? seconds : -seconds) / OPENS, 0f, 1f);
        if (!open && weight == 0f) {
            drop();
            return;
        }
        if (rig == null) {
            ESObject root = new ESObject("claw_eye");
            lens = root.addComponent(new CameraComponent());
            rig = LocalPrefabs.spawn(level, root, place.origin(), new Quaternionf(), null);
        }
        float part = 1f - (float) Math.exp(-7f * seconds);
        x += (toX - x) * part;
        y += (toY - y) * part;
        glances = Math.max(0f, glances - seconds);
        glanced += ((glances > 0f ? 1f : 0f) - glanced) * (1f - (float) Math.exp(-6f * seconds));
        shaking = Math.max(0f, shaking - seconds * 2.5f);

        float aside = x * ASIDE;
        Vector3f from = new Vector3f(aside, FROM.y - y * UP, FROM.z - 0.32f * aside * aside);
        // a little after the claw, and down with it
        Vector3f at = new Vector3f(AT).add(claw.x * 0.22f, (claw.y - (Machine.RAIL - 0.4f)) * 0.16f, claw.z * 0.15f);
        at.lerp(FLAP, glanced * 0.8f);
        from.add(0.03f * shaking * (float) Math.sin(time * 71f), 0.02f * shaking * (float) Math.sin(time * 57f), 0f);
        Vector3f way = new Vector3f(at).sub(from);
        Quaternionf turned = new Quaternionf().rotationYXZ((float) Math.atan2(-way.x, -way.z),
                (float) Math.atan2(way.y, Math.hypot(way.x, way.z)), 0f);
        lens.fov = FOV;
        rig.place(place.world(from), place.world(turned));
        float eased = weight * weight * (3f - 2f * weight);
        SequenceEye.show(this, null, SequenceEye.Source.of(rig), eased, true);
    }

    /** At once, however it stands. */
    void drop() {
        weight = 0f;
        if (rig != null) {
            SequenceEye.release(this);
            LocalPrefabs.destroy(rig);
            rig = null;
        }
    }
}
