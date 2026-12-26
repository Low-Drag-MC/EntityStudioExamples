package com.lowdragmc.esexamples.ai_playground.band;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.joml.Vector3f;

/** Who comes to listen, and where each has its place; and how many of each thing there are to be shown at once. */
public final class CrowdRoom {

    public static final int BUDS = 44;
    public static final int BLOOMS = 10;
    public static final int TAILS = 14;
    public static final int THROWN = 14;

    public enum Kind {
        MUDLING(0.215f, 0.40f, -0.05f),
        SHROOM(0.165f, 0.26f, -0.06f),
        BEETLE(0.225f, 0.38f, -0.04f);

        /** Where its left arm hangs, from its foot. */
        public final Vector3f shoulder;

        Kind(float out, float high, float deep) {
            shoulder = new Vector3f(out, high, deep);
        }
    }

    /**
     * One listener's place.
     *
     * @param yaw how far it is turned about the upright, in radians: at 0 it looks at the raft
     * @param floats whether it has a leaf of its own on the water
     * @param waves whether it holds a glowing reed
     */
    public record Seat(Kind kind, Vector3f at, float yaw, float size, boolean floats, boolean waves) {}

    public static final List<Seat> SEATS = seats();

    private CrowdRoom() {}

    private static List<Seat> seats() {
        List<Seat> seats = new ArrayList<>();
        Random random = new Random(3);
        // on leaves in the water, left and right of the strings, before the stage
        for (int side : new int[] {-1, 1}) {
            for (int row = 0; row < 3; row++) {
                for (int i = 0; i < 4; i++) {
                    float right = side * (1.78f + 0.92f * i + 0.34f * (row % 2) + 0.12f * random.nextFloat());
                    float deep = 0.42f - 0.98f * row - 0.07f * i * i + 0.16f * random.nextFloat();
                    // the snail has that corner
                    if (side > 0 && row == 2 && i < 2 || Math.hypot(right, deep + 3f) < 3.05f) {
                        continue;
                    }
                    seats.add(seat(random, right, deep, 0.150f, true));
                }
            }
        }
        // on the isles beside the stage and beside the raft
        float[][] isles = {{-6.4f, 3.4f, 0.55f, 3}, {6.9f, 4.4f, 0.6f, 3}, {-7.2f, -0.6f, 0.9f, 4}, {7.3f, 0.2f, 0.9f, 4},
                {-4.4f, -3.4f, 0.9f, 3}, {4.6f, -2.9f, 0.9f, 3}};
        for (float[] isle : isles) {
            for (int i = 0; i < isle[3]; i++) {
                double turn = 2 * Math.PI * i / isle[3] + isle[0];
                seats.add(seat(random, isle[0] + isle[2] * (float) Math.cos(turn), isle[1] + isle[2] * (float) Math.sin(turn), 0.19f, false));
            }
        }
        return List.copyOf(seats);
    }

    private static Seat seat(Random random, float right, float deep, float high, boolean floats) {
        Vector3f at = StageRoom.at(right, deep, high);
        Vector3f to = StageRoom.at(right * 0.25f, 5.2f, 0f).sub(at);
        float yaw = (float) Math.atan2(-to.x, -to.z) + 0.4f * (random.nextFloat() - 0.5f);
        Kind kind = Kind.values()[random.nextInt(Kind.values().length)];
        return new Seat(kind, at, yaw, 0.84f + 0.36f * random.nextFloat(), floats, random.nextInt(3) == 0);
    }
}
