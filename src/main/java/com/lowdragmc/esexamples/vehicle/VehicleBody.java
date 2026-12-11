package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.esexamples.vehicle.sim.VehicleChassisSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleMassProperties;
import com.lowdragmc.minebox3d.physics.MassData;
import java.util.Arrays;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The car's body as the rigid body on its prefab has it: its colliders, its weight, and the frame they are in.
 *
 * <p>That frame is the prefab's, which faces the other way from the car's: a model faces -Z, and the prefab is turned
 * half round onto its entity (ES's {@code PrefabInstance.MODEL_HALF_TURN}), while the car's frame is the mover's, X
 * left, Y up, Z forward. So a point (x, y, z) of the body is (-x, y, -z) of the car's, and the body is turned as the car
 * is, then half round.
 */
final class VehicleBody {

    /** The half turn from the car's frame to its body's, about the up. */
    static final Quaternionfc HALF_TURN = new Quaternionf().rotationY((float) Math.PI);

    private VehicleBody() {}

    /** The body's turn for a car turned by {@code car}. */
    static Quaternionf bodyTurn(Quaternionfc car, Quaternionf dest) {
        return dest.set(car).mul(HALF_TURN).normalize();
    }

    /** The car's turn for a body turned by {@code body}. */
    static Quaternionf carTurn(Quaternionfc body, Quaternionf dest) {
        return dest.set(body).mul(HALF_TURN).normalize();
    }

    /** {@code point} of the body's frame in the car's, or the other way round: the same flip. */
    static Vector3d flip(double x, double y, double z, Vector3d dest) {
        return dest.set(-x, y, -z);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // weighing

    /** What {@code body} — mass data in the body's frame — is in the car's: its principal moments the diagonal. */
    static VehicleMassProperties inCarFrame(MassData body) {
        return new VehicleMassProperties(
                body.mass,
                flip(body.centerX, body.centerY, body.centerZ, new Vector3d()),
                new Vector3d(body.inertia.m00, body.inertia.m11, body.inertia.m22));
    }

    /**
     * Weighs {@code data} — what the body's settings make of its colliders, in its frame — as the car's settings
     * {@code c} say ({@link VehicleMassProperties#over}), {@code nudge} the body's own centre-of-mass offset.
     *
     * @implNote Unreal scales the body's principal moments; the body's whole inertia is scaled here, each entry by the
     *     square roots of the scales of its row and its column: the same where the inertia has no products, and the
     *     body still turns about the axes its colliders give it.
     */
    static void weighOver(VehicleChassisSettings c, MassData data, Vector3fc nudge) {
        VehicleMassProperties body = inCarFrame(data);
        VehicleMassProperties car = VehicleMassProperties.over(
                c, body, flip(nudge.x(), nudge.y(), nudge.z(), new Vector3d()));
        float[] root = {
            root(car.inertia.x, body.inertia.x), root(car.inertia.y, body.inertia.y), root(car.inertia.z, body.inertia.z)
        };
        Matrix3f inertia = data.inertia;
        for (int column = 0; column < 3; column++) {
            for (int row = 0; row < 3; row++) {
                inertia.set(column, row, inertia.get(column, row) * root[column] * root[row]);
            }
        }
        Vector3d centre = flip(car.centerOfMass.x, car.centerOfMass.y, car.centerOfMass.z, new Vector3d());
        data.set((float) car.mass, (float) centre.x, (float) centre.y, (float) centre.z);
    }

    /**
     * Whether {@code data} weighs anything that turns: a rigid body whose colliders all count for nothing still has a
     * least mass, but no inertia, and a car of no inertia spins without end.
     */
    static boolean weighable(MassData data) {
        return data.mass > 0 && data.inertia.m00 > 0 && data.inertia.m11 > 0 && data.inertia.m22 > 0;
    }

    private static float root(double scaled, double was) {
        return was > 0 ? (float) Math.sqrt(scaled / was) : 1f;
    }

    /**
     * The car weighed by {@code body} as its colliders and settings stand, the car's settings {@code c} over that: on
     * any side, whether the body is made there or not. Null with no collider to weigh.
     */
    @Nullable
    static VehicleMassProperties weigh(VehicleChassisSettings c, RigidBodyComponent body) {
        MassData data = body.massProperties(new MassData());
        if (!weighable(data)) {
            return null;
        }
        weighOver(c, data, body.centerOfMassNudge());
        return inCarFrame(data);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // the shape

    /** The body's colliders as boxes in the car's frame: what a car moved without the physics is swept as. */
    static final class Boxes {
        int count;
        /** Each box's middle, its turn and its half extents, in the car's frame. */
        Vector3d[] centre = new Vector3d[0];
        Quaterniond[] turn = new Quaterniond[0];
        Vector3d[] half = new Vector3d[0];
        /** How far the farthest corner is from the car's origin, metres. */
        double reach;

        /** The colliders of the body, each as the box round it: a ball or a capsule swept as the box it fits in. */
        void of(List<RigidBodyComponent.PlacedShape> shapes) {
            count = 0;
            reach = 0;
            if (centre.length < shapes.size()) {
                int was = centre.length;
                centre = Arrays.copyOf(centre, shapes.size());
                turn = Arrays.copyOf(turn, shapes.size());
                half = Arrays.copyOf(half, shapes.size());
                for (int i = was; i < shapes.size(); i++) {
                    centre[i] = new Vector3d();
                    turn[i] = new Quaterniond();
                    half[i] = new Vector3d();
                }
            }
            Quaternionf carTurn = new Quaternionf();
            for (RigidBodyComponent.PlacedShape placed : shapes) {
                EsShape shape = placed.shape();
                Vector3d h = half[count];
                switch (shape.kind) {
                    case SPHERE -> h.set(shape.radius);
                    case CAPSULE -> h.set(shape.radius, shape.radius + Math.max(shape.halfHeight, 0f), shape.radius);
                    default -> h.set(shape.halfExtents.x, shape.halfExtents.y, shape.halfExtents.z);
                }
                Vector3f at = placed.centre();
                flip(at.x, at.y, at.z, centre[count]);
                // a turn in the body's frame is the same turn about the flipped axes: half round, it, half back
                HALF_TURN.mul(placed.turn(), carTurn).mul(HALF_TURN);
                turn[count].set(carTurn.x, carTurn.y, carTurn.z, carTurn.w).normalize();
                reach = Math.max(reach, centre[count].length() + h.length());
                count++;
            }
        }
    }
}
