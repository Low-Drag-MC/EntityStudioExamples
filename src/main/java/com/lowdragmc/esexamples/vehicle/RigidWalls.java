package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.sweep.ObstacleSource;
import com.lowdragmc.entitystudio.core.movement.sweep.OrientedBox;
import com.lowdragmc.entitystudio.core.movement.sweep.SweepHit;
import com.lowdragmc.minebox3d.mc.entity.EntityCollisions;
import com.lowdragmc.minebox3d.mc.sync.SyncedBodies;
import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.BodyType;
import com.lowdragmc.minebox3d.physics.BoxSweep;
import com.lowdragmc.minebox3d.physics.Shape;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The rigid bodies in a kinematic car's way: those that do not move by themselves (static and kinematic ones), which
 * stop it as blocks do. A body the physics moves is not in its way: the car's own rigid body, following it without
 * simulating, pushes it aside, as anything moved kinematically pushes what the physics moves, however heavy.
 *
 * <p>Told apart on a client too, where what the server simulates is a copy that follows it: the driver's client must
 * stop where the server stops.
 *
 * <p>One per thread, set up for each tick's sweeps ({@link #at}).
 */
final class RigidWalls implements ObstacleSource {

    private static final ThreadLocal<RigidWalls> PER_THREAD = ThreadLocal.withInitial(RigidWalls::new);

    /**
     * How many times one sweep looks again past a body the physics moves. Only the last one met is passed over: with
     * two such bodies in the way the looks go back and forth between them, and what stands behind both is taken as not
     * there.
     */
    private static final int PASSES = 4;

    /** What MineBox3D is given for a box with no extent along an axis, metres. */
    private static final float MINIMUM_HALF = 1.0e-4f;

    @Nullable
    private Level level;

    @Nullable
    private Entity car;

    private double x0;
    private double y0;
    private double z0;
    private final BoxSweep sweep = new BoxSweep();
    private final Matrix3d axes = new Matrix3d();
    private final Quaternionf rotation = new Quaternionf();
    private final Vector3f normal = new Vector3f();

    private RigidWalls() {}

    /** This thread's, for {@code car}'s sweeps in {@code level} measured from {@code (x0, y0, z0)}. */
    static RigidWalls at(Level level, double x0, double y0, double z0, Entity car) {
        RigidWalls walls = PER_THREAD.get();
        walls.level = level;
        walls.car = car;
        walls.x0 = x0;
        walls.y0 = y0;
        walls.z0 = z0;
        return walls;
    }

    /** Done with this thread's: it holds no level past the tick. */
    static void release() {
        RigidWalls walls = PER_THREAD.get();
        walls.level = null;
        walls.car = null;
    }

    @Override
    public boolean sweep(OrientedBox box, double dx, double dy, double dz, boolean ignoreExits, SweepHit out) {
        if (level == null || !Double.isFinite(dx + dy + dz)) {
            return false;
        }
        double[] a = box.axes;
        axes.set(a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8]);
        rotation.setFromNormalized(axes);
        Body passed = null;
        for (int pass = 0; pass < PASSES; pass++) {
            // the car's own body never meets the car (LevelBodies.setIgnoredEntity), so it is passed through
            if (!EntityCollisions.sweepBox(
                    level,
                    x0 + box.x,
                    y0 + box.y,
                    z0 + box.z,
                    rotation,
                    extent(box.e0),
                    extent(box.e1),
                    extent(box.e2),
                    (float) dx,
                    (float) dy,
                    (float) dz,
                    ignoreExits,
                    passed,
                    car,
                    sweep)) {
                return false;
            }
            Shape shape = sweep.shape();
            Body body = shape == null ? null : shape.body();
            if (body == null || !movedByThePhysics(body)) {
                sweep.normal(normal);
                out.time = sweep.fraction();
                out.nx = normal.x;
                out.ny = normal.y;
                out.nz = normal.z;
                out.startPenetrating = sweep.startPenetrating();
                out.depth = sweep.depth();
                out.exactNormal = true;
                out.canStepUpOn = false;
                return true;
            }
            passed = body;
        }
        return false;
    }

    /** Whether the physics moves {@code body}: here, or on the server, where this is a copy that follows it. */
    static boolean movedByThePhysics(Body body) {
        return SyncedBodies.isReplica(body) ? SyncedBodies.isDynamicOnServer(body) : body.type() == BodyType.DYNAMIC;
    }

    private static float extent(double half) {
        return Math.max((float) half, MINIMUM_HALF);
    }
}
