package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The box a car's rigid body is in, in the model's frame (front -Z).
 *
 * @param middle how high the middle of the largest of its shapes is
 * @param waist how high the top of that one is, over which a car has its windows
 */
public record BodyBox(Vector3f min, Vector3f max, float middle, float waist) {

    /** Null while the car has no body. */
    @Nullable
    public static BodyBox of(Entity host) {
        RigidBodyComponent body = ESEntityRuntime.mover(host) instanceof VehicleMovementComponent car
                ? RigidBodyComponent.rootOf(car)
                : null;
        if (body == null || body.shapes().isEmpty()) {
            return null;
        }
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        float middle = 0;
        float waist = 0;
        float largest = 0;
        for (RigidBodyComponent.PlacedShape placed : body.shapes()) {
            Vector3f half = halfExtents(placed.shape());
            Vector3f at = placed.centre();
            min.min(new Vector3f(at).sub(half));
            max.max(new Vector3f(at).add(half));
            float volume = half.x * half.y * half.z;
            if (volume > largest) {
                largest = volume;
                middle = at.y;
                waist = at.y + half.y;
            }
        }
        return new BodyBox(min, max, middle, waist);
    }

    private static Vector3f halfExtents(EsShape shape) {
        return switch (shape.kind) {
            case BOX -> new Vector3f(shape.halfExtents);
            case CAPSULE -> new Vector3f(shape.radius, shape.radius + shape.halfHeight, shape.radius);
            default -> new Vector3f(shape.boundingRadius());
        };
    }
}
