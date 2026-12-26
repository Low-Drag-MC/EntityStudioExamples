package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.band.Place;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** This client's eye while its player plays: round the shell as it opens, behind the strings, and up to the band when it bows. */
final class BandCamera {

    /** Where a camera is, what it looks at, both on the stage, and how wide it sees. */
    private record View(Vector3f from, Vector3f at, float fov) {

        View to(View other, float part) {
            return new View(
                    new Vector3f(from).lerp(other.from, part), new Vector3f(at).lerp(other.at, part), fov + (other.fov - fov) * part);
        }
    }

    private static View view(float right, float deep, float high, float toRight, float toDeep, float toHigh, float fov) {
        return new View(StageRoom.at(right, deep, high), StageRoom.at(toRight, toDeep, toHigh), fov);
    }

    enum Shot {
        /** The player's own eyes. */
        NONE,
        /** Beside the snail, which leaves the picture's left to the posters. */
        CHOOSES,
        OPENS,
        PLAYS,
        BOWS
    }

    private static final View CHOOSES = view(0.75f, -5.3f, 1.45f, 0.55f, 1.2f, 1.30f, 50f);
    private static final View PLAYS = view(0f, -7.6f, 3.00f, 0f, 2.6f, 1.36f, 47f);
    /** While it opens: low over the raft, then back and up before the shell. The last goes over into {@link #PLAYS}. */
    private static final View[] OPENING = {
            view(-1.5f, -1.9f, 0.85f, 0.4f, 5f, 1.7f, 60f), view(-1.0f, -3.3f, 1.05f, 0.2f, 6f, 2.6f, 58f),
            view(0.6f, -6.2f, 2.5f, 0f, 6f, 3.1f, 56f)};
    private static final View[] BOWING = {
            view(1.7f, -1.9f, 1.55f, -0.1f, 5.6f, 1.95f, 50f), view(-1.6f, -2.3f, 1.75f, 0.1f, 5.6f, 2.0f, 50f),
            view(-2.6f, -5.4f, 2.9f, 2.4f, 5.0f, 2.2f, 52f)};
    private static final float COMES = 0.9f;

    private final Level level;
    private final Place place;
    @Nullable
    private PrefabInstance rig;
    @Nullable
    private CameraComponent lens;
    private Shot shot = Shot.NONE;
    /** From the player's own eyes, 0, to this camera, 1. */
    private float weight;
    private float taken;
    private float lasts = 8f;
    private View now = PLAYS;
    private View before = PLAYS;
    private float blends = 1f;
    private float shakes;
    private float time;

    BandCamera(Level level, Place place) {
        this.level = level;
        this.place = place;
    }

    /** @param lasts for how long the shot is taken, in seconds, if it moves */
    void take(Shot to, float lasts) {
        if (to == shot) {
            return;
        }
        before = now;
        blends = shot == Shot.NONE ? 1f : 0f;
        shot = to;
        taken = 0f;
        this.lasts = lasts;
    }

    Shot shot() {
        return shot;
    }

    /** Whether it is this camera one looks through, not the player's eyes. */
    boolean isSeen() {
        return weight > 0f;
    }

    void shake(float strength) {
        shakes = Math.max(shakes, strength);
    }

    private static float ease(float t) {
        float x = Math.clamp(t, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    private static View along(View[] views, float part) {
        float at = Math.clamp(part, 0f, 1f) * (views.length - 1);
        int from = Math.min((int) at, views.length - 2);
        return views[from].to(views[from + 1], ease(at - from));
    }

    private View wanted() {
        return switch (shot) {
            case NONE -> now;
            case OPENS -> taken < lasts - 2.6f ? along(OPENING, taken / (lasts - 2.6f)) : OPENING[OPENING.length - 1].to(PLAYS, ease((taken - lasts + 2.6f) / 1.9f));
            case CHOOSES -> CHOOSES;
            case PLAYS -> PLAYS;
            case BOWS -> along(BOWING, taken / lasts);
        };
    }

    /** @param nearer how much it is drawn to the stage, in degrees */
    void frame(float seconds, float nearer) {
        time += seconds;
        taken += seconds;
        boolean wants = shot != Shot.NONE;
        weight = Math.clamp(weight + (wants ? seconds : -seconds) / COMES, 0f, 1f);
        // from the snail to the show it goes slowly
        blends = Math.min(1f, blends + seconds / (shot == Shot.OPENS || shot == Shot.CHOOSES ? 1.6f : 0.9f));
        shakes *= (float) Math.exp(-5f * seconds);
        if (!wants && weight == 0f) {
            drop();
            return;
        }
        if (rig == null) {
            ESObject root = new ESObject("band_eye");
            lens = root.addComponent(new CameraComponent());
            rig = LocalPrefabs.spawn(level, root, place.origin(), new Quaternionf(), null);
        }
        now = before.to(wanted(), ease(blends));
        float still = shot == Shot.PLAYS ? 0.25f : 1f;
        Vector3f from = new Vector3f(now.from).add(
                0.020f * still * (float) Math.sin(time * 0.7f) + 0.05f * shakes * (float) Math.sin(time * 47f),
                0.016f * still * (float) Math.sin(time * 0.93f + 1f) + 0.05f * shakes * (float) Math.sin(time * 41f + 2f), 0f);
        Quaternionf turned = Place.looking(from, now.at).rotateZ(0.02f * shakes * (float) Math.sin(time * 37f));
        lens.fov = now.fov - nearer;
        rig.place(place.world(from), place.turned(turned));
        SequenceEye.show(this, null, SequenceEye.Source.of(rig), ease(weight), true);
    }

    /** At once, however it stands. */
    void drop() {
        weight = 0f;
        shot = Shot.NONE;
        if (rig != null) {
            SequenceEye.release(this);
            LocalPrefabs.destroy(rig);
            rig = null;
        }
    }
}
