package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.MoveState;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.core.movement.instant.InstantMoveEffect;
import com.lowdragmc.entitystudio.core.movement.instant.InstantMoveEffectType;
import com.lowdragmc.entitystudio.core.movement.instant.InstantMoveEffects;
import com.lowdragmc.entitystudio.core.state.ESStateIn;
import com.lowdragmc.entitystudio.core.state.ESStateOut;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * Puts a car back on its wheels: somewhere, facing the way it faced, level, and still.
 *
 * <p>An instant effect, as anything else that moves a body outside its own simulation: queued by the server, it reaches
 * a driver predicting the car as a correction, and the next tick of either backend starts from it (the kinematic one
 * adopts a turn and speed it did not make, the physics one puts its rigid body there).
 *
 * @implNote Unreal's vehicle template's {@code DoResetVehicle}: {@code SetActorTransform} with the rotation's pitch and
 * roll zeroed and {@code TeleportPhysics}, then both of the mesh's velocities zeroed.
 */
public final class VehicleResetEffect extends InstantMoveEffect {

    public static final InstantMoveEffectType<VehicleResetEffect> TYPE =
            InstantMoveEffects.register("es_examples_vehicle:vehicle_reset", VehicleResetEffect::new);

    /** Where to, in the level. */
    public final Vector3d targetLocation = new Vector3d();

    public VehicleResetEffect() {}

    public static VehicleResetEffect to(double x, double y, double z) {
        VehicleResetEffect effect = new VehicleResetEffect();
        effect.targetLocation.set(x, y, z);
        return effect;
    }

    @Override
    public InstantMoveEffectType<?> type() {
        return TYPE;
    }

    @Override
    public boolean apply(MoveState state, Context context) {
        if (!context.teleportTo(targetLocation.x, targetLocation.y, targetLocation.z)) {
            return false;
        }
        // the yaw the turn decomposes to, as Unreal's reads the actor's rotator and zeroes the other two
        state.pitch = 0f;
        state.roll = 0f;
        state.velocity.set(0f, 0f, 0f);
        VehicleMoveBlock block = state.peek(VehicleMoveBlock.TYPE);
        if (block != null) {
            Quaternionf level = Orientation.toQuaternion(state.yaw, 0f, 0f, new Quaternionf());
            block.rotation.set(level.x, level.y, level.z, level.w);
            block.linearVelocity.zero();
            block.angularVelocity.zero();
            block.sim.wake();
        }
        return true;
    }

    @Override
    public void write(ESStateOut out) {
        out.f64(targetLocation.x);
        out.f64(targetLocation.y);
        out.f64(targetLocation.z);
    }

    @Override
    public void read(ESStateIn in) {
        targetLocation.set(in.f64(), in.f64(), in.f64());
    }

    @Override
    public InstantMoveEffect copy() {
        return to(targetLocation.x, targetLocation.y, targetLocation.z);
    }
}
