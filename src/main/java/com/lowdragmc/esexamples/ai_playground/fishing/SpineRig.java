package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.entitystudio.core.controlrig.ControlRigDefinition;
import com.lowdragmc.entitystudio.core.controlrig.RigContext;
import com.lowdragmc.entitystudio.core.controlrig.RigLogic;
import com.lowdragmc.entitystudio.core.controlrig.RigVariables;
import com.lowdragmc.entitystudio.core.controlrig.hierarchy.RigBoneElement;
import com.lowdragmc.entitystudio.core.controlrig.hierarchy.RigHierarchy;
import com.lowdragmc.entitystudio.core.ik.Trs;
import com.lowdragmc.entitystudio.core.rigvm.RigType;
import com.lowdragmc.entitystudio.runtime.controlrig.ControlRigs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Control Rig that makes a fish swim: over whatever clip it plays, its spine is bent along the way it has come, and a
 * wave runs down it that is as quick and as wide as it goes. The first spine bone is the head's, which goes ahead; each of
 * the others follows the one before.
 */
public final class SpineRig implements RigLogic {

    public static final ResourceLocation ID = FishingExample.id("spine");

    /** How far the tail is swung to the side of +x and up from where the head looks, radians over the whole body. */
    public static final String BEND = "Bend";
    public static final String NOD = "Nod";
    /** How wide the wave down its spine is at the tail, radians a joint, and where in its round it is at the head. */
    public static final String WAVE = "Wave";
    public static final String PHASE = "Phase";
    /** 1 for one whose wave goes up and down (a ray, a squid), 0 for the others. */
    public static final String FLAT = "Flat";
    /** For a body as long as the Old One's: each joint by itself, yaw and pitch; they are added to the bend. */
    public static final int JOINTS = 11;

    public static String joint(int number) {
        return "Joint" + number;
    }

    /** How many radians the wave is behind from one end of the body to the other. */
    private static final float LAG = 3.6f;

    private final List<RigBoneElement> spine = new ArrayList<>();
    private RigHierarchy known;
    private final Trs trs = new Trs();
    private final Trs rest = new Trs();
    private final Quaternionf turn = new Quaternionf();

    static void register() {
        ControlRigs.register(ID, ControlRigDefinition.builder()
                .importBonesOnBind()
                .variables(SpineRig::declares)
                .logic(SpineRig::new)
                .build());
    }

    private static void declares(RigVariables.Builder declare) {
        for (String name : List.of(BEND, NOD, WAVE, PHASE, FLAT)) {
            declare.input(name, RigType.FLOAT, 0f);
        }
        for (int i = 1; i <= JOINTS; i++) {
            declare.input(joint(i), RigType.VECTOR3, new Vector3f());
        }
    }

    @Override
    public void forwardsSolve(RigContext context) {
        RigHierarchy bones = context.hierarchy();
        if (known != bones) {
            known = bones;
            spine.clear();
            for (int i = 0; ; i++) {
                RigBoneElement bone = bones.findBone(Parts.SPINE + i);
                if (bone == null) {
                    break;
                }
                spine.add(bone);
            }
        }
        RigVariables told = context.variables();
        int joints = spine.size() - 1;
        if (joints < 1) {
            return;
        }
        float bend = told.getFloat(told.index(BEND)) / joints;
        float nod = told.getFloat(told.index(NOD)) / joints;
        float wave = told.getFloat(told.index(WAVE));
        float phase = told.getFloat(told.index(PHASE));
        boolean flat = told.getFloat(told.index(FLAT)) > 0.5f;
        for (int i = 0; i <= joints; i++) {
            float part = i / (float) joints;
            // the head goes a little against the tail, or it is all drawn from the nose
            float swing = wave * (i == 0 ? -0.35f : 0.35f + 0.65f * part) * (float) Math.sin(phase - LAG * part);
            float yaw = i == 0 ? 0f : bend;
            float pitch = i == 0 ? 0f : nod;
            if (flat) {
                pitch += swing;
            } else {
                yaw += swing;
            }
            if (i > 0 && i <= JOINTS) {
                Vector3f by = told.get(told.index(joint(i)));
                yaw += by.x;
                pitch += by.y;
            }
            if (Math.abs(yaw) + Math.abs(pitch) < 1e-4f) {
                continue;
            }
            // about the model's own axes, whichever way the bone's lie; it looks along −z, its tail is behind
            RigBoneElement bone = spine.get(i);
            bones.getInitialGlobalTransform(bone, rest);
            turn.rotationY(yaw).rotateX(-pitch);
            bones.getLocalTransform(bone, trs);
            trs.rotation.mul(rest.rotation.conjugate(new Quaternionf())).mul(turn).mul(rest.rotation);
            bones.setLocalTransform(bone, trs, true);
        }
    }
}
