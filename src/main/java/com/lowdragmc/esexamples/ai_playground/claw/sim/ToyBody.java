package com.lowdragmc.esexamples.ai_playground.claw.sim;

import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.BodyDef;
import com.lowdragmc.minebox3d.physics.BodyType;
import com.lowdragmc.minebox3d.physics.Geometry;
import com.lowdragmc.minebox3d.physics.PhysicsWorld;
import com.lowdragmc.minebox3d.physics.RevoluteJointDef;
import com.lowdragmc.minebox3d.physics.Shape;
import com.lowdragmc.minebox3d.physics.ShapeDef;
import com.lowdragmc.minebox3d.physics.SphericalJointDef;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * One toy in a world of physics that is {@code scale} times as large as the game's: a body per part, held together by
 * joints that spring back to how the toy was sewn. Places given and returned are blocks.
 */
public final class ToyBody {
    private static final Vector3fc FORWARD = new Vector3f(0f, 0f, 1f);
    private static final int ROUND = 12;
    /** Less than this in two seconds is no movement, blocks. */
    private static final double CALM = 0.004;
    private static final int RING_RODS = 8;
    private static final long BITS = 1L;

    public final int id;
    public final ToyKind kind;
    private final float scale;
    private final Body[] bodies;
    private final List<Shape> shapes = new ArrayList<>();
    private final float[] frictions;
    private final Vector3d[] lastAt;

    /**
     * @param id also the group that keeps its parts from pushing each other
     * @param at where its feet are
     */
    public ToyBody(PhysicsWorld world, int id, ToyKind kind, float scale, Vector3d at, Quaternionfc turned) {
        this.id = id;
        this.kind = kind;
        this.scale = scale;
        bodies = new Body[kind.parts().size()];
        lastAt = new Vector3d[bodies.length];
        Arrays.setAll(lastAt, i -> new Vector3d());
        List<Float> slip = new ArrayList<>();
        for (int i = 0; i < bodies.length; i++) {
            ToyKind.Part part = kind.parts().get(i);
            Vector3f place = turned.transform(new Vector3f(part.at()));
            BodyDef def = new BodyDef().type(BodyType.DYNAMIC)
                    .position((at.x + place.x) * scale, (at.y + place.y) * scale, (at.z + place.z) * scale)
                    .rotation(turned).damping(0.15f, 1.2f);
            def.sleepThreshold = 0.1f * scale;
            bodies[i] = world.createBody(def);
            addForms(part, slip);
            if (part.to() >= 0) {
                hang(world, part, bodies[part.to()], bodies[i], at, turned);
            }
        }
        frictions = new float[slip.size()];
        for (int i = 0; i < frictions.length; i++) {
            frictions[i] = slip.get(i);
        }
    }

    private void addForms(ToyKind.Part part, List<Float> slip) {
        Body body = bodies[kind.parts().indexOf(part)];
        int first = shapes.size();
        for (ToyKind.Form form : part.forms()) {
            ShapeDef def = new ShapeDef().density(form.heavy()).friction(part.friction())
                    .restitution(kind.hard() ? 0.15f : 0.02f).filter(BITS, ~0L, -id);
            def.baseMaterial.rollingResistance = kind.hard() ? 0.02f : 0.12f;
            for (Geometry geometry : geometries(form, part.at())) {
                shapes.add(body.createShape(def, geometry));
                slip.add(part.friction());
            }
        }
        // the table says what a part weighs, its shapes only how that is spread
        float times = part.mass() / body.mass();
        for (int i = first; i < shapes.size(); i++) {
            shapes.get(i).setDensity(shapes.get(i).density() * times, i == shapes.size() - 1);
        }
    }

    private void hang(PhysicsWorld world, ToyKind.Part part, Body parent, Body child, Vector3d at, Quaternionfc turned) {
        Vector3f joint = turned.transform(new Vector3f(part.joint()));
        double x = (at.x + joint.x) * scale;
        double y = (at.y + joint.y) * scale;
        double z = (at.z + joint.z) * scale;
        if (part.hinge() != null) {
            Quaternionf frame = new Quaternionf(turned).mul(new Quaternionf().rotationTo(FORWARD, part.hinge()));
            world.createJoint(new RevoluteJointDef().bodies(parent, child).worldFrame(x, y, z, frame)
                    .motor(0.02f * part.mass() * scale * scale, 0f));
            return;
        }
        // the cone is about the frame's z: along the part, away from where it hangs
        Vector3f along = new Vector3f(part.at()).sub(part.joint());
        if (along.lengthSquared() < 1e-8f) {
            along.set(0f, 1f, 0f);
        }
        Quaternionf frame = new Quaternionf(turned).mul(new Quaternionf().rotationTo(FORWARD, along.normalize()));
        float twist = (float) Math.toRadians(part.twist());
        SphericalJointDef def = new SphericalJointDef().bodies(parent, child).worldFrame(x, y, z, frame)
                .coneLimit((float) Math.toRadians(part.cone())).twistLimits(-twist, twist)
                .spring(part.hertz(), part.damping(), new Quaternionf());
        world.createJoint(def);
    }

    private List<Geometry> geometries(ToyKind.Form form, Vector3fc middle) {
        return switch (form) {
            case ToyKind.Form.Ball ball -> {
                Vector3f at = local(ball.at(), middle);
                yield List.of(new Geometry.Sphere(at.x, at.y, at.z, ball.radius() * scale));
            }
            case ToyKind.Form.Rod rod -> {
                Vector3f from = local(rod.from(), middle);
                Vector3f to = local(rod.to(), middle);
                yield List.of(new Geometry.Capsule(from.x, from.y, from.z, to.x, to.y, to.z, rod.radius() * scale));
            }
            case ToyKind.Form.Box box -> {
                Vector3f at = local(box.at(), middle);
                yield List.of(Geometry.Box.of(box.half().x() * scale, box.half().y() * scale, box.half().z() * scale,
                        at.x, at.y, at.z));
            }
            case ToyKind.Form.Disc disc -> List.of(disc(local(disc.at(), middle), disc));
            case ToyKind.Form.Ring ring -> ring(local(ring.at(), middle), ring);
        };
    }

    private Vector3f local(Vector3fc place, Vector3fc middle) {
        return new Vector3f(place).sub(middle).mul(scale);
    }

    private Geometry disc(Vector3f at, ToyKind.Form.Disc disc) {
        Quaternionf turned = new Quaternionf().rotationTo(FORWARD, disc.axis());
        float[] points = new float[ROUND * 6];
        Vector3f point = new Vector3f();
        for (int i = 0; i < ROUND * 2; i++) {
            double angle = Math.PI * 2 * (i % ROUND) / ROUND;
            point.set((float) Math.cos(angle) * disc.radius(), (float) Math.sin(angle) * disc.radius(),
                    i < ROUND ? disc.half() : -disc.half());
            turned.transform(point).mul(scale).add(at);
            points[i * 3] = point.x;
            points[i * 3 + 1] = point.y;
            points[i * 3 + 2] = point.z;
        }
        return new Geometry.Hull(points);
    }

    private List<Geometry> ring(Vector3f at, ToyKind.Form.Ring ring) {
        Quaternionf turned = new Quaternionf().rotationTo(FORWARD, ring.axis());
        List<Geometry> rods = new ArrayList<>();
        for (int i = 0; i < RING_RODS; i++) {
            Vector3f from = onRing(turned, ring, i).add(at);
            Vector3f to = onRing(turned, ring, i + 1).add(at);
            rods.add(new Geometry.Capsule(from.x, from.y, from.z, to.x, to.y, to.z, ring.thick() * scale));
        }
        return rods;
    }

    private Vector3f onRing(Quaternionf turned, ToyKind.Form.Ring ring, int step) {
        double angle = Math.PI * 2 * step / RING_RODS;
        return turned.transform(new Vector3f((float) Math.cos(angle), (float) Math.sin(angle), 0f)
                .mul(ring.radius() * scale));
    }

    public int parts() {
        return bodies.length;
    }

    public Body body(int part) {
        return bodies[part];
    }

    public Body trunk() {
        return bodies[0];
    }

    /** Where a part's middle is, blocks. */
    public Vector3d position(int part, Vector3d out) {
        return bodies[part].position(out).div(scale);
    }

    public Quaternionf rotation(int part, Quaternionf out) {
        return bodies[part].rotation(out);
    }

    /** Where a place of the toy at rest is now, as part of its trunk. */
    public Vector3d onTrunk(Vector3fc place, Vector3d out) {
        Vector3f local = kind.fromTrunk(place).mul(scale);
        return trunk().toWorld(local.x, local.y, local.z, out).div(scale);
    }

    public boolean isAwake() {
        // its joints keep a toy's parts in one island, which falls asleep as one
        return bodies[0].isAwake();
    }

    public void wake() {
        bodies[0].setAwake(true);
    }

    public void sleep() {
        bodies[0].setAwake(false);
    }

    /** Whether no part has gone anywhere since this was last asked. */
    public boolean hasRested() {
        boolean rested = true;
        Vector3d at = new Vector3d();
        for (int i = 0; i < bodies.length; i++) {
            rested &= bodies[i].position(at).distance(lastAt[i]) < CALM * scale;
            lastAt[i].set(at);
        }
        return rested;
    }

    /** All surfaces times as rough as they are made: 1 dry, less for a wet night. */
    public void setGripOfAll(float times) {
        for (int i = 0; i < frictions.length; i++) {
            shapes.get(i).setFriction(frictions[i] * times);
        }
    }

    /** The same acceleration for every part, blocks/s², for the next step. */
    public void accelerate(float x, float y, float z) {
        for (int i = 0; i < bodies.length; i++) {
            accelerate(i, x, y, z);
        }
    }

    public void accelerate(int part, float x, float y, float z) {
        float force = bodies[part].mass() * scale;
        bodies[part].applyForceToCenter(x * force, y * force, z * force);
    }

    /** Whether its limbs give way at walls and floor, so that its trunk alone has to go through an opening. */
    public void folds(boolean on) {
        for (Shape shape : shapes) {
            if (shape.body() != bodies[0]) {
                shape.setFilter(BITS, on ? ~Cabinet.WALLS : ~0L, -id, true);
            }
        }
    }

    /** From here on its trunk is led by hand ({@link Body#setTargetTransform}), and only the rest of it dangles. */
    public void leadTrunk() {
        trunk().setType(BodyType.KINEMATIC);
    }

    /** Puts it somewhere else, as it was sewn and at rest. */
    public void place(Vector3d at, Quaternionfc turned) {
        for (int i = 0; i < bodies.length; i++) {
            Vector3f place = turned.transform(new Vector3f(kind.parts().get(i).at()));
            bodies[i].setTransform((at.x + place.x) * scale, (at.y + place.y) * scale, (at.z + place.z) * scale, turned);
            bodies[i].setLinearVelocity(0f, 0f, 0f);
            bodies[i].setAngularVelocity(0f, 0f, 0f);
        }
    }

    public void destroy() {
        for (Body body : bodies) {
            body.destroy();
        }
    }
}
