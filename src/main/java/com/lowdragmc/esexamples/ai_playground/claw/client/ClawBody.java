package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.Place;
import com.lowdragmc.esexamples.ai_playground.claw.client.Playback.CranePose;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Mood;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Crane;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Clutch as one sees it: the carriage, the cable, the head with its eyes and the three fingers, and the mark where it would
 * come down. Its prefab's objects are found by their names; what it feels is in its lids and where it looks, in its mouth,
 * and in the light of its ears and cheeks.
 */
final class ClawBody {

    /** The eyes' middles on the head, the first the player's left, and how far they turn. */
    private static final Vector3f[] EYES = {new Vector3f(-0.052f, 0.02f, 0.094f), new Vector3f(0.052f, 0.02f, 0.094f)};
    private static final float TURNS = (float) Math.toRadians(42);

    private static final Vector3f MOUTH = new Vector3f(0f, -0.028f, 0.1255f);
    /** The lids wide open and shut, degrees. */
    private static final float OPEN = -62f;
    private static final float SHUT = 52f;

    /**
     * How a mood looks.
     *
     * @param shut how far the lids are down, 0 to 1
     * @param slant how far they lean outward, radians: sad; inward if negative: cross
     * @param trembles how much the pupils shake
     * @param nods how far the head bobs
     * @param smiles from 1, a smile, to -1, the opposite
     * @param blushes how bright its cheeks are
     * @param ears what colour its ears are, and how bright
     */
    private record Look(float shut, float slant, float trembles, float nods, float smiles, float blushes, Vector4f ears) {

        Look towards(Look to, float part) {
            return new Look(Mth.lerp(part, shut, to.shut), Mth.lerp(part, slant, to.slant), to.trembles, Mth.lerp(part, nods, to.nods),
                    Mth.lerp(part, smiles, to.smiles), Mth.lerp(part, blushes, to.blushes), new Vector4f(ears).lerp(to.ears, part));
        }
    }

    private static Look look(Mood mood) {
        return switch (mood) {
            case SLEEPY -> new Look(0.80f, 0.1f, 0f, 0f, 0.3f, 0.5f, new Vector4f(0.35f, 0.55f, 1f, 0.5f));
            case CURIOUS -> new Look(0.06f, 0f, 0f, 0f, 0.7f, 0.9f, new Vector4f(0.45f, 1f, 0.9f, 1.5f));
            case STRAINING -> new Look(0.40f, -0.35f, 0.05f, 0f, -0.45f, 1.6f, new Vector4f(1f, 0.62f, 0.15f, 2f));
            case PROUD -> new Look(0.30f, 0.12f, 0f, 0.012f, 1f, 2.2f, new Vector4f(1f, 0.85f, 0.35f, 2.4f));
            case SORRY -> new Look(0.36f, 0.5f, 0f, 0f, -0.75f, 0.5f, new Vector4f(0.35f, 0.5f, 1f, 1f));
            case SULKING -> new Look(0.52f, -0.45f, 0f, 0f, -1f, 0.4f, new Vector4f(1f, 0.2f, 0.15f, 1.7f));
        };
    }

    private final PrefabInstance tree;
    private final ESObject carriage;
    private final ESObject bridge;
    private final ESObject cable;
    private final ESObject head;
    private final ESObject landing;
    private final ESObject lamp;
    private final ESObject mouth;
    private final List<MeshRendererBase> cheeks = new ArrayList<>();
    private final List<MeshRendererBase> ears = new ArrayList<>();
    private final ESObject[] fingers = new ESObject[Crane.FINGERS];
    private final ESObject[] eyes = new ESObject[2];
    private final ESObject[] lids = new ESObject[2];

    private Mood mood = Mood.SLEEPY;
    private Look shows = look(Mood.SLEEPY);
    private float yaw;
    private float pitch;
    private float time;
    private float blinks = 3f;
    private final Vector3f at = new Vector3f();

    ClawBody(Level level, Place place, Lamps lamps) {
        tree = LocalPrefabs.spawn(level, ClawRoom.CLUTCH, place.world(new Vector3f(ClawRoom.HEAP)), place.turned(), null);
        carriage = named(ClawRoom.CARRIAGE);
        bridge = named(ClawRoom.BRIDGE);
        cable = named(ClawRoom.CABLE);
        head = named(ClawRoom.HEAD);
        landing = named(ClawRoom.LANDING);
        lamp = named(ClawRoom.LAMP);
        mouth = named(ClawRoom.MOUTH);
        mouth.transform().localPosition(MOUTH);
        named(ClawRoom.CHEEKS).getComponentsInChildren(MeshRendererBase.class, cheeks);
        named(ClawRoom.EARS).getComponentsInChildren(MeshRendererBase.class, ears);
        lamps.show(tree.root());
        for (int i = 0; i < fingers.length; i++) {
            fingers[i] = named(ClawRoom.FINGER + i);
        }
        for (int i = 0; i < 2; i++) {
            eyes[i] = named(ClawRoom.EYE + i);
            lids[i] = named(ClawRoom.LID + i);
        }
    }

    private ESObject named(String name) {
        ESObject found = tree.root().findByName(name);
        if (found == null) {
            throw new IllegalStateException("the claw has no " + name);
        }
        return found;
    }

    Mood mood() {
        return mood;
    }

    /** Where its head is, in the machine's space. */
    Vector3f at() {
        return at;
    }

    void feels(Mood mood) {
        this.mood = mood;
    }

    /**
     * @param looksAt what it looks at, in the machine's space
     * @param lands how high the place it would come down on is; less than nothing for no mark
     */
    void frame(CranePose crane, Vector3f looksAt, float lands, float seconds) {
        time += seconds;
        at.set(crane.head);
        carriage.transform().localPosition(crane.rail);
        bridge.transform().localPosition(0f, crane.rail.y, crane.rail.z);
        Vector3f hook = crane.turned.transform(new Vector3f(0f, Crane.HOOK, 0f)).add(crane.head);
        Vector3f way = new Vector3f(hook).sub(crane.rail);
        cable.transform().localPosition(crane.rail);
        cable.transform().localRotation(new Quaternionf().rotationTo(new Vector3f(0f, -1f, 0f), way));
        cable.transform().localScale(1f, Math.max(0.01f, way.length()), 1f);
        float nod = shows.nods * (float) Math.sin(time * 9f);
        head.transform().localPosition(crane.head.x, crane.head.y + nod, crane.head.z);
        head.transform().localRotation(crane.turned);
        for (int i = 0; i < fingers.length; i++) {
            float angle = Crane.fingerAngle(i);
            fingers[i].transform().localPosition((float) Math.cos(angle) * Crane.HINGE_OUT, Crane.HINGE_UP, (float) Math.sin(angle) * Crane.HINGE_OUT);
            fingers[i].transform().localRotation(Crane.fingerTurn(i).rotateZ(crane.fingers[i]));
        }
        looks(crane, looksAt, seconds);
        landing.setVisible(lands >= 0f);
        lamp.setVisible(lands >= 0f);
        if (lands >= 0f) {
            landing.transform().localPosition(crane.head.x, lands + 0.012f, crane.head.z);
        }
        lamp.transform().localPosition(crane.head.x, crane.head.y - 0.2f, crane.head.z);
    }

    private void looks(CranePose crane, Vector3f looksAt, float seconds) {
        float part = 1f - (float) Math.exp(-9f * seconds);
        Look to = look(mood);
        blinks -= seconds;
        if (blinks < -0.14f) {
            blinks = 2.2f + 2.5f * (float) Math.abs(Math.sin(time * 7.3));
        }
        shows = shows.towards(to, part);
        Vector3f way = new Quaternionf(crane.turned).conjugate().transform(new Vector3f(looksAt).sub(crane.head)).normalize();
        float toYaw = Math.clamp((float) Math.atan2(way.x, Math.max(0.2f, way.z)), -TURNS, TURNS);
        float toPitch = Math.clamp((float) Math.asin(Math.clamp(way.y, -1f, 1f)), -TURNS, TURNS);
        yaw += (toYaw - yaw) * part;
        pitch += (toPitch - pitch) * part;
        float shut = blinks < 0f ? 1f : shows.shut;
        for (int i = 0; i < 2; i++) {
            float shake = shows.trembles * (float) Math.sin(time * 51f + i * 2);
            eyes[i].transform().localPosition(EYES[i]);
            eyes[i].transform().localRotation(new Quaternionf().rotationY(yaw + shake).rotateX(-pitch));
            lids[i].transform().localPosition(EYES[i]);
            // level it covers the upper half of the ball
            lids[i].transform().localRotation(new Quaternionf().rotationZ(shows.slant * (i == 0 ? 1f : -1f))
                    .rotateX((float) Math.toRadians(Mth.lerp(shut, OPEN, SHUT))));
        }
        // never quite flat: that is no mouth
        float smiles = Math.abs(shows.smiles) < 0.12f ? 0.12f : shows.smiles;
        mouth.transform().localScale(1f, smiles * 1.5f, 1f);
        float warm = shows.blushes * (0.9f + 0.1f * (float) Math.sin(time * 2.1f));
        cheeks.forEach(mesh -> mesh.setCustomPrimitiveDataVector4(ClawLook.DYE_AT, new Vector4f(1f, 1f, 1f, warm)));
        ears.forEach(mesh -> mesh.setCustomPrimitiveDataVector4(ClawLook.DYE_AT, shows.ears));
    }

    void remove() {
        LocalPrefabs.destroy(tree);
    }
}
