package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * This client's eye while the Old One leaps over the boat its player sits in: drawn back to the side, so that all of it is
 * seen. The leap asks nothing of the player, so nothing is taken from them; the oars go on as they were.
 */
final class LeapEye {

    private static final float COMES = 0.35f;
    /** From the boat to the side, and up from the water, blocks. */
    private static final float ASIDE = 10.5f;
    private static final float OVER = 1.7f;
    private static final float WIDE = 68f;
    /** Nearer than this one's own body is not drawn. */
    private static final float NEAR = 5f;
    /** So near the glass it does not go. */
    private static final float WALL = 12f;

    private final Level level;
    private final SeaView view;
    @Nullable
    private PrefabInstance rig;
    private final Vector3f from = new Vector3f();
    private final Vector3f at = new Vector3f();
    private float weight;

    LeapEye(Level level, SeaView view) {
        this.level = level;
        this.view = view;
    }

    boolean isSeen() {
        return weight > 0f;
    }

    /** Whether it is still so near to who looks through it that they would see themselves from within. */
    boolean isInHead() {
        return weight > 0f && ease(weight) * ASIDE < NEAR;
    }

    private static float ease(float t) {
        return t * t * (3f - 2f * t);
    }

    void frame(float seconds, float partial) {
        Report.Old old = view.old.now();
        Chart.Sailor me = view.me();
        Chart.Sailor holds = old == null || me == null ? null : view.chart().sailor(old.who());
        boolean leaps = holds != null && me.boat() >= 0 && holds.boat() == me.boat() && old.phase() == OldOne.Phase.LEAPS && old.since() < OldOne.LEAP - 3
                && Minecraft.getInstance().screen == null;
        weight = Math.clamp(weight + (leaps ? seconds : -seconds) / COMES, 0f, 1f);
        if (weight == 0f || me == null) {
            close();
            return;
        }
        BoatLook boat = view.boats[me.boat() < 0 ? 0 : me.boat()];
        Vector3f there = boat.at(partial);
        if (rig == null) {
            stand(there);
        }
        // between the boat and the beast, and with it up into the air
        at.lerp(new Vector3f(there).add(0f, 0.8f, 0f).lerp(view.old.at, 0.45f), 1f - (float) Math.exp(-7f * seconds));
        Vector3f way = new Vector3f(at).sub(from);
        rig.place(view.place().level(from), view.place().facing((float) Math.atan2(way.x, way.z), (float) Math.atan2(way.y, Math.hypot(way.x, way.z)), 0f));
        SequenceEye.show(this, null, SequenceEye.Source.of(rig), ease(weight), true);
    }

    /** About across the way it leaps, where there is most room and no rock before it. */
    private void stand(Vector3f boat) {
        ESObject root = new ESObject("leap_eye");
        CameraComponent lens = root.addComponent(new CameraComponent());
        lens.fov = WIDE;
        rig = LocalPrefabs.spawn(level, root, view.place().origin(), new Quaternionf(), null);
        Vector3f leaps = new Vector3f(boat).sub(view.old.at).mul(1f, 0f, 1f);
        if (leaps.lengthSquared() < 0.1f) {
            leaps.set(1f, 0f, 0f);
        }
        leaps.normalize();
        float across = (float) Math.atan2(leaps.x, leaps.z) + (float) Math.PI / 2f;
        float best = Float.NEGATIVE_INFINITY;
        for (int side = 0; side < 2; side++) {
            for (int turn = -2; turn <= 2; turn++) {
                float way = across + side * (float) Math.PI + turn * 0.35f;
                Vector3f to = new Vector3f(boat).add((float) Math.sin(way) * ASIDE, OVER, (float) Math.cos(way) * ASIDE);
                to.x = Math.clamp(to.x, -WALL, WALL);
                to.z = Math.clamp(to.z, 11f, 54f);
                float good = to.distance(boat) - Math.abs(turn) * 0.8f - (Bottle.open(to, boat, 1.4f) ? 0f : 20f);
                if (good > best) {
                    best = good;
                    from.set(to);
                }
            }
        }
        at.set(boat).add(0f, 0.8f, 0f);
    }

    void close() {
        weight = 0f;
        if (rig != null) {
            SequenceEye.release(this);
            LocalPrefabs.destroy(rig);
            rig = null;
        }
    }
}
