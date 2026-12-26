package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/**
 * The bottle from inside: its glass, the sand in it, the rocks and the wreck, and the pier at its neck. The models are built
 * to this, and fish, boats and lines keep to it.
 */
public final class Bottle {

    /** The glass: the neck, the shoulder, the body and the bottom. */
    public static final float NECK = 3.2f;
    public static final float NECK_FROM = -8f;
    public static final float SHOULDER_FROM = -1f;
    public static final float SHOULDER_TO = 9f;
    public static final float RADIUS = 14f;
    public static final float ROUND_FROM = 54f;
    public static final float END = 60f;
    /** How thick the glass is. */
    public static final float GLASS = 0.9f;

    /** The pier: a deck in the shoulder, and the jetty out from it. Their tops are this high. */
    public static final float DECK = 0.90f;
    public static final float DECK_HALF = 4.2f;
    public static final float DECK_TO = 7f;
    public static final float JETTY_HALF = 1.15f;
    public static final float JETTY_TO = 14f;
    /** Where one comes in, and where who fell into the water wakes. */
    public static final Vector3f ENTRY = new Vector3f(0f, DECK, 0.2f);
    /** The keeper's counter, with the scales, and the album beside it. */
    public static final Vector3f COUNTER = new Vector3f(2.7f, DECK, 4.6f);
    public static final Vector3f ALBUM = new Vector3f(-2.7f, DECK, 4.6f);
    public static final float COUNTER_REACH = 3f;

    /** Something round and hard: all within {@code r} of the line from a to b. */
    public record Solid(String name, Vector3f a, Vector3f b, float r) {

        /** How far {@code p} is outside of it, below 0 within; and into {@code away} the way out. */
        float clear(Vector3f p, Vector3f away) {
            nearest(p, away);
            away.sub(p).negate();
            float far = away.length();
            if (far > 1e-4f) {
                away.div(far);
            } else {
                away.set(0f, 1f, 0f);
            }
            return far - r;
        }

        /** The place on its middle line that is nearest to {@code p}. */
        Vector3f nearest(Vector3f p, Vector3f to) {
            float x = b.x - a.x;
            float y = b.y - a.y;
            float z = b.z - a.z;
            float long_ = x * x + y * y + z * z;
            float t = long_ < 1e-6f ? 0f : Math.clamp(((p.x - a.x) * x + (p.y - a.y) * y + (p.z - a.z) * z) / long_, 0f, 1f);
            return to.set(a.x + x * t, a.y + y * t, a.z + z * t);
        }
    }

    private static Solid rock(String name, float x, float y, float z, float r) {
        return new Solid(name, new Vector3f(x, y, z), new Vector3f(x, y, z), r);
    }

    private static Solid beam(String name, float x0, float y0, float z0, float x1, float y1, float z1, float r) {
        return new Solid(name, new Vector3f(x0, y0, z0), new Vector3f(x1, y1, z1), r);
    }

    /** The one rock that stands out of the water: boats keep off it. */
    public static final Solid STACK = beam("stack", -5.6f, -11f, 40f, -5.2f, -0.6f, 40.4f, 1.7f);
    public static final Solid HULL = beam("wreck", 1.2f, -10.9f, 31.5f, 5.4f, -10.3f, 39.5f, 1.55f);
    public static final List<Solid> SOLIDS = List.of(
            rock("reef", -7.2f, -7.4f, 20f, 3.0f),
            rock("tooth", 7.8f, -6.4f, 25f, 2.7f),
            STACK,
            HULL,
            beam("mast", 3.6f, -9.4f, 36f, 7.0f, -3.4f, 34f, 0.22f),
            rock("boulder", 3.4f, -11.6f, 49f, 2.2f));

    /** Where weed grows: from the sand up to a part of the water over it. */
    public static final List<Vector3f> WEED = weed();

    private Bottle() {}

    private static List<Vector3f> weed() {
        List<Vector3f> weed = new ArrayList<>();
        for (int i = 0; i < 46; i++) {
            float z = 9f + 45f * (float) frac(i * 0.6180339);
            float x = (float) (frac(i * 0.7548777 + 0.2) * 2 - 1) * 10.5f;
            weed.add(new Vector3f(x, bed(x, z), z));
        }
        return List.copyOf(weed);
    }

    private static double frac(double x) {
        return x - Math.floor(x);
    }

    private static float smooth(float from, float to, float x) {
        float t = Math.clamp((x - from) / (to - from), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    /** How wide the glass is at {@code z}, from its middle. */
    public static float radius(float z) {
        if (z < SHOULDER_TO) {
            return NECK + (RADIUS - NECK) * smooth(SHOULDER_FROM, SHOULDER_TO, z);
        }
        if (z > ROUND_FROM) {
            float t = (z - ROUND_FROM) / 7.5f;
            return RADIUS * (float) Math.sqrt(Math.max(0f, 1f - t * t));
        }
        return RADIUS;
    }

    /** The sand, or the glass where none lies on it. */
    public static float bed(float x, float z) {
        float r = radius(z) - 0.25f;
        float glass = -(float) Math.sqrt(Math.max(0f, r * r - x * x));
        float sand = -2.6f - 10.2f * smooth(2f, 33f, z) + 2.6f * smooth(44f, 60f, z)
                + 0.45f * (float) (Math.sin(x * 0.52 + z * 0.21) + 0.6 * Math.sin(z * 0.47 - x * 0.33));
        return Math.max(glass, sand);
    }

    /** How far {@code p} is from the nearest wall, bed or rock, below 0 within one; and into {@code away} the way off it. */
    public static float clear(Vector3f p, Vector3f away) {
        Vector3f way = new Vector3f();
        float around = (float) Math.sqrt(p.x * p.x + p.y * p.y);
        float best = radius(p.z) - around;
        away.set(around < 1e-3f ? 0f : -p.x / around, around < 1e-3f ? 1f : -p.y / around, 0f);
        if (p.z < SHOULDER_TO + 2f) {
            // before the shoulder one turns back, not only to the middle
            away.z += 0.8f;
            away.normalize();
        }
        if (END - 0.3f - p.z < best) {
            best = END - 0.3f - p.z;
            away.set(0f, 0f, -1f);
        }
        float over = p.y - bed(p.x, p.z);
        if (over < best) {
            best = over;
            away.set(0f, 1f, 0f);
        }
        for (Solid solid : SOLIDS) {
            float far = solid.clear(p, way);
            if (far < best) {
                best = far;
                away.set(way);
            }
        }
        return best;
    }

    /** Puts {@code p} at least {@code r} off everything. Whether it was too near. */
    public static boolean pushOut(Vector3f p, float r) {
        Vector3f away = new Vector3f();
        boolean pushed = false;
        for (int i = 0; i < 3; i++) {
            float far = clear(p, away);
            if (far >= r) {
                break;
            }
            pushed = true;
            p.fma(r - far, away);
        }
        return pushed;
    }

    /** Whether the straight line from {@code a} to {@code b} goes through a rock or the wreck, and which; or null. */
    public static Solid between(Vector3f a, Vector3f b) {
        Vector3f at = new Vector3f();
        Vector3f way = new Vector3f();
        for (Solid solid : SOLIDS) {
            for (int i = 1; i < 12; i++) {
                a.lerp(b, i / 12f, at);
                if (solid.clear(at, way) < 0f) {
                    return solid;
                }
            }
        }
        return null;
    }

    /** Whether nothing that stands in the water is within {@code r} of the straight line from {@code a} to {@code b}. */
    public static boolean open(Vector3f a, Vector3f b, float r) {
        Vector3f at = new Vector3f();
        Vector3f way = new Vector3f();
        for (Solid solid : SOLIDS) {
            for (int i = 0; i <= 16; i++) {
                if (solid.clear(a.lerp(b, i / 16f, at), way) < r) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether one stands on the pier there, by {@code more} blocks over its edge. */
    public static boolean onPier(float x, float z, float more) {
        return Math.abs(x) <= DECK_HALF + more && z >= -2f - more && z <= DECK_TO + more
                || Math.abs(x) <= JETTY_HALF + more && z >= 0 && z <= JETTY_TO + more
                || Math.abs(x) <= NECK && z >= NECK_FROM && z <= 0;
    }
}
