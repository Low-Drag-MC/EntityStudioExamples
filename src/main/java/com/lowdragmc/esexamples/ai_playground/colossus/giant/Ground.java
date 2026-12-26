package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import java.util.ArrayList;
import java.util.List;

/** The arena the giant walks in: a round floor at height zero, stones to hide behind, and soft places to fall on. */
public final class Ground {

    /** To its edge, and how far from the middle the giant goes. */
    public static final float RADIUS = 40f;

    public static final float GIANT_RADIUS = 15f;

    /** A standing stone: a box from the floor up. */
    public record Stone(float x, float z, float halfX, float halfZ, float high) {}

    /** A piece of the hills round the valley, as far as nobody gets through it: a box turned about its middle. */
    public record Hill(float x, float z, float turn, float halfX, float halfZ, float high) {}

    /** Where a fall does no harm: moss, or water. */
    public record Soft(float x, float z, float radius, boolean water) {}

    public static final List<Stone> STONES = List.of(
            new Stone(0f, 31f, 1.4f, 0.8f, 5.5f),
            new Stone(21f, 22f, 0.9f, 1.5f, 6f),
            new Stone(31f, -2f, 0.8f, 1.6f, 5f),
            new Stone(20f, -24f, 1.5f, 0.9f, 6.5f),
            new Stone(-3f, -32f, 1.6f, 0.8f, 5f),
            new Stone(-24f, -20f, 0.9f, 1.5f, 6f),
            new Stone(-31f, 4f, 0.8f, 1.4f, 5.5f),
            new Stone(-20f, 25f, 1.5f, 0.9f, 5f));

    public static final List<Soft> SOFT = List.of(
            new Soft(14f, 12f, 4.5f, true),
            new Soft(-13f, 14f, 4f, false),
            new Soft(13f, -15f, 4f, false),
            new Soft(-15f, -10f, 4.5f, true));

    private static final float GATE_HALF = 4.2f;

    /** All round, but for the gate, which is at +Z. */
    public static final List<Hill> HILLS = hills();

    private Ground() {}

    private static List<Hill> hills() {
        List<Hill> hills = new ArrayList<>();
        int count = 36;
        float far = RADIUS + 7.5f;
        float half = (float) (Math.PI / count) * (far + 2f);
        for (int i = 0; i < count; i++) {
            float round = (float) (2 * Math.PI * i / count);
            float x = far * (float) Math.sin(round);
            float z = far * (float) Math.cos(round);
            if (z < 0 || Math.abs(x) > GATE_HALF + half * 0.7f) {
                hills.add(new Hill(x, z, round, half, 2.2f, 7f));
            }
        }
        return List.copyOf(hills);
    }

    /** What lies at a place, or null for the bare floor. */
    public static Soft soft(float x, float z) {
        for (Soft soft : SOFT) {
            float dx = x - soft.x;
            float dz = z - soft.z;
            if (dx * dx + dz * dz < soft.radius * soft.radius) {
                return soft;
            }
        }
        return null;
    }

    /** Whether a stone stands at a place, no lower than {@code y}. */
    public static boolean blocked(float x, float y, float z, float thick) {
        for (Stone stone : STONES) {
            if (y < stone.high
                    && Math.abs(x - stone.x) < stone.halfX + thick
                    && Math.abs(z - stone.z) < stone.halfZ + thick) {
                return true;
            }
        }
        return false;
    }

    /** Whether a stone stands between two places. */
    public static boolean hides(float fromX, float fromZ, float toX, float toZ) {
        int steps = 2 + (int) (2 * Math.hypot(toX - fromX, toZ - fromZ));
        for (int i = 1; i < steps; i++) {
            float t = i / (float) steps;
            if (blocked(fromX + (toX - fromX) * t, 0.5f, fromZ + (toZ - fromZ) * t, 0f)) {
                return true;
            }
        }
        return false;
    }
}
