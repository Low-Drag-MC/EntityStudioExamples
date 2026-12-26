package com.lowdragmc.esexamples.ai_playground.band;

import com.lowdragmc.entitystudio.core.controlrig.ControlRigDefinition;
import com.lowdragmc.entitystudio.core.controlrig.RigContext;
import com.lowdragmc.entitystudio.core.controlrig.RigLogic;
import com.lowdragmc.entitystudio.core.controlrig.RigVariables;
import com.lowdragmc.entitystudio.core.controlrig.hierarchy.RigBoneElement;
import com.lowdragmc.entitystudio.core.controlrig.hierarchy.RigHierarchy;
import com.lowdragmc.entitystudio.core.controlrig.units.RigIk;
import com.lowdragmc.entitystudio.core.ik.Trs;
import com.lowdragmc.entitystudio.core.rigvm.RigType;
import com.lowdragmc.entitystudio.runtime.controlrig.ControlRigs;
import com.lowdragmc.esexamples.ai_playground.band.Monster.Hand;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Control Rig that makes a musician play what is heard. Its clips only keep it in the groove; over them this turns some
 * bones by numbers from the game, and lays its hands where the game wants them on what it plays, wherever that has moved to.
 */
public final class MusicianRig implements RigLogic {

    /**
     * What the game tells of one hand, in the axes of the model as it stands on the stage, and as if what it plays had never
     * moved from where it is at rest: where its wrist is, where its fingers or its stick point, where its palm looks, and how
     * much of that is done.
     */
    public static String at(int hand) {
        return "Hand" + hand + "At";
    }

    public static String points(int hand) {
        return "Hand" + hand + "Points";
    }

    public static String palm(int hand) {
        return "Hand" + hand + "Palm";
    }

    public static String plays(int hand) {
        return "Hand" + hand + "Plays";
    }

    /** By how many degrees {@code bone} is leant forward, turned to its left and rolled over to its left, from where its clip has it. */
    public static String turn(String bone) {
        return "Turn_" + bone.replace('.', '_');
    }

    private static final Vector3f ALONG = new Vector3f(0f, 1f, 0f);

    private final Monster who;
    private final RigIk.TwoBoneWork work = new RigIk.TwoBoneWork();
    private final Trs trs = new Trs();
    private final Trs on = new Trs();
    private final Trs rest = new Trs();
    private final Trs upper = new Trs();
    private final Trs lower = new Trs();
    private final Trs hand = new Trs();
    private final Trs goal = new Trs();
    private final Vector3f pole = new Vector3f();

    private MusicianRig(Monster who) {
        this.who = who;
    }

    static void register(Monster who) {
        ControlRigs.register(who.rig(), ControlRigDefinition.builder()
                .importBonesOnBind()
                .variables(declare -> declares(who, declare))
                .logic(() -> new MusicianRig(who))
                .build());
    }

    private static void declares(Monster who, RigVariables.Builder declare) {
        for (int i = 0; i < who.hands.size(); i++) {
            declare.input(at(i), RigType.VECTOR3, new Vector3f());
            declare.input(points(i), RigType.VECTOR3, new Vector3f(0f, -1f, 0f));
            declare.input(palm(i), RigType.VECTOR3, new Vector3f(0f, 0f, 1f));
            declare.input(plays(i), RigType.FLOAT, 0f);
        }
        for (String bone : who.turns) {
            declare.input(turn(bone), RigType.VECTOR3, new Vector3f());
        }
    }

    @Override
    public void forwardsSolve(RigContext context) {
        RigHierarchy bones = context.hierarchy();
        RigVariables told = context.variables();
        boolean turned = isTurned(bones);
        for (String name : who.turns) {
            RigBoneElement bone = bones.findBone(name);
            Vector3f by = told.get(told.index(turn(name)));
            if (bone != null && by.lengthSquared() > 1e-6f) {
                bones.getInitialGlobalTransform(bone, rest);
                Quaternionf turn = new Quaternionf()
                        .rotateAxis((float) Math.toRadians(by.y), 0f, 1f, 0f)
                        .rotateAxis((float) Math.toRadians(by.z), way(new Vector3f(0f, 0f, 1f), turned))
                        .rotateAxis((float) Math.toRadians(by.x), way(new Vector3f(-1f, 0f, 0f), turned));
                bones.getLocalTransform(bone, trs);
                trs.rotation.mul(rest.rotation.conjugate(new Quaternionf())).mul(turn).mul(rest.rotation);
                bones.setLocalTransform(bone, trs, true);
            }
        }
        for (int i = 0; i < who.hands.size(); i++) {
            float much = told.getFloat(told.index(plays(i)));
            if (much > 0.001f) {
                lays(bones, told, i, who.hands.get(i), Math.min(1f, much), turned);
            }
        }
    }

    private void lays(RigHierarchy bones, RigVariables told, int number, Hand which, float much, boolean turned) {
        RigBoneElement a = bones.findBone(which.upper());
        RigBoneElement b = bones.findBone(which.lower());
        RigBoneElement c = bones.findBone(which.hand());
        RigBoneElement held = which.on().isEmpty() ? null : bones.findBone(which.on());
        if (a == null || b == null || c == null) {
            return;
        }
        boolean drums = held == null;
        float side = which.side().endsWith("L") ? 1f : -1f;
        bones.getInitialGlobalTransform(c, rest);
        Quaternionf restHand = new Quaternionf(rest.rotation);

        Vector3f at = way(told.get(told.index(at(number))), turned);
        Vector3f points = way(told.get(told.index(points(number))), turned);
        Vector3f palm = way(told.get(told.index(palm(number))), turned);
        // how it is held at rest: fingers down and palm inwards, or a stick straight ahead
        Quaternionf from = frame(way(drums ? new Vector3f(0f, 0f, -1f) : new Vector3f(0f, -1f, 0f), turned),
                way(drums ? new Vector3f(0f, -1f, 0f) : new Vector3f(side, 0f, 0f), turned));
        goal.translation.set(at);
        goal.rotation.set(frame(points, palm)).mul(from.conjugate()).mul(restHand);
        if (held != null) {
            bones.getGlobalTransform(held, on);
            bones.getInitialGlobalTransform(held, rest);
            Quaternionf moved = new Quaternionf(on.rotation).mul(rest.rotation.conjugate(new Quaternionf()));
            goal.translation.sub(rest.translation);
            moved.transform(goal.translation).add(on.translation);
            goal.rotation.premul(moved);
        }

        bones.getGlobalTransform(a, upper);
        bones.getGlobalTransform(b, lower);
        bones.getGlobalTransform(c, hand);
        goal.scale.set(hand.scale);
        goal.translation.lerp(hand.translation, 1f - much);
        goal.rotation.slerp(hand.rotation, 1f - much);
        // its elbow goes on out to where the clip has it
        pole.set(lower.translation).mul(3f).sub(upper.translation).sub(hand.translation);
        RigIk.basicTwoBoneIk(
                upper, lower, goal, pole, ALONG, ALONG, 0f, length(bones, b), length(bones, c), false, 1f, 1f, work);
        bones.setGlobalTransform(a, upper, true);
        bones.setGlobalTransform(b, lower, true);
        bones.setGlobalTransform(c, goal, true);
    }

    /** Whether the model lies there looking the other way than the stage counts: then its left thigh is not on the stage's left. */
    private boolean isTurned(RigHierarchy bones) {
        RigBoneElement left = bones.findBone("thigh.L");
        if (left == null) {
            return false;
        }
        bones.getInitialGlobalTransform(left, rest);
        return rest.translation.x > 0f;
    }

    /** How long the bone before {@code bone} is. */
    private float length(RigHierarchy bones, RigBoneElement bone) {
        bones.getInitialLocalTransform(bone, trs);
        return trs.translation.length();
    }

    private static Vector3f way(Vector3f told, boolean turned) {
        return turned ? new Vector3f(-told.x, told.y, -told.z) : new Vector3f(told);
    }

    /** The turn that takes y to {@code points} and z as near to {@code palm} as that allows. */
    private static Quaternionf frame(Vector3f points, Vector3f palm) {
        Vector3f y = new Vector3f(points).normalize();
        Vector3f z = new Vector3f(palm);
        z.fma(-z.dot(y), y);
        if (z.lengthSquared() < 1e-6f) {
            z.set(y.y, y.z, y.x).fma(-(y.y * y.x + y.z * y.y + y.x * y.z), y);
        }
        z.normalize();
        Vector3f x = new Vector3f(y).cross(z);
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
    }

    /** The bones' names a rig needs of a model; for whoever builds one. */
    @Nullable
    public static String missing(Monster who, List<String> bones) {
        for (Hand hand : who.hands) {
            for (String bone : List.of(hand.upper(), hand.lower(), hand.hand(), hand.on())) {
                if (!bone.isEmpty() && !bones.contains(bone)) {
                    return bone;
                }
            }
        }
        return who.turns.stream().filter(bone -> !bones.contains(bone)).findFirst().orElse(null);
    }
}
