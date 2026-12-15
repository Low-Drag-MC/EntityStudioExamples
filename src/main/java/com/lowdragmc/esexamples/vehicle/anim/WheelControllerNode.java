package com.lowdragmc.esexamples.vehicle.anim;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphBinding;
import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.animgraph.compile.PoseNodeCompiler;
import com.lowdragmc.entitystudio.core.animgraph.compile.PoseNodeCompilers;
import com.lowdragmc.entitystudio.core.animgraph.control.BoneReference;
import com.lowdragmc.entitystudio.core.animgraph.control.BoneTransforms;
import com.lowdragmc.entitystudio.core.animgraph.nodes.SkeletalControlNode;
import com.lowdragmc.entitystudio.core.skeleton.LocalPose;
import com.lowdragmc.entitystudio.core.skeleton.ModelPose;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.esexamples.vehicle.sim.WheelState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

/**
 * Wheel Controller: UE's {@code FAnimNode_WheelController}, the car's wheels on its model. Each listed bone is turned
 * about its axle, steered and lifted by its spring as the wheel it follows is in the car's movement.
 *
 * <p>The car is the movement the blueprint is about ({@code AnimGraphInstance.movementSource}), which on the car's own
 * model is the car. Anything else moves no bone: a blueprint previewed in the editor has no car under it.
 *
 * <p>UE turns the bone in its parent's frame, which is the car's in UE's rigs; this turns it in the model's, so a bone
 * rigged at any angle turns about the car's axle all the same. The stage coach effect is UE's
 * {@code UVehicleAnimationInstance}'s, off as its is (no spokes).
 */
public final class WheelControllerNode extends SkeletalControlNode<WheelControllerNode.Bound> {

    public static final String TYPE = "es_examples_vehicle:wheel_controller";

    /** The options, as the editor saves them. */
    public static final String WHEELS = "wheels";
    public static final String SPOKES = "spokes";
    public static final String MAX_SPOKE_SPEED = "maxSpokeSpeed";
    public static final String SHUTTER_SPEED = "shutterSpeed";

    /** UE's {@code FAnimNode_StageCoachWheelController} defaults: degrees a second, frames a second. */
    public static final float DEFAULT_MAX_SPOKE_SPEED = 256;
    public static final float DEFAULT_SHUTTER_SPEED = 30;

    private final List<WheelBone> wheels;
    private final int spokes;
    private final float maxSpokeSpeed;
    private final float shutterSpeed;

    public WheelControllerNode(
            Links links, List<WheelBone> wheels, int spokes, float maxSpokeSpeed, float shutterSpeed, int stateSlot) {
        super(links, stateSlot);
        this.wheels = List.copyOf(wheels);
        this.spokes = spokes;
        this.maxSpokeSpeed = maxSpokeSpeed;
        this.shutterSpeed = shutterSpeed;
    }

    /** Called once on both sides at common setup: a server runs the blueprints its bodies run. */
    public static void register() {
        PoseNodeCompilers.register(TYPE, compiler());
    }

    static PoseNodeCompiler compiler() {
        return context -> {
            List<WheelBone> rows = new ArrayList<>();
            for (String row : context.node().stringOption(WHEELS, "").split(";")) {
                if (!row.isBlank()) {
                    rows.add(WheelBone.parse(row.trim()));
                }
            }
            return new WheelControllerNode(
                    context.skeletalControlLinks(),
                    rows,
                    Math.max(0, context.node().intOption(SPOKES, 0)),
                    context.node().floatOption(MAX_SPOKE_SPEED, DEFAULT_MAX_SPOKE_SPEED),
                    context.node().floatOption(SHUTTER_SPEED, DEFAULT_SHUTTER_SPEED),
                    context.nextStateSlot());
        };
    }

    public static final class Bound extends State {
        BoneReference[] bones = new BoneReference[0];
        WheelMotion[] motion = new WheelMotion[0];
        double[] spin = new double[0];
        float[] steer = new float[0];
        float[] lift = new float[0];
        /** Whether a car was there to follow at the last update. */
        boolean driven;
        final WheelMotion.Scratch scratch = new WheelMotion.Scratch();

        Bound(int jointCount) {
            super(jointCount);
        }
    }

    @Override
    protected Bound newState(AnimGraphBinding binding) {
        return new Bound(binding.skeleton().jointCount());
    }

    @Override
    protected void initializeBoneReferences(Skeleton skeleton, Bound state) {
        if (state.bones.length != wheels.size()) {
            int n = wheels.size();
            state.bones = new BoneReference[n];
            state.motion = new WheelMotion[n];
            state.spin = new double[n];
            state.steer = new float[n];
            state.lift = new float[n];
            for (int i = 0; i < n; i++) {
                state.bones[i] = new BoneReference();
                state.motion[i] = new WheelMotion();
            }
        }
        for (int i = 0; i < wheels.size(); i++) {
            state.bones[i].initialize(skeleton, wheels.get(i).bone.name());
        }
    }

    @Override
    protected boolean isValidToEvaluate(Skeleton skeleton, Bound state) {
        for (BoneReference bone : state.bones) {
            if (bone.isValid()) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void updateInternal(AnimGraphInstance instance, Bound s, float dt) {
        s.driven = instance.movementSource() instanceof VehicleMovementComponent;
        if (!(instance.movementSource() instanceof VehicleMovementComponent car)) {
            return;
        }
        Entity host = car.hostEntity();
        int tick = host == null ? 0 : host.tickCount;
        float partialTicks = FrameTime.partialTicks();
        for (int i = 0; i < wheels.size(); i++) {
            WheelBone row = wheels.get(i);
            WheelState wheel = car.wheel(row.wheel);
            WheelMotion motion = s.motion[i];
            if (wheel == null) {
                continue;
            }
            motion.sample(tick, wheel.angularPosition, wheel.omega, (float) wheel.steeringAngle,
                    (float) wheel.suspensionOffset);
            s.spin[i] = !row.spin ? 0
                    : spokes > 0 ? motion.blurredSpin(dt, spokes, maxSpokeSpeed, shutterSpeed)
                    : motion.spin(partialTicks);
            s.steer[i] = motion.steer(partialTicks);
            s.lift[i] = motion.lift(partialTicks);
        }
    }

    @Override
    protected void evaluateSkeletalControl(
            AnimGraphInstance instance,
            Skeleton skeleton,
            Bound s,
            ModelPose model,
            LocalPose local,
            BoneTransforms out) {
        if (!s.driven) {
            return;
        }
        for (int i = 0; i < wheels.size(); i++) {
            BoneReference bone = s.bones[i];
            if (!bone.isValid() || !s.motion[i].sampled()) {
                continue;
            }
            int joint = bone.index();
            Matrix4f pose = model.matrix(joint);
            WheelMotion.place(pose, s.spin[i], s.steer[i], s.lift[i], s.scratch, out.add(joint));
        }
    }

    public List<WheelBone> wheels() {
        return wheels;
    }
}
