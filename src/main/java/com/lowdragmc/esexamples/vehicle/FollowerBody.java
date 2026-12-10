package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.esexamples.vehicle.sim.VehicleChassisSettings;
import com.lowdragmc.minebox3d.mc.LevelBodies;
import com.lowdragmc.minebox3d.mc.LevelPhysics;
import com.lowdragmc.minebox3d.mc.entity.EntityShapes;
import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.BodyDef;
import com.lowdragmc.minebox3d.physics.BodyType;
import com.lowdragmc.minebox3d.physics.Geometry;
import com.lowdragmc.minebox3d.physics.Shape;
import com.lowdragmc.minebox3d.physics.ShapeDef;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionfc;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * A car moved without the physics, in the physics all the same: its body's box (the chassis's) as a kinematic body that
 * follows the car, so the rest of the world meets the car. A player walks into its side and stands on its roof, a
 * crate is pushed aside and a thrown one bounces off. Without it the car is nothing to the physics, an entity of ES's
 * colliding with nothing by default.
 *
 * <p>Kinematic: each tick it is sent where the car went, at the velocity that takes it there over the tick's steps, and
 * pushes what the physics moves out of its way, however heavy, as anything moved kinematically does. Made on the server
 * and synced to the clients near it. It never meets the car itself (the car's sweeps pass through it, and the car has
 * no proxy: {@link VehicleMovementComponent#isACar}), nor those riding the car: their proxies are moved without the
 * physics as it is, and two such bodies never meet.
 */
final class FollowerBody implements LevelPhysics.TickListener {

    static final String NAME = "es_examples:vehicle_follower";

    private static final float TICK_SECONDS = 1 / 20f;

    /** Further than this past where the car's velocity takes it in a tick, metres, and the car was put somewhere. */
    private static final double JUMP = 1.0;

    private final Entity car;
    private final LevelPhysics physics;
    private final Body body;

    @Nullable
    private Shape box;

    private final Vector3f shapedMin = new Vector3f(Float.NaN);
    private final Vector3f shapedMax = new Vector3f(Float.NaN);
    private boolean destroyed;

    /** Whether it was sent somewhere for this tick's steps. */
    private boolean followed;

    private FollowerBody(Entity car, LevelPhysics physics, Quaternionfc rotation) {
        this.car = car;
        this.physics = physics;
        body = physics.createBody(new BodyDef()
                .type(BodyType.KINEMATIC)
                .position(car.getX(), car.getY(), car.getZ())
                .rotation(rotation)
                // a sleeping kinematic body is left where it is by a move slower than its threshold: a creeping car
                .enableSleep(false)
                .name(NAME));
        body.setTag(EntityShapes.tagOf(car));
        LevelBodies.setIgnoredEntity(body, car);
        LevelBodies.setSynced(body, true);
        physics.addTickListener(this);
    }

    /**
     * Before the level's steps: not sent anywhere this tick (the car did not tick: loaded but out of the simulation
     * distance), it stays where it is, rather than go on at the velocity its last move gave it.
     */
    @Override
    public void beforeSteps(LevelPhysics physics) {
        if (!followed && body.isValid()) {
            body.setLinearVelocity(0, 0, 0);
            body.setAngularVelocity(0, 0, 0);
        }
        followed = false;
    }

    /** One for {@code car} in its level's physics, or null where there is none. */
    @Nullable
    static FollowerBody create(Entity car, Quaternionfc rotation) {
        LevelPhysics physics = LevelPhysics.of(car.level());
        return physics == null ? null : new FollowerBody(car, physics, rotation);
    }

    boolean isFor(Entity car) {
        return !destroyed
                && car == this.car
                && body.isValid()
                && LevelPhysics.existing(car.level()) == physics;
    }

    /** Sent where the car is now, turned by {@code rotation}, its box the chassis's as it stands. */
    void follow(VehicleChassisSettings chassis, Quaternionfc rotation, Vector3d velocity) {
        followed = true;
        reshapeIfChanged(chassis);
        Vector3d at = body.position(new Vector3d());
        double off = at.distance(car.getX(), car.getY(), car.getZ());
        if (off > velocity.length() * TICK_SECONDS + JUMP) {
            body.setTransform(car.getX(), car.getY(), car.getZ(), rotation, true);
            body.setLinearVelocity(0, 0, 0);
            body.setAngularVelocity(0, 0, 0);
            return;
        }
        body.setTargetTransform(car.getX(), car.getY(), car.getZ(), rotation, TICK_SECONDS);
    }

    private void reshapeIfChanged(VehicleChassisSettings chassis) {
        Vector3f min = chassis.collisionMin;
        Vector3f max = chassis.collisionMax;
        if (box != null && min.equals(shapedMin) && max.equals(shapedMax)) {
            return;
        }
        shapedMin.set(min);
        shapedMax.set(max);
        if (box != null) {
            box.destroy(false);
        }
        ShapeDef def = new ShapeDef();
        // the tags are asked of a pair only where one of its shapes asks the custom filter (Body.setIgnoredTag)
        def.enableCustomFiltering = true;
        box = body.createShape(def, boxOf(chassis));
    }

    void destroy() {
        if (destroyed) {
            return;
        }
        destroyed = true;
        physics.removeTickListener(this);
        if (body.isValid()) {
            body.destroy();
        }
    }

    Body body() {
        return body;
    }

    /** The box a chassis's collision corners make, in the body's frame. */
    static Geometry.Box boxOf(VehicleChassisSettings chassis) {
        Vector3f min = chassis.collisionMin;
        Vector3f max = chassis.collisionMax;
        float minX = Math.min(min.x, max.x);
        float minY = Math.min(min.y, max.y);
        float minZ = Math.min(min.z, max.z);
        float maxX = Math.max(min.x, max.x);
        float maxY = Math.max(min.y, max.y);
        float maxZ = Math.max(min.z, max.z);
        return Geometry.Box.of(
                Math.max((maxX - minX) / 2, 0.01f),
                Math.max((maxY - minY) / 2, 0.01f),
                Math.max((maxZ - minZ) / 2, 0.01f),
                (minX + maxX) / 2,
                (minY + maxY) / 2,
                (minZ + maxZ) / 2);
    }
}
