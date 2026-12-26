package com.lowdragmc.esexamples.ai_playground.shop;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where a shop stands: between places in it, from its floor's middle with the door towards +z, and places in the level. The
 * entity looks out of its door, along its own -z.
 */
public record Place(Vec3 origin, Quaternionf turned) {

    public static Place of(PrefabInstance shop) {
        Vec3 origin = shop.levelOrigin(1f);
        Matrix4f matrix = shop.hostToWorld(new Matrix4f(), 1f, origin.x, origin.y, origin.z);
        return new Place(origin, matrix.getNormalizedRotation(new Quaternionf()).rotateY((float) Math.PI));
    }

    public Vec3 world(Vector3f local) {
        Vector3f out = turned.transform(new Vector3f(local));
        return origin.add(out.x, out.y, out.z);
    }

    public Vector3f local(Vec3 world) {
        return new Quaternionf(turned).conjugate().transform(world.subtract(origin).toVector3f());
    }

    /** What faces {@code yaw} in the shop, in radians: 0 looks from the door to the counter, along -z. */
    public Quaternionf facing(float yaw) {
        return new Quaternionf(turned).rotateY(yaw);
    }

    /** That as Minecraft counts it, in degrees. */
    public float degrees(float yaw) {
        Vector3f way = turned.transform(way(yaw));
        return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    /** Where {@code yaw} looks. */
    public static Vector3f way(float yaw) {
        return new Vector3f(-(float) Math.sin(yaw), 0f, -(float) Math.cos(yaw));
    }

    /** The yaw that looks from {@code from} to {@code to}. */
    public static float yaw(Vector3f from, Vector3f to) {
        return (float) Math.atan2(from.x - to.x, from.z - to.z);
    }

    /** {@code yaw} brought nearer to {@code to} the shorter way round, by at most {@code most}. */
    public static float turn(float yaw, float to, float most) {
        float left = (float) Math.IEEEremainder(to - yaw, 2 * Math.PI);
        return yaw + Math.clamp(left, -most, most);
    }
}
