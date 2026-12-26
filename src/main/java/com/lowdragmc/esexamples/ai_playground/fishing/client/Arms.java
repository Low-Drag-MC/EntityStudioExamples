package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How one of the crew looks to all others: with both hands on the rod, or on the oars, and then the rod leans in the stern;
 * the chest turned to where the rod points, the feet on the boat's floor. The body itself is EntityStudio's player, and
 * these are the last layer over it ({@code dev.ArmsAssets}).
 *
 * <p>Two frames of reference: the rules', and the body's as its bones are told: up from its feet, ahead along −z, +x to its
 * right.
 */
final class Arms {

    /** Where the right hand holds the rod, for a rod that points ahead. */
    private static final Vector3f HOLD = new Vector3f(0.12f, 0.99f, -0.17f);
    /** How much larger a rod is in such hands than before one's own eyes. */
    static final float ROD = 1.25f;
    private static final Vector3f EYE = new Vector3f(0f, 1.62f, 0f);
    /** The other hand is farther before, so its shoulder is as well: how far the chest is turned off the rod, radians. */
    private static final float STANCE = 0.40f;
    /** How far a chest turns on its hips, and how far round a rod is held by who sits. */
    private static final float CHEST = 1.15f;
    private static final float ROUND = 2.0f;
    private static final float HEAD = 1.3f;
    /** So far off the bow the rower keeps the rod while somebody sits before them: out of that one's eyes. */
    private static final float ASIDE = 0.98f;
    /** How far who rows leans with the stroke. */
    private static final float LEANS = 0.36f;

    /** Where the rod leans while its hands row, in the boat's own places: beside the seat, over the stern. */
    private static final Vector3f STOWED = new Vector3f(0.52f, 0.16f, 0.62f);
    private static final Vector3f STOWED_WAY = new Vector3f(0.22f, 0.80f, 0.50f).normalize();
    /** The boat's floor, and where a foot's ankle is over it, before each seat and to a side: there is little room in the bow. */
    private static final float FLOOR = -0.12f;
    private static final Vector3f[] FOOT = {new Vector3f(0.13f, 0.12f, -0.36f), new Vector3f(0.08f, 0.26f, -0.04f)};
    /** Where a caught fish is held up by its lip. */
    private static final Vector3f SHOWS = new Vector3f(-0.20f, 1.20f, -0.42f);

    private final SeaView view;
    /** 1 while the hands are on the oars, 0 on the rod. */
    private float oars;
    /** 1 while the left hand is at the reel; and while it holds a fish. */
    private float reels;
    private float fish;
    /** Which way the rod points off where the body faces, to the right. */
    private float round;
    private float side = 1f;
    private boolean known;

    private final Matrix4f toRules = new Matrix4f();
    private final Matrix4f toBody = new Matrix4f();
    @Nullable
    private AnimGraphInstance layer;
    /** Where the rod is held and where it points, in the rules' places. */
    final Vector3f grip = new Vector3f();
    final Vector3f way = new Vector3f();

    Arms(SeaView view) {
        this.view = view;
    }

    /**
     * Where the rod is in this frame.
     *
     * @return false while the body is not known, or is not one that is told where its hands go
     */
    boolean holds(Player player, Chart.Sailor sailor, Report.Line line, float seconds, float partial) {
        if (!stands(player, sailor, partial)) {
            known = false;
            return false;
        }
        boolean sits = sailor.boat() >= 0;
        BoatLook boat = sits ? view.boats[sailor.boat()] : null;
        boolean swings = line.state() == Tackle.State.HOME && line.reels();
        boolean rows = sits && sailor.seat() == 0 && (boat.isRowed() || line.state() == Tackle.State.HOME && !swings);
        float moves = known ? 1f - (float) Math.exp(-9f * seconds) : 1f;
        oars += ((rows ? 1f : 0f) - oars) * moves;

        Vector3f look = toBody.transformDirection(new Vector3f((float) Math.sin(line.yaw()), 0f, (float) Math.cos(line.yaw())));
        float off = (float) Math.atan2(look.x, -look.z);
        float to = sits ? Math.clamp(off, -ROUND, ROUND) : off;
        if (sits && sailor.seat() == 0 && view.chart().on(sailor.boat(), 1) != null && Math.abs(off) < ASIDE) {
            side = Math.abs(off) > 0.15f ? Math.signum(off) : side;
            to = side * ASIDE;
        }
        round = known ? round + Mth.wrapDegrees((to - round) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * moves : to;
        known = true;

        Vector3f hand = ahead(HOLD);
        // the rules' places look along +z with +x to the left
        Vector3f tip = Fisher.tip(EYE, -round, line.pitch(), new Vector3f()).mul(-1f, 1f, -1f);
        // on its way from one side to the other it goes up over the head of who sits there
        tip.y += sits && sailor.seat() == 0 ? 1.4f * Math.min(1f, Math.abs(to - round)) : 0f;
        way.set(tip).sub(hand).normalize();
        toRules.transformPosition(grip.set(hand));
        toRules.transformDirection(way);
        if (sits && oars > 0.001f) {
            Vector3f from = boat.on(STOWED, partial);
            Vector3f leans = boat.on(new Vector3f(STOWED).add(STOWED_WAY), partial).sub(from);
            grip.lerp(from, oars);
            way.lerp(leans, oars).normalize();
        }
        return true;
    }

    /** Tells the body where its hands are, when the rod is where it is held. */
    void reach(Chart.Sailor sailor, Report.Line line, RodLook rod, @Nullable Vector3f lip, float seconds, float partial) {
        float moves = 1f - (float) Math.exp(-12f * seconds);
        reels += ((line.reels() && line.state() != Tackle.State.HOME ? 1f : 0f) - reels) * moves;
        fish += ((lip != null ? 1f : 0f) - fish) * moves;
        Vector3f right = toBody.transformPosition(rod.on(Parts.ROD_GRIP));
        Vector3f left = toBody.transformPosition(rod.on(Parts.ROD_FORE)).lerp(toBody.transformPosition(rod.knob()), reels);
        if (lip != null) {
            left.lerp(toBody.transformPosition(new Vector3f(lip)), fish);
        }
        float chest = Math.clamp(round, -CHEST, CHEST) + STANCE;
        float lean = 0f;
        BoatLook boat = sailor.boat() >= 0 ? view.boats[sailor.boat()] : null;
        if (boat != null) {
            right.lerp(toBody.transformPosition(boat.oarGrip(1, partial)), oars);
            left.lerp(toBody.transformPosition(boat.oarGrip(-1, partial)), oars);
            chest *= 1f - oars;
            lean = LEANS * (0.35f + 0.65f * boat.leans()) * oars;
            float[] seat = Voyage.SEAT[sailor.seat()];
            Vector3f ankle = FOOT[sailor.seat()];
            for (int i = -1; i <= 1; i += 2) {
                Vector3f foot = boat.on(new Vector3f(-seat[0] + i * ankle.x, FLOOR + ankle.y, -seat[2] + ankle.z), partial);
                tell(Parts.FOOT + (i > 0 ? "r" : "l"), toBody.transformPosition(foot));
            }
        }
        tell(Parts.HAND + "r", right);
        tell(Parts.HAND + "l", left);
        // out, down and a little behind, off the chest
        tell(Parts.ELBOW + "r", new Vector3f(0.95f, 0.55f, 0.35f).rotateY(-chest));
        tell(Parts.ELBOW + "l", new Vector3f(-0.95f, 0.55f, 0.35f).rotateY(-chest));
        // the head goes round with the chest, and is to look where it did
        Vector3f look = toBody.transformDirection(new Vector3f((float) Math.sin(line.yaw()), 0f, (float) Math.cos(line.yaw())));
        float off = (float) Math.atan2(look.x, -look.z);
        float head = Math.clamp(off, chest - HEAD, chest + HEAD) - chest - Math.clamp(off, -HEAD, HEAD);
        tell(Parts.CHEST, new Vector3f(-lean * Mth.RAD_TO_DEG / 2f, -chest * Mth.RAD_TO_DEG / 2f, 0f));
        tell(Parts.HEAD, new Vector3f(lean * Mth.RAD_TO_DEG, -head * Mth.RAD_TO_DEG, 0f));
        tell(Parts.HOLDS, 1f);
        tell(Parts.SITS, boat != null ? 1f : 0f);
    }

    /** Where a fish is held up, in the rules' places. */
    Vector3f shows() {
        return toRules.transformPosition(ahead(SHOWS));
    }

    /** Which way the chest is turned to the rod, in the rules' way. */
    float yaw() {
        Vector3f to = toRules.transformDirection(ahead(new Vector3f(0f, 0f, -1f)));
        return (float) Math.atan2(to.x, to.z);
    }

    /** What is at {@code at} for a rod that points ahead. */
    private Vector3f ahead(Vector3f at) {
        return new Vector3f(at).rotateY(-Math.clamp(round, -CHEST, CHEST));
    }

    /** Finds the body, and where it is drawn. */
    private boolean stands(Player player, Chart.Sailor sailor, float partial) {
        AnimationBlueprintComponent body = ESEntityRuntime.find(player, AnimationBlueprintComponent.class);
        ESObject rig = body == null ? null : body.poseRoot();
        AnimGraphInstance main = body == null ? null : body.instance();
        layer = body == null ? null : body.linkedInstances().get(Parts.ARMS_BLUEPRINT);
        if (rig == null || main == null || layer == null || sailor.boat() >= 0 && !view.boats[sailor.boat()].isKnown()) {
            return false;
        }
        Vec3 feet = player.getPosition(partial);
        rig.levelMatrix(toRules, partial, feet.x, feet.y, feet.z);
        if (sailor.boat() >= 0) {
            toRules.mulLocal(Riders.moved(view, player, sailor, partial));
        }
        // the layer comes before the body is turned to where it faces
        int turn = main.paramIndex(VanillaPlayerAnimUpdate.BODY_TURN);
        if (turn >= 0) {
            toRules.rotateY(main.getParam(turn + 1) * Mth.DEG_TO_RAD);
        }
        Vector3f at = view.place().rules(feet);
        toRules.mulLocal(new Matrix4f().translate(at).rotate(new Quaternionf(view.place().turned()).conjugate()));
        toRules.invert(toBody);
        return true;
    }

    private void tell(String name, Vector3f value) {
        int slot = layer.paramIndex(name);
        if (slot >= 0) {
            layer.setFloat(slot, value.x);
            layer.setFloat(slot + 1, value.y);
            layer.setFloat(slot + 2, value.z);
        }
    }

    private void tell(String name, float value) {
        int slot = layer.paramIndex(name);
        if (slot >= 0) {
            layer.setFloat(slot, value);
        }
    }
}
