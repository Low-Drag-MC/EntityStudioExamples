package com.lowdragmc.esexamples.vehicle.sim;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;

/**
 * Cars and worlds for the tests, and a loop that drives a car the way the game will: one input update per game tick,
 * then three physics steps, each integrating the body and then solving the hard stops.
 */
final class TestCars {

    static final double TICK = 0.05;
    static final double G = 9.81;
    /** Friction of an ordinary surface. */
    static final double GROUND_FRICTION = 0.7;
    /** How long the body the cars are weighed as is, metres: the sports car's. */
    static final double BODY_LENGTH = 4.4;

    private TestCars() {}

    /**
     * {@code sim}'s car weighed as a solid box its chassis's width and height and {@link #BODY_LENGTH} long, its origin
     * in the middle — where the game weighs it by its rigid body's colliders — with its settings over that.
     */
    static VehicleSimulation weighedAsABox(VehicleSimulation sim) {
        VehicleChassisSettings c = sim.config().chassis;
        double m = c.mass;
        double w = c.chassisWidth;
        double h = c.chassisHeight;
        double l = BODY_LENGTH;
        VehicleMassProperties box = new VehicleMassProperties(m, new Vector3d(), new Vector3d(
                m / 12.0 * (h * h + l * l), m / 12.0 * (w * w + l * l), m / 12.0 * (w * w + h * h)));
        sim.weigh(VehicleMassProperties.over(c, box, new Vector3d()));
        return sim;
    }

    /**
     * Settings are floats, so a value worked out from them agrees with the same arithmetic done by hand in doubles to
     * about 1e-7 of its size.
     */
    static void close(double expected, double actual) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, actual, 1e-6 * Math.max(1, Math.abs(expected)));
    }

    /**
     * The sports car of the vehicle template, in metres, newtons and seconds: 1500 kg, 750 N m, 7000 RPM, five
     * automatic gears, rear-wheel drive, a steering linkage, front tyres 0.39 m with grip 3, rear 0.40 m with grip 4.
     * What the template leaves to its assets is ours: the torque curve's shape, the wheel layout (1.6 m track, 2.7 m
     * wheelbase, centre of mass 0.2 m above the rear wheel centres) and the 4.4 m body length ({@link #weighedAsABox}).
     */
    static VehicleConfig sportsCar(SweepShape shape) {
        VehicleConfig c = new VehicleConfig();
        c.chassis.mass = 1500;
        c.chassis.chassisHeight = 1.44f;
        c.chassis.dragCoefficient = 0.31f;
        c.chassis.legacyWheelFrictionPosition = true;

        c.engine.torqueCurve = Curves.of(0, 300, 1000, 450, 3500, 750, 6000, 700, 7000, 600);
        c.engine.maxTorque = 750;
        c.engine.maxRPM = 7000;
        c.engine.engineIdleRPM = 900;
        c.engine.engineBrakeEffect = 0.2f;
        c.engine.engineRevUpMOI = 5;
        c.engine.engineRevDownRate = 600;

        c.transmission.automaticGears = true;
        c.transmission.finalRatio = 2.81f;
        c.transmission.changeUpRPM = 6000;
        c.transmission.changeDownRPM = 2000;
        c.transmission.gearChangeTime = 0.2f;
        c.transmission.transmissionEfficiency = 0.9f;
        c.transmission.forwardGearRatios.clear();
        c.transmission.forwardGearRatios.addAll(List.of(4.25f, 2.52f, 1.66f, 1.22f, 1.0f));
        c.transmission.reverseGearRatios.clear();
        c.transmission.reverseGearRatios.add(4.04f);

        c.steering.steeringType = SteeringType.ACKERMANN;
        c.steering.angleRatio = 0.7f;
        c.differential.differentialType = DifferentialType.REAR_WHEEL_DRIVE;

        c.wheels.add(front("front_left", 0.8f, shape));
        c.wheels.add(front("front_right", -0.8f, shape));
        c.wheels.add(rear("rear_left", 0.8f, shape));
        c.wheels.add(rear("rear_right", -0.8f, shape));
        return c;
    }

    private static WheelSetup front(String name, float x, SweepShape shape) {
        WheelSetup w = new WheelSetup();
        w.name = name;
        // 1 cm lower than the rear so the body sits level on the smaller front tyres
        w.restPosition.set(x, -0.21f, 1.35f);
        w.axleType = AxleType.FRONT;
        w.affectedBySteering = true;
        w.maxSteerAngle = 40;
        w.wheelRadius = 0.39f;
        w.frictionForceMultiplier = 3;
        w.maxBrakeTorque = 4500;
        w.maxHandBrakeTorque = 6000;
        w.sweepShape = shape;
        return w;
    }

    private static WheelSetup rear(String name, float x, SweepShape shape) {
        WheelSetup w = new WheelSetup();
        w.name = name;
        w.restPosition.set(x, -0.2f, -1.35f);
        w.axleType = AxleType.REAR;
        w.affectedByHandbrake = true;
        w.affectedByEngine = true;
        w.maxSteerAngle = 0;
        w.wheelRadius = 0.40f;
        w.frictionForceMultiplier = 4;
        w.slipThreshold = 1.0f;
        w.skidThreshold = 1.0f;
        w.maxHandBrakeTorque = 6000;
        w.sweepShape = shape;
        return w;
    }

    /** A flat floor with its top at y = 0. */
    static BlockBoxes floor(double friction) {
        return (minX, minY, minZ, maxX, maxY, maxZ, v) -> v.box(-1000, -1, -1000, 1000, 0, 1000, friction);
    }

    /** The floor plus extra boxes. */
    static BlockBoxes floorWith(double friction, double[]... boxes) {
        return (minX, minY, minZ, maxX, maxY, maxZ, v) -> {
            v.box(-1000, -1, -1000, 1000, 0, 1000, friction);
            for (double[] b : boxes) {
                v.box(b[0], b[1], b[2], b[3], b[4], b[5], friction);
            }
        };
    }

    /** Runs a car on a {@link RigidBody}. Holds the body still while the car sleeps. */
    static final class Driver {

        final VehicleSimulation sim;
        final VehicleState state;
        final RigidBody body;
        final BlockBoxes world;
        final Vector3d gravity = new Vector3d(0, -G, 0);
        final RawInputs raw = new RawInputs();
        final ControlInputs inputs = new ControlInputs();
        /** Called after every physics step. */
        Runnable afterStep = () -> {};
        int steps;

        Driver(VehicleConfig config, BlockBoxes world) {
            this.sim = weighedAsABox(new VehicleSimulation(config));
            this.state = sim.newState();
            this.body = new RigidBody(sim.massProperties());
            this.world = world;
        }

        void tick() {
            sim.updateInputs(state, raw, body.state, gravity, TICK, inputs);
            for (int i = 0; i < 3; i++) {
                ControlInputs stepInputs = new ControlInputs();
                stepInputs.copyFrom(inputs);
                if (i > 0) {
                    stepInputs.gearUp = false;
                    stepInputs.gearDown = false;
                }
                if (state.sleeping) {
                    body.state.linearVelocity.zero();
                    body.state.angularVelocity.zero();
                } else {
                    sim.step(state, stepInputs, body.state, world, gravity, VehicleSimulation.STEP, body);
                    body.integrate(gravity, VehicleSimulation.STEP);
                    sim.solveHardStops(state, body, VehicleSimulation.STEP);
                }
                steps++;
                afterStep.run();
            }
        }

        void run(double seconds) {
            int ticks = (int) Math.round(seconds / TICK);
            for (int i = 0; i < ticks; i++) {
                tick();
            }
        }

        double forwardSpeed() {
            return body.state.linearVelocity.dot(body.state.forward(new Vector3d()));
        }

        boolean allWheelsHit() {
            for (WheelState w : state.wheels) {
                if (!w.hit.blockingHit) {
                    return false;
                }
            }
            return true;
        }
    }

    /** A sink that keeps every force it is handed. */
    static final class RecordingSink implements ForceSink {

        final List<Vector3d[]> pointForces = new ArrayList<>();
        final List<Vector3d> forces = new ArrayList<>();
        final List<Vector3d> torques = new ArrayList<>();

        @Override
        public void addForceAtPoint(org.joml.Vector3dc force, org.joml.Vector3dc worldPoint) {
            pointForces.add(new Vector3d[] {new Vector3d(force), new Vector3d(worldPoint)});
        }

        @Override
        public void addForce(org.joml.Vector3dc force) {
            forces.add(new Vector3d(force));
        }

        @Override
        public void addTorque(org.joml.Vector3dc torque) {
            torques.add(new Vector3d(torque));
        }

        boolean empty() {
            return pointForces.isEmpty() && forces.isEmpty() && torques.isEmpty();
        }

        Vector3d total() {
            Vector3d sum = new Vector3d();
            pointForces.forEach(f -> sum.add(f[0]));
            forces.forEach(sum::add);
            return sum;
        }
    }
}
