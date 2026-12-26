package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.esexamples.ai_playground.claw.ClawLook;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * How high the toys lie at each place of the machine's floor: what lies lower than all about it is in their shade. Each toy is
 * taken for some balls.
 */
final class Heap {

    private static final int PLACES = ClawLook.HEAP_PLACES;
    private static final float CELL = 2 * ClawLook.HEAP_HALF / PLACES;
    /** Nothing: lower than whatever lies there, so that nothing on the floor is in its shade. */
    private static final float NOTHING = -0.02f;

    private record Ball(int part, Vector3f at, float radius) {}

    private static final Map<ToyKind, List<Ball>> BALLS = new HashMap<>();

    private Heap() {}

    static void clear(FloatBuffer heights) {
        for (int i = 0; i < heights.capacity(); i++) {
            heights.put(i, NOTHING);
        }
    }

    static void add(FloatBuffer heights, ToyPose pose) {
        Vector3f[] places = pose.places();
        Vector3f at = new Vector3f();
        for (Ball ball : BALLS.computeIfAbsent(pose.kind, Heap::balls)) {
            pose.turns[ball.part].transform(at.set(ball.at)).add(places[ball.part]);
            float r = ball.radius;
            int x0 = Math.max(0, cell(at.x - r));
            int x1 = Math.min(PLACES - 1, cell(at.x + r));
            int z0 = Math.max(0, cell(at.z - r));
            int z1 = Math.min(PLACES - 1, cell(at.z + r));
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) {
                    float dx = middle(x) - at.x;
                    float dz = middle(z) - at.z;
                    float left = r * r - dx * dx - dz * dz;
                    int i = z * PLACES + x;
                    if (left > 0 && at.y + r > heights.get(i)) {
                        heights.put(i, Math.max(heights.get(i), at.y + (float) Math.sqrt(left)));
                    }
                }
            }
        }
    }

    /** How high it is at a place, from the machine's floor. */
    static float at(FloatBuffer heights, float x, float z, float round) {
        float highest = 0f;
        for (int row = Math.max(0, cell(z - round)); row <= Math.min(PLACES - 1, cell(z + round)); row++) {
            for (int column = Math.max(0, cell(x - round)); column <= Math.min(PLACES - 1, cell(x + round)); column++) {
                highest = Math.max(highest, heights.get(row * PLACES + column));
            }
        }
        return highest;
    }

    private static int cell(float at) {
        return (int) Math.floor((at + ClawLook.HEAP_HALF) / CELL);
    }

    private static float middle(int cell) {
        return (cell + 0.5f) * CELL - ClawLook.HEAP_HALF;
    }

    private static List<Ball> balls(ToyKind kind) {
        List<Ball> balls = new ArrayList<>();
        for (int i = 0; i < kind.parts().size(); i++) {
            ToyKind.Part part = kind.parts().get(i);
            for (ToyKind.Form form : part.forms()) {
                switch (form) {
                    case ToyKind.Form.Ball ball -> add(balls, i, part, ball.at(), ball.radius());
                    case ToyKind.Form.Rod rod -> row(balls, i, part, rod.from(), rod.to(), rod.radius());
                    case ToyKind.Form.Box box -> {
                        Vector3fc half = box.half();
                        float r = Math.min(half.x(), Math.min(half.y(), half.z()));
                        for (float x : steps(half.x() - r, r)) {
                            for (float y : steps(half.y() - r, r)) {
                                for (float z : steps(half.z() - r, r)) {
                                    add(balls, i, part, new Vector3f(box.at()).add(x, y, z), r * 1.1f);
                                }
                            }
                        }
                    }
                    case ToyKind.Form.Disc disc -> {
                        if (disc.half() > disc.radius()) {
                            Vector3f along = new Vector3f(disc.axis()).mul(disc.half() - disc.radius());
                            row(balls, i, part, new Vector3f(disc.at()).sub(along), new Vector3f(disc.at()).add(along), disc.radius());
                        } else {
                            ring(balls, i, part, disc.at(), disc.axis(), Math.max(0f, disc.radius() - disc.half()), Math.max(0.012f, disc.half()));
                            add(balls, i, part, disc.at(), Math.max(0.012f, disc.half()));
                        }
                    }
                    case ToyKind.Form.Ring ring -> ring(balls, i, part, ring.at(), ring.axis(), ring.radius(), ring.thick());
                }
            }
        }
        return balls;
    }

    private static void add(List<Ball> balls, int number, ToyKind.Part part, Vector3fc at, float radius) {
        balls.add(new Ball(number, new Vector3f(at).sub(part.at()), radius));
    }

    private static void row(List<Ball> balls, int number, ToyKind.Part part, Vector3fc from, Vector3fc to, float radius) {
        int many = Math.max(1, Math.round(from.distance(to) / radius));
        for (int i = 0; i <= many; i++) {
            add(balls, number, part, new Vector3f(from).lerp(to, i / (float) many), radius);
        }
    }

    private static void ring(List<Ball> balls, int number, ToyKind.Part part, Vector3fc at, Vector3fc axis, float round, float radius) {
        Vector3f side = new Vector3f(axis).cross(Math.abs(axis.y()) < 0.9f ? new Vector3f(0f, 1f, 0f) : new Vector3f(1f, 0f, 0f)).normalize();
        Vector3f other = new Vector3f(axis).cross(side);
        int many = Math.clamp(Math.round(4f * round / radius), 4, 14);
        for (int i = 0; i < many; i++) {
            double angle = 2 * Math.PI * i / many;
            add(balls, number, part, new Vector3f(at).fma((float) Math.cos(angle) * round, side).fma((float) Math.sin(angle) * round, other), radius);
        }
    }

    private static float[] steps(float reach, float r) {
        int many = Math.round(reach / r);
        float[] all = new float[many + 1];
        for (int i = 0; i <= many; i++) {
            all[i] = many == 0 ? 0f : -reach + 2 * reach * i / many;
        }
        return all;
    }
}
