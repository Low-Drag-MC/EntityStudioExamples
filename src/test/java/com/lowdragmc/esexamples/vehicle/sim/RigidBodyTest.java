package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The semi-implicit Euler body and its hard-stop push. */
class RigidBodyTest {

    private static final double DT = 1.0 / 60.0;

    private static RigidBody box(double mass, double ix, double iy, double iz) {
        RigidBody b = new RigidBody();
        b.state.mass = mass;
        b.inertia.set(ix, iy, iz);
        return b;
    }

    @Test
    void freeFallIsSemiImplicit() {
        RigidBody b = box(2, 1, 1, 1);
        Vector3d g = new Vector3d(0, -9.81, 0);
        for (int i = 0; i < 60; i++) {
            b.integrate(g, DT);
        }
        // v_n = -g n dt; each step moves by the new velocity: y_n = -g dt^2 n (n + 1) / 2
        assertEquals(-9.81, b.state.linearVelocity.y, 1e-9);
        assertEquals(-9.81 * DT * DT * 60 * 61 / 2, b.state.position.y, 1e-9);
    }

    @Test
    void offCentreForceSpinsAboutTheCentreOfMass() {
        RigidBody b = box(4, 2, 3, 4);
        b.state.centerOfMass.set(0, 0.5, 0);
        b.addForceAtPoint(new Vector3d(0, 10, 0), new Vector3d(1, 0.5, 0));
        b.integrate(new Vector3d(), DT);
        assertEquals(10.0 / 4 * DT, b.state.linearVelocity.y, 1e-12);
        // torque (1, 0, 0) x (0, 10, 0) = (0, 0, 10) about z, inertia 4
        assertEquals(10.0 / 4 * DT, b.state.angularVelocity.z, 1e-12);
        assertEquals(0, b.state.angularVelocity.x, 1e-12);
    }

    @Test
    void inertiaFollowsTheBodysOrientation() {
        RigidBody b = box(1, 2, 3, 4);
        // turned 90 degrees about y: the body's x axis now points along world -z
        b.state.rotation.rotationY(Math.PI / 2);
        b.addTorque(new Vector3d(0, 0, 10));
        b.integrate(new Vector3d(), DT);
        // world z is the body's -x axis, inertia 2
        assertEquals(10.0 / 2 * DT, b.state.angularVelocity.z, 1e-12);
    }

    @Test
    void constantSpinComposesExactlyAndStaysUnit() {
        RigidBody b = box(1, 1, 1, 1);
        b.state.angularVelocity.set(1, 2, 3);
        for (int i = 0; i < 1000; i++) {
            b.integrate(new Vector3d(), DT);
        }
        assertEquals(1, b.state.rotation.lengthSquared(), 1e-12);
        Vector3d axis = new Vector3d(1, 2, 3).normalize();
        Quaterniond expected = new Quaterniond().fromAxisAngleRad(axis, Math.sqrt(14) * 1000 * DT);
        Vector3d probe = new Vector3d(0.3, -0.7, 0.2);
        Vector3d got = b.state.rotation.transform(new Vector3d(probe));
        Vector3d want = expected.transform(new Vector3d(probe));
        assertTrue(got.distance(want) < 1e-9, got + " vs " + want);
    }

    @Test
    void pushAtTheCentreOfMassMovesItAndStopsItsApproach() {
        RigidBody b = box(5, 1, 1, 1);
        b.state.linearVelocity.set(1, -2, 0);
        b.push(new Vector3d(0, 0, 0), new Vector3d(0, 1, 0), 0.01);
        assertEquals(0.01, b.state.position.y, 1e-12);
        assertEquals(0, b.state.linearVelocity.y, 1e-12);
        assertEquals(1, b.state.linearVelocity.x, 1e-12);
    }

    @Test
    void pushOffCentreMovesThatPointByTheDepth() {
        RigidBody b = box(1500, 2600, 3000, 600);
        Vector3d point = new Vector3d(0.8, -0.2, 1.35);
        b.push(point, new Vector3d(0, 1, 0), 0.0166);
        Vector3d moved = b.state.toWorldPoint(point, new Vector3d());
        assertEquals(0.0166, moved.y - point.y, 2e-5);
    }

    @Test
    void pushDoesNotPullAPointLeavingTheGround() {
        RigidBody b = box(1, 1, 1, 1);
        b.state.linearVelocity.set(0, 3, 0);
        b.push(new Vector3d(), new Vector3d(0, 1, 0), 0.01);
        assertEquals(3, b.state.linearVelocity.y, 1e-12);
    }
}
