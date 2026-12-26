package com.lowdragmc.esexamples.ai_playground.gravity.rules;

import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** How near bodies are to each other and to a shot. A body is a line from its feet to its head, and as thick as it is. */
public final class Reach {

    private Reach() {}

    /** From one place to another. Places are doubles, for a level is large; what is between them need not be. */
    public static Vector3f way(Vector3dc from, Vector3dc to) {
        return new Vector3f((float) (to.x() - from.x()), (float) (to.y() - from.y()), (float) (to.z() - from.z()));
    }

    /**
     * How far along the shot from {@code from}, {@code way} being one block long, it meets the body between {@code feet}
     * and {@code head}, both {@code radius} thick; infinite when it passes by or the body is past {@code range}.
     */
    public static double along(Vector3dc from, Vector3fc way, double range, Vector3dc feet, Vector3dc head, double radius) {
        Vector3d end = new Vector3d(way).mul(range).add(from);
        double[] at = new double[1];
        double apart = apart(from, end, feet, head, at);
        if (apart > radius) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.max(0, at[0] * range - Math.sqrt(radius * radius - apart * apart));
    }

    /** The least distance between two lines, each from one end to the other. */
    public static double between(Vector3dc a, Vector3dc b, Vector3dc c, Vector3dc d) {
        return apart(a, b, c, d, new double[1]);
    }

    /** As {@link #between}, and into {@code at} how far along the first that is, from 0 to 1. */
    private static double apart(Vector3dc a, Vector3dc b, Vector3dc c, Vector3dc d, double[] at) {
        Vector3d first = new Vector3d(b).sub(a);
        Vector3d second = new Vector3d(d).sub(c);
        Vector3d from = new Vector3d(a).sub(c);
        double aa = first.lengthSquared();
        double bb = second.lengthSquared();
        double ab = first.dot(second);
        double af = first.dot(from);
        double bf = second.dot(from);
        double slack = aa * bb - ab * ab;
        double s = aa < 1e-12 ? 0 : slack > 1e-12 ? Math.clamp((ab * bf - bb * af) / slack, 0, 1) : 0;
        double t = bb < 1e-12 ? 0 : Math.clamp((ab * s + bf) / bb, 0, 1);
        s = aa < 1e-12 ? 0 : Math.clamp((ab * t - af) / aa, 0, 1);
        at[0] = s;
        return from.fma(s, first).fma(-t, second).length();
    }
}
