package com.lowdragmc.esexamples.ai_playground.claw;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where an arcade stands: between places in it, which are counted from the ground under the machine's middle with the
 * player at +z, and places in the level. The entity looks the same way as the machine, along its own -z.
 */
public record Place(Vec3 origin, Quaternionf turned) {

    public static Place of(PrefabInstance arcade) {
        Vec3 origin = arcade.levelOrigin(1f);
        Matrix4f matrix = arcade.hostToWorld(new Matrix4f(), 1f, origin.x, origin.y, origin.z);
        return new Place(origin, matrix.getNormalizedRotation(new Quaternionf()).rotateY((float) Math.PI));
    }

    public Vec3 world(Vector3f local) {
        Vector3f out = turned.transform(new Vector3f(local));
        return origin.add(out.x, out.y, out.z);
    }

    public Vector3f local(Vec3 world) {
        return new Quaternionf(turned).conjugate().transform(world.subtract(origin).toVector3f());
    }

    /** What faces {@code yaw} in the arcade, in radians: 0 faces the player, along +z. */
    public Quaternionf facing(float yaw) {
        return new Quaternionf(turned).rotateY(yaw);
    }

    /** A turn in the arcade as one of the level. */
    public Quaternionf world(Quaternionf local) {
        return new Quaternionf(turned).mul(local);
    }
}
