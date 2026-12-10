package com.lowdragmc.esexamples.vehicle.anim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class WheelMotionTest {

    private static final double EPS = 1e-5;

    @Test
    void drawsBetweenTheLastTwoTicks() {
        WheelMotion m = new WheelMotion();
        m.sample(10, 0.0, 10, 0, 0);
        m.sample(11, 0.5, 10, 10, 0.02f);
        assertEquals(0.25, m.spin(0.5f), EPS);
        assertEquals(5, m.steer(0.5f), EPS);
        assertEquals(0.01, m.lift(0.5f), EPS);
        assertEquals(0.5, m.spin(1f), EPS);
    }

    @Test
    void aWheelThatWentRoundIsNotDrawnGoingBack() {
        // 100 rad/s is five radians a tick: the simulation's angle wraps, the drawn one carries on
        WheelMotion m = new WheelMotion();
        m.sample(1, 6.0, 100, 0, 0);
        m.sample(2, 11.0 - 2 * Math.PI, 100, 0, 0);
        assertEquals(11.0, m.spin(1f), EPS);
        assertEquals(8.5, m.spin(0.5f), EPS);

        WheelMotion back = new WheelMotion();
        back.sample(1, -6.0, -100, 0, 0);
        back.sample(2, -11.0 + 2 * Math.PI, -100, 0, 0);
        assertEquals(-11.0, back.spin(1f), EPS);
    }

    @Test
    void ticksMissedAreNotSweptAcross() {
        WheelMotion m = new WheelMotion();
        m.sample(10, 0.1, 0, 0, 0);
        m.sample(12, 2.0, 0, 30, 0.1f);
        assertEquals(2.0, m.spin(0f), EPS);
        assertEquals(30, m.steer(0f), EPS);
        assertEquals(0.1, m.lift(0f), EPS);
    }

    @Test
    void theSameTickTwiceIsOneSample() {
        WheelMotion m = new WheelMotion();
        m.sample(5, 0.0, 0, 0, 0);
        m.sample(6, 1.0, 20, 0, 0);
        m.sample(6, 3.0, 20, 0, 0);
        assertEquals(0.0, m.spin(0f), EPS);
        assertEquals(1.0, m.spin(1f), EPS);
    }

    @Test
    void stageCoachLeavesASlowWheelAlone() {
        assertEquals(100, WheelMotion.stageCoachSpeed(100, 5, 256, 30), EPS);
        assertEquals(1000, WheelMotion.stageCoachSpeed(1000, 0, 256, 30), EPS);
        for (float speed = 600; speed < 5000; speed += 37) {
            float drawn = WheelMotion.stageCoachSpeed(speed, 5, 256, 30);
            assertTrue(Math.abs(drawn) <= 256 + 1e-3, "never past the limit: " + drawn + " at " + speed);
        }
        // a whole spoke spacing per shutter frame (72 degrees * 30 fps) looks still, once fully blended
        assertEquals(0, WheelMotion.stageCoachSpeed(2160, 5, 256, 30), 1e-2);
    }

    @Test
    void forwardRollsTheTopForwardAndRightSteersRight() {
        WheelMotion.Scratch s = new WheelMotion.Scratch();
        Matrix4f pose = new Matrix4f().translation(1, 0.4f, 2);
        Matrix4f out = new Matrix4f();

        // a quarter turn forward: the top of the wheel goes forward, which is -Z in a model's frame
        WheelMotion.place(pose, Math.PI / 2, 0, 0, s, out);
        Vector3f top = out.transformDirection(new Vector3f(0, 1, 0));
        assertEquals(-1, top.z, EPS);
        assertEquals(0, top.y, EPS);

        // steered right: the wheel's front points right, +X
        WheelMotion.place(pose, 0, 90, 0, s, out);
        Vector3f front = out.transformDirection(new Vector3f(0, 0, -1));
        assertEquals(1, front.x, EPS);

        // lifted along up, about its own origin
        WheelMotion.place(pose, 1.0, 25, 0.1f, s, out);
        Vector3f at = out.getTranslation(new Vector3f());
        assertEquals(1, at.x, EPS);
        assertEquals(0.5, at.y, EPS);
        assertEquals(2, at.z, EPS);
    }
}
