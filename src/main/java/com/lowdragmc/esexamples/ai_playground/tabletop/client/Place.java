package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Where a board stands: between places of the rules, with a height over the floor, and places in the level. */
record Place(Vec3 origin, Quaternionf turned) {

    static Place of(PrefabInstance board) {
        Vec3 origin = board.levelOrigin(1f);
        Matrix4f matrix = board.hostToWorld(new Matrix4f(), 1f, origin.x, origin.y, origin.z);
        return new Place(origin, matrix.getNormalizedRotation(new Quaternionf()));
    }

    /** What is at {@code local}, from the middle of the board's foot. */
    Vec3 level(Vector3f local) {
        Vector3f out = turned.transform(new Vector3f(local));
        return origin.add(out.x, out.y, out.z);
    }

    Vec3 at(float x, float z, float high) {
        return level(FloorPlan.at(x, z, high));
    }

    Vector3f local(Vec3 level) {
        return new Quaternionf(turned).conjugate().transform(level.subtract(origin).toVector3f());
    }

    /** Turned about the vertical on the board: 0 looks along its -z. */
    Quaternionf facing(float yaw) {
        return new Quaternionf(turned).rotateY(yaw);
    }

    /** Of a model that looks along -z, as all imported ones do: its front to who stands before the board. */
    Quaternionf front() {
        return facing((float) Math.PI);
    }

    /**
     * A line through the level on the board: where it comes from and where it goes, in the rules' x and z with the height
     * over the floor as y.
     */
    record Ray(Vector3f from, Vector3f way) {

        /** Where it comes down to {@code high} over the floor, or null. */
        @Nullable
        Vector3f floor(float high) {
            float t = (high - from.y) / way.y;
            return way.y > -1e-4f || t < 0 ? null : along(t);
        }

        Vector3f along(float t) {
            return new Vector3f(from).fma(t, way);
        }

        /** How far along it goes into an upright box, or infinity. */
        float into(float x0, float z0, float x1, float z1, float high) {
            float in = 0f;
            float out = Float.MAX_VALUE;
            float[] low = {x0, 0f, z0};
            float[] top = {x1, high, z1};
            for (int i = 0; i < 3; i++) {
                float a = (low[i] - from.get(i)) / way.get(i);
                float b = (top[i] - from.get(i)) / way.get(i);
                in = Math.max(in, Math.min(a, b));
                out = Math.min(out, Math.max(a, b));
            }
            return in <= out ? in : Float.POSITIVE_INFINITY;
        }
    }

    Ray ray(Vec3 from, Vec3 to) {
        Vector3f a = rules(from);
        return new Ray(a, rules(to).sub(a).normalize());
    }

    /** The rules' x and z of a place in the level, and as y how high it is over the floor. */
    Vector3f rules(Vec3 level) {
        Vector3f local = local(level);
        return new Vector3f(FloorPlan.ruleX(local.x), local.y - FloorPlan.TOP, FloorPlan.ruleZ(local.z));
    }

    /** {@code yaw} brought nearer to {@code to} the shorter way round, by at most {@code most}. */
    static float turn(float yaw, float to, float most) {
        float left = (float) Math.IEEEremainder(to - yaw, 2 * Math.PI);
        return yaw + Math.clamp(left, -most, most);
    }
}
