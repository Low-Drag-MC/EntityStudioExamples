package com.lowdragmc.esexamples.ai_playground.band;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where a stage stands in the level, and what is where on it. Places on the stage are told from the middle of its front
 * edge: x to the left of who looks at it, y up, and -z towards them ({@link StageRoom#at} tells them the other way round).
 */
public record Place(Vec3 origin, Quaternionf turned) {

    public static Place of(PrefabInstance stage) {
        Vec3 origin = stage.levelOrigin(1f);
        Matrix4f matrix = stage.hostToWorld(new Matrix4f(), 1f, origin.x, origin.y, origin.z);
        return new Place(origin, matrix.getNormalizedRotation(new Quaternionf()));
    }

    /** Whether {@code other} is where this is, as far as one can see. */
    public boolean isLike(@Nullable Place other) {
        return other != null && origin.distanceToSqr(other.origin) < 1e-4 && Math.abs(turned.dot(other.turned)) > 0.99999f;
    }

    public Vec3 world(Vector3f local) {
        Vector3f out = turned.transform(new Vector3f(local));
        return origin.add(out.x, out.y, out.z);
    }

    public Vector3f local(Vec3 world) {
        return new Quaternionf(turned).conjugate().transform(world.subtract(origin).toVector3f());
    }

    /** {@code turn} of something on the stage, in the level. */
    public Quaternionf turned(Quaternionf turn) {
        return new Quaternionf(turned).mul(turn);
    }

    /** How far it is turned about the upright, in radians. */
    public float yaw() {
        Vector3f ahead = turned.transform(new Vector3f(0f, 0f, 1f));
        return (float) Math.atan2(ahead.x, ahead.z);
    }

    /** What looks from {@code from} to {@code to}, both on the stage: an object looks along its -z. */
    public static Quaternionf looking(Vector3f from, Vector3f to) {
        Vector3f way = new Vector3f(to).sub(from);
        return new Quaternionf().rotationYXZ(
                (float) Math.atan2(-way.x, -way.z), (float) Math.atan2(way.y, Math.hypot(way.x, way.z)), 0f);
    }
}
