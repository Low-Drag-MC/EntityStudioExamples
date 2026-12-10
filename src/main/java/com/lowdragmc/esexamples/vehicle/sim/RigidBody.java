package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A free rigid body integrated with semi-implicit Euler: velocities from this step's forces first, then the pose from
 * the new velocities. Lets the car run without a physics engine (tests, a kinematic backend). Collects forces as a
 * {@link ForceSink} and takes the suspension's hard-stop pushes as a {@link HardStopSink}.
 *
 * <p>No gyroscopic term and no damping: the vehicle simulation brings its own drag and friction.
 */
public final class RigidBody implements ForceSink, HardStopSink {

    public final BodyState state = new BodyState();
    /** Principal moments about the body-local axes through the centre of mass, kg*m^2. */
    public final Vector3d inertia = new Vector3d(1, 1, 1);

    private final Vector3d force = new Vector3d();
    private final Vector3d torque = new Vector3d();

    public RigidBody() {}

    public RigidBody(VehicleMassProperties properties) {
        state.mass = properties.mass;
        state.centerOfMass.set(properties.centerOfMass);
        inertia.set(properties.inertia);
    }

    @Override
    public BodyState body() {
        return state;
    }

    @Override
    public void addForceAtPoint(Vector3dc f, Vector3dc worldPoint) {
        force.add(f);
        Vector3d arm = new Vector3d(worldPoint).sub(state.centerOfMassWorld(new Vector3d()));
        torque.add(arm.cross(f));
    }

    @Override
    public void addForce(Vector3dc f) {
        force.add(f);
    }

    @Override
    public void addTorque(Vector3dc t) {
        torque.add(t);
    }

    /** World-space inverse inertia: R I^-1 R^T. */
    public Matrix3d inverseInertiaWorld(Matrix3d dest) {
        Matrix3d r = new Matrix3d().rotation(state.rotation);
        Matrix3d inv = new Matrix3d().scaling(1.0 / inertia.x, 1.0 / inertia.y, 1.0 / inertia.z);
        return dest.set(r).mul(inv).mul(new Matrix3d(r).transpose());
    }

    /** World-space inertia: R I R^T. */
    public Matrix3d inertiaWorld(Matrix3d dest) {
        Matrix3d r = new Matrix3d().rotation(state.rotation);
        Matrix3d i = new Matrix3d().scaling(inertia.x, inertia.y, inertia.z);
        return dest.set(r).mul(i).mul(new Matrix3d(r).transpose());
    }

    /**
     * Advances the body by {@code dt} under the collected forces and gravity, then clears the forces.
     */
    public void integrate(Vector3dc gravity, double dt) {
        Vector3d com = state.centerOfMassWorld(new Vector3d());
        state.linearVelocity.fma(dt / state.mass, force).fma(dt, gravity);
        Vector3d alpha = inverseInertiaWorld(new Matrix3d()).transform(new Vector3d(torque));
        state.angularVelocity.fma(dt, alpha);
        com.fma(dt, state.linearVelocity);
        rotate(new Vector3d(state.angularVelocity).mul(dt));
        placeOrigin(com);
        force.zero();
        torque.zero();
    }

    @Override
    public void push(Vector3dc worldPoint, Vector3dc worldNormal, double depth) {
        Vector3d com = state.centerOfMassWorld(new Vector3d());
        Vector3d arm = new Vector3d(worldPoint).sub(com);
        Vector3d armCrossN = new Vector3d(arm).cross(worldNormal);
        Matrix3d invI = inverseInertiaWorld(new Matrix3d());
        Vector3d angular = invI.transform(new Vector3d(armCrossN));
        double w = 1.0 / state.mass + armCrossN.dot(angular);
        if (w <= 0) {
            return;
        }
        double lambda = depth / w;
        com.fma(lambda / state.mass, worldNormal);
        rotate(new Vector3d(angular).mul(lambda));
        placeOrigin(com);

        // the same point again, now on the moved body
        invI = inverseInertiaWorld(new Matrix3d());
        arm.set(worldPoint).sub(com);
        armCrossN.set(arm).cross(worldNormal);
        angular = invI.transform(new Vector3d(armCrossN));
        w = 1.0 / state.mass + armCrossN.dot(angular);
        Vector3d pointVelocity = new Vector3d(state.angularVelocity).cross(arm).add(state.linearVelocity);
        double approaching = pointVelocity.dot(worldNormal);
        if (approaching < 0 && w > 0) {
            double impulse = -approaching / w;
            state.linearVelocity.fma(impulse / state.mass, worldNormal);
            state.angularVelocity.fma(impulse, angular);
        }
    }

    private void rotate(Vector3d rotationVector) {
        double angle = rotationVector.length();
        if (angle > 0) {
            Quaterniond dq = new Quaterniond().fromAxisAngleRad(rotationVector.div(angle), angle);
            state.rotation.premul(dq);
        }
        state.rotation.normalize();
    }

    private void placeOrigin(Vector3d comWorld) {
        Vector3d offset = state.rotation.transform(new Vector3d(state.centerOfMass));
        state.position.set(comWorld).sub(offset);
    }
}
