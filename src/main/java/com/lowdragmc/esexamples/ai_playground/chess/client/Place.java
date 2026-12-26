package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Where a board stands: between places on it, from its middle, and places in the level. */
record Place(Vec3 origin, Quaternionf turned) {

    static Place of(PrefabInstance board) {
        Vec3 origin = board.levelOrigin(1f);
        Matrix4f matrix = board.hostToWorld(new Matrix4f(), 1f, origin.x, origin.y, origin.z);
        return new Place(origin, matrix.getNormalizedRotation(new Quaternionf()));
    }

    Vec3 world(Vector3f local) {
        Vector3f out = turned.transform(new Vector3f(local));
        return origin.add(out.x, out.y, out.z);
    }

    Vec3 world(float x, float y, float z) {
        return world(new Vector3f(x, y, z));
    }

    Vector3f local(Vec3 world) {
        Vector3f from = world.subtract(origin).toVector3f();
        return new Quaternionf(turned).conjugate().transform(from);
    }

    /** The same place, as near as makes no difference. */
    boolean isLike(@Nullable Place other) {
        return other != null && origin.distanceToSqr(other.origin) < 1e-4 && Math.abs(turned.dot(other.turned)) > 0.99999f;
    }

    /** What faces {@code yaw} on the board, in radians: 0 looks from White to Black, along -z. */
    Quaternionf facing(float yaw) {
        return new Quaternionf(turned).rotateY(yaw);
    }

    /** The yaw that looks from {@code from} to {@code to}. */
    static float yaw(Vector3f from, Vector3f to) {
        return (float) Math.atan2(from.x - to.x, from.z - to.z);
    }

    /** {@code yaw} brought nearer to {@code to} the shorter way round, by at most {@code most}. */
    static float turn(float yaw, float to, float most) {
        float left = (float) Math.IEEEremainder(to - yaw, 2 * Math.PI);
        return yaw + Math.clamp(left, -most, most);
    }
}
