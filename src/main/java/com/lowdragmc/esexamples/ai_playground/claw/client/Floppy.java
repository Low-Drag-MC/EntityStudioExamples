package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.esexamples.ai_playground.claw.sim.Rail;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyBody;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.BodyDef;
import com.lowdragmc.minebox3d.physics.BodyType;
import com.lowdragmc.minebox3d.physics.Geometry;
import com.lowdragmc.minebox3d.physics.PhysicsWorld;
import com.lowdragmc.minebox3d.physics.ShapeDef;
import com.lowdragmc.minebox3d.physics.WorldDef;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * A toy out of the machine as one client shows it: its trunk is led, by the entity or by a dance, and its limbs dangle from
 * it by the same physics as in the machine. Nobody else has to know how.
 */
final class Floppy implements AutoCloseable {

    /** Ten times as large, as in the machine. */
    private static final float SCALE = 10f;
    private static final int STEPS = 3;
    private static final float GRAVITY = 16f;
    /** Further than this in a tick it is not moved but put. */
    private static final double JUMPS = 2;
    private static final Quaternionf STRAIGHT = new Quaternionf();

    private final PhysicsWorld world;
    private final ToyBody toy;
    private final Body ground;
    private final ToyPose was;
    private final ToyPose now;
    private final ToyPose shown;
    private final Vector3d lastAt = new Vector3d();
    private final Quaternionf lastTurned = new Quaternionf();
    private boolean started;

    Floppy(ToyKind kind) {
        WorldDef def = new WorldDef().gravity(0f, -GRAVITY * SCALE, 0f);
        def.contactSpeed = 3f;
        world = PhysicsWorld.create(def);
        toy = new ToyBody(world, 2, kind, SCALE, new Vector3d(), STRAIGHT);
        toy.leadTrunk();
        ground = world.createBody(new BodyDef().type(BodyType.KINEMATIC));
        ground.createShape(new ShapeDef().friction(0.6f), Geometry.Box.of(4 * SCALE, 0.5f * SCALE, 4 * SCALE, 0, -0.5f * SCALE, 0));
        was = new ToyPose(kind);
        now = new ToyPose(kind);
        shown = new ToyPose(kind);
    }

    /**
     * A tick on.
     *
     * @param at where the trunk's middle is to be, from a zero that never changes
     * @param floor how high the ground is under it
     */
    void tick(Vector3d at, Quaternionf turned, double floor) {
        if (!started || at.distance(lastAt) > JUMPS) {
            Vector3f middle = turned.transform(new Vector3f(toy.kind.trunk().at()));
            toy.place(new Vector3d(at).sub(middle.x, middle.y, middle.z), turned);
            lastAt.set(at);
            lastTurned.set(turned);
        }
        ground.setTransform(at.x * SCALE, floor * SCALE, at.z * SCALE, STRAIGHT);
        float seconds = Rail.TICK / STEPS;
        for (int i = 1; i <= STEPS; i++) {
            Vector3d to = new Vector3d(lastAt).lerp(at, i / (double) STEPS).mul(SCALE);
            Quaternionf by = new Quaternionf(lastTurned).slerp(turned, i / (float) STEPS);
            toy.trunk().setTargetTransform(to.x, to.y, to.z, by, seconds);
            world.step(seconds, 4);
        }
        lastAt.set(at);
        lastTurned.set(turned);
        was.set(now);
        now.set(toy);
        if (!started) {
            was.set(now);
            started = true;
        }
    }

    boolean isStarted() {
        return started;
    }

    /** How it is between the last tick and this one. */
    ToyPose pose(float partialTicks) {
        return shown.between(was, now, partialTicks);
    }

    @Override
    public void close() {
        world.close();
    }
}
