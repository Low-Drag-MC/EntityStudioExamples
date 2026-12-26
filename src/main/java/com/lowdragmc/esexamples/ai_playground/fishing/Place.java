package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where a bottle lies: between the rules' places in it and places in the level. The bottle's origin is under the middle of
 * it, on the ground; the rules' x and z are its own, its neck towards −z.
 */
public record Place(Vec3 origin, Quaternionf turned) {

    /** How high the calm water is over the ground, and where along the bottle its middle is. */
    public static final float WATER = Bottle.RADIUS + Bottle.GLASS + 1.2f;
    public static final float MIDDLE = 26f;

    public static Place of(ESObject root) {
        Vec3 host = root.hostEntity() == null ? Vec3.ZERO : root.hostEntity().position();
        Matrix4f matrix = root.levelMatrix(new Matrix4f(), 1f, host.x, host.y, host.z);
        Vector3f off = matrix.getTranslation(new Vector3f());
        return new Place(host.add(off.x, off.y, off.z), matrix.getNormalizedRotation(new Quaternionf()));
    }

    /** From the prefab's origin to {@code at} of the rules, in the prefab's axes. */
    public static Vector3f local(Vector3f at) {
        return new Vector3f(at.x, at.y + WATER, at.z - MIDDLE);
    }

    public Vec3 level(float x, float y, float z) {
        Vector3f out = turned.transform(new Vector3f(x, y + WATER, z - MIDDLE));
        return origin.add(out.x, out.y, out.z);
    }

    public Vec3 level(Vector3f at) {
        return level(at.x, at.y, at.z);
    }

    public Vector3f rules(Vec3 level) {
        Vector3f in = new Quaternionf(turned).conjugate().transform(level.subtract(origin).toVector3f());
        return in.sub(0f, WATER, -MIDDLE);
    }

    /** A yaw of the rules, 0 along z and a quarter turn along x, as Minecraft counts them, degrees; and back. */
    public float yaw(float rules) {
        Vector3f way = turned.transform(new Vector3f((float) Math.sin(rules), 0f, (float) Math.cos(rules)));
        return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    public float rulesYaw(float degrees) {
        double yaw = Math.toRadians(degrees);
        Vector3f way = new Quaternionf(turned).conjugate().transform(new Vector3f((float) -Math.sin(yaw), 0f, (float) Math.cos(yaw)));
        return (float) Math.atan2(way.x, way.z);
    }

    /**
     * The turn, in the level, of a prefab that looks along −z when it is to look along {@code yaw} of the rules, its nose up
     * by {@code pitch} and its side of +x (of the rules, as it looks along z) down by {@code roll}.
     */
    public Quaternionf facing(float yaw, float pitch, float roll) {
        return new Quaternionf(turned).rotateY(yaw).rotateX(-pitch).rotateZ(-roll).rotateY((float) Math.PI);
    }

    /** The same place, as near as makes no difference. */
    boolean isLike(@Nullable Place other) {
        return other != null && origin.distanceToSqr(other.origin) < 1e-4 && Math.abs(turned.dot(other.turned)) > 0.99999f;
    }

    /** Whether {@code level} is within the glass. */
    public boolean isInside(Vec3 level, float more) {
        Vector3f at = rules(level);
        if (at.z < Bottle.NECK_FROM - more || at.z > Bottle.END + more) {
            return false;
        }
        float r = Bottle.radius(at.z) + more;
        return at.x * at.x + at.y * at.y < r * r;
    }
}
