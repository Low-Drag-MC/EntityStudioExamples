package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import java.util.ArrayDeque;
import org.joml.Vector3f;

/**
 * The boat as who rows it sees it: it answers the oars at once. When the server tells where it really was after a stroke,
 * the strokes it has not heard of yet are done again from there, and what that changes is let go little by little.
 */
public final class Rower {

    private record Stroke(int number, int ahead, int turn) {}

    /** How much of a correction is left after a tick. */
    private static final float LEFT = 0.82f;

    public final Hull hull = new Hull();
    private final ArrayDeque<Stroke> untold = new ArrayDeque<>();
    private final Vector3f pull = new Vector3f();
    private int number;
    private float offX;
    private float offZ;
    private float offYaw;
    private boolean knows;

    public void begin(Hull from) {
        hull.set(from);
        untold.clear();
        pull.zero();
        number = 0;
        offX = offZ = offYaw = 0f;
        knows = true;
    }

    public boolean knows() {
        return knows;
    }

    public void end() {
        knows = false;
    }

    /** One tick. The number to tell the server with it. */
    public int step(int ahead, int turn, Hull other) {
        number++;
        untold.addLast(new Stroke(number, ahead, turn));
        while (untold.size() > 60) {
            untold.removeFirst();
        }
        go(ahead, turn, other);
        offX *= LEFT;
        offZ *= LEFT;
        offYaw *= LEFT;
        return number;
    }

    private void go(int ahead, int turn, Hull other) {
        hull.step(ahead, turn, pull.x, pull.z, pull.y * (float) Math.sin(hull.yaw), pull.y * (float) Math.cos(hull.yaw), other);
    }

    /** The server had done the strokes up to {@code done} when the boat was like {@code was}. */
    public void hear(int done, Hull was, Vector3f pulls, Hull other) {
        while (!untold.isEmpty() && untold.peekFirst().number <= done) {
            untold.removeFirst();
        }
        float x = hull.x + offX;
        float z = hull.z + offZ;
        float yaw = hull.yaw + offYaw;
        hull.set(was);
        pull.set(pulls);
        for (Stroke stroke : untold) {
            go(stroke.ahead, stroke.turn, other);
        }
        offX = x - hull.x;
        offZ = z - hull.z;
        offYaw = Sea.wrap(yaw - hull.yaw);
        if (offX * offX + offZ * offZ > 9f) {
            // put somewhere else altogether
            offX = offZ = offYaw = 0f;
        }
    }

    /** The boat to be shown. */
    public Hull shown(Hull to) {
        to.set(hull);
        to.x += offX;
        to.z += offZ;
        to.yaw += offYaw;
        return to;
    }

    /** How far what is shown is from what is reckoned. */
    public float off() {
        return (float) Math.sqrt(offX * offX + offZ * offZ);
    }
}
