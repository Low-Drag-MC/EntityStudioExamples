package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.joml.Vector3f;

/** The plain shapes of the bottle, made out of the very numbers its rules go by, so that nothing seen is not there. */
final class Shapes {

    private Shapes() {}

    /** Corners, and faces of three or four of them that are seen from where they go round against the clock. */
    static final class Shape {
        private final List<Vector3f> corners = new ArrayList<>();
        private final List<float[]> pictures = new ArrayList<>();
        private final List<int[]> faces = new ArrayList<>();

        int corner(float x, float y, float z, float u, float v) {
            corners.add(new Vector3f(x, y, z));
            pictures.add(new float[] {u, v});
            return corners.size();
        }

        void face(int... round) {
            faces.add(round);
        }

        void face(boolean turned, int a, int b, int c, int d) {
            faces.add(turned ? new int[] {d, c, b, a} : new int[] {a, b, c, d});
        }

        /** The same, that much higher. */
        Shape up(float more) {
            corners.forEach(corner -> corner.y += more);
            return this;
        }

        /** As a file; each corner has the middle of its faces' ways. */
        String obj(String name) {
            Vector3f[] ways = new Vector3f[corners.size()];
            for (int i = 0; i < ways.length; i++) {
                ways[i] = new Vector3f();
            }
            for (int[] face : faces) {
                Vector3f a = corners.get(face[0] - 1);
                Vector3f way = new Vector3f(corners.get(face[1] - 1)).sub(a).cross(new Vector3f(corners.get(face[2] - 1)).sub(a));
                if (face.length > 3) {
                    way.add(new Vector3f(corners.get(face[2] - 1)).sub(a).cross(new Vector3f(corners.get(face[3] - 1)).sub(a)));
                }
                for (int corner : face) {
                    ways[corner - 1].add(way);
                }
            }
            StringBuilder out = new StringBuilder("o ").append(name).append('\n');
            for (Vector3f at : corners) {
                line(out, "v", at.x, at.y, at.z);
            }
            for (float[] at : pictures) {
                out.append(String.format(Locale.ROOT, "vt %.4f %.4f%n", at[0], at[1]));
            }
            for (Vector3f way : ways) {
                if (way.lengthSquared() < 1e-12f) {
                    way.set(0f, 1f, 0f);
                }
                way.normalize();
                line(out, "vn", way.x, way.y, way.z);
            }
            for (int[] face : faces) {
                out.append('f');
                for (int corner : face) {
                    out.append(' ').append(corner).append('/').append(corner).append('/').append(corner);
                }
                out.append('\n');
            }
            return out.toString().replace("\r", "");
        }

        private static void line(StringBuilder out, String kind, float x, float y, float z) {
            out.append(String.format(Locale.ROOT, "%s %.4f %.4f %.4f%n", kind, x, y, z));
        }
    }

    // ---- plain ones

    /** A block large about its middle. */
    static Shape ball(int sides, int rings) {
        Shape ball = new Shape();
        for (int j = 0; j <= rings; j++) {
            double lift = Math.PI * (j / (double) rings - 0.5);
            for (int i = 0; i <= sides; i++) {
                double turn = 2 * Math.PI * i / sides;
                ball.corner((float) (0.5 * Math.cos(lift) * Math.cos(turn)), (float) (0.5 * Math.sin(lift)), (float) (0.5 * Math.cos(lift) * Math.sin(turn)),
                        i / (float) sides, j / (float) rings);
            }
        }
        for (int j = 0; j < rings; j++) {
            for (int i = 0; i < sides; i++) {
                int a = j * (sides + 1) + i + 1;
                ball.face(a, a + sides + 1, a + sides + 2, a + 1);
            }
        }
        return ball;
    }

    /** Two ends of light that go out from the middle along z, {@code from} wide there and {@code to} at their ends; v is how far out. */
    static Shape beam(float long_, float from, float to) {
        Shape beam = new Shape();
        int sides = 24;
        for (int end = -1; end <= 1; end += 2) {
            int[] last = null;
            for (int k = 0; k <= 12; k++) {
                float part = k / 12f;
                float r = from + (to - from) * part;
                int[] ring = new int[sides + 1];
                for (int i = 0; i <= sides; i++) {
                    double turn = 2 * Math.PI * i / sides;
                    ring[i] = beam.corner(r * (float) Math.cos(turn), r * (float) Math.sin(turn), end * long_ * part, i / (float) sides, part);
                }
                for (int i = 0; last != null && i < sides; i++) {
                    beam.face(end < 0, last[i], last[i + 1], ring[i + 1], ring[i]);
                }
                last = ring;
            }
        }
        return beam;
    }

    /** Sheets of rain round the eye, each farther out than the last; u goes round, v is which sheet it is. */
    static Shape rain() {
        Shape rain = new Shape();
        int sides = 24;
        float[] far = {1.6f, 3.4f, 6.5f};
        for (int k = 0; k < far.length; k++) {
            int[][] rings = new int[2][sides + 1];
            for (int j = 0; j < 2; j++) {
                for (int i = 0; i <= sides; i++) {
                    double turn = 2 * Math.PI * i / sides;
                    rings[j][i] = rain.corner(far[k] * (float) Math.cos(turn), (j * 2 - 1) * far[k] * 1.6f, far[k] * (float) Math.sin(turn), i / (float) sides, k);
                }
            }
            for (int i = 0; i < sides; i++) {
                rain.face(rings[0][i], rings[0][i + 1], rings[1][i + 1], rings[1][i]);
            }
        }
        return rain;
    }

    // ---- the bottle, in the places of the rules

    private static final int ROUND = 48;

    private static List<Float> along() {
        List<Float> along = new ArrayList<>();
        for (float z = Bottle.NECK_FROM; z < Bottle.SHOULDER_FROM; z += 1.75f) {
            along.add(z);
        }
        for (float z = Bottle.SHOULDER_FROM; z < Bottle.SHOULDER_TO; z += 0.5f) {
            along.add(z);
        }
        for (float z = Bottle.SHOULDER_TO; z < Bottle.ROUND_FROM; z += 3f) {
            along.add(z);
        }
        for (float z = Bottle.ROUND_FROM; z < Bottle.END; z += 0.5f) {
            along.add(z);
        }
        along.add(Bottle.END);
        return along;
    }

    /**
     * The glass, {@code more} blocks wider than what is within it.
     *
     * @param inward seen from within
     * @param open the neck has no end
     */
    static Shape glass(float more, boolean inward, boolean open) {
        Shape glass = new Shape();
        List<Float> along = along();
        List<int[]> rings = new ArrayList<>();
        for (int k = 0; k < along.size(); k++) {
            float z = along.get(k);
            float r = Bottle.radius(z) + more;
            float at = z >= Bottle.END ? z + more : z <= Bottle.NECK_FROM ? z - Math.max(0f, more) : z;
            rings.add(ring(glass, r, at, z / 10f));
        }
        for (int k = 0; k + 1 < rings.size(); k++) {
            for (int i = 0; i < ROUND; i++) {
                glass.face(inward, rings.get(k)[i], rings.get(k)[i + 1], rings.get(k + 1)[i + 1], rings.get(k + 1)[i]);
            }
        }
        end(glass, Bottle.radius(Bottle.END) + more, Bottle.END + more, inward);
        if (!open) {
            end(glass, Bottle.radius(Bottle.NECK_FROM) + more, Bottle.NECK_FROM - Math.max(0f, more), !inward);
        }
        return glass;
    }

    private static int[] ring(Shape glass, float r, float z, float v) {
        int[] ring = new int[ROUND + 1];
        for (int i = 0; i <= ROUND; i++) {
            double turn = 2 * Math.PI * i / ROUND;
            ring[i] = glass.corner(r * (float) Math.cos(turn), r * (float) Math.sin(turn), z, i / (float) ROUND * 8f, v);
        }
        return ring;
    }

    private static void end(Shape glass, float r, float z, boolean turned) {
        int[] ring = ring(glass, r, z, 0f);
        int middle = glass.corner(0f, 0f, z, 0f, 0f);
        for (int i = 0; i < ROUND; i++) {
            if (turned) {
                glass.face(middle, ring[i + 1], ring[i]);
            } else {
                glass.face(middle, ring[i], ring[i + 1]);
            }
        }
    }

    /** The lip round the neck's mouth. */
    static Shape lip() {
        Shape lip = new Shape();
        float inner = Bottle.NECK;
        float outer = Bottle.NECK + Bottle.GLASS + 0.55f;
        float[][] round = {{inner, 0f}, {outer, 0f}, {outer, 1.7f}, {inner, 1.7f}};
        for (int k = 0; k < 4; k++) {
            int[] a = ring(lip, round[k][0], Bottle.NECK_FROM - 0.5f + round[k][1], 0f);
            int[] b = ring(lip, round[(k + 1) % 4][0], Bottle.NECK_FROM - 0.5f + round[(k + 1) % 4][1], 1f);
            for (int i = 0; i < ROUND; i++) {
                lip.face(true, a[i], a[i + 1], b[i + 1], b[i]);
            }
        }
        return lip;
    }

    /** Calm water from glass to glass, fine enough for its waves. Its corners are all the shader moves. */
    static Shape water(float cell) {
        Shape water = new Shape();
        int deep = Math.round((Bottle.END - Bottle.NECK_FROM) / cell);
        int wide = Math.round(2 * Bottle.RADIUS / cell);
        int[][] made = new int[deep + 1][wide + 1];
        for (int j = 0; j <= deep; j++) {
            float z = Math.min(Bottle.END - 0.02f, Bottle.NECK_FROM + j * cell);
            float half = Bottle.radius(z) + 0.05f;
            for (int i = 0; i <= wide; i++) {
                // the same all along but where the glass is narrower: there its edge comes in
                float x = Math.clamp(-Bottle.RADIUS + i * cell, -half, half);
                made[j][i] = water.corner(x, 0f, z, x / 4f, z / 4f);
            }
        }
        for (int j = 0; j < deep; j++) {
            for (int i = 0; i < wide; i++) {
                float z = Bottle.NECK_FROM + (j + 0.5f) * cell;
                float x = -Bottle.RADIUS + (i + 0.5f) * cell;
                if (Math.abs(x) - cell < Math.max(Bottle.radius(z - cell), Bottle.radius(z + cell))) {
                    water.face(made[j][i], made[j + 1][i], made[j + 1][i + 1], made[j][i + 1]);
                }
            }
        }
        return water;
    }
}
