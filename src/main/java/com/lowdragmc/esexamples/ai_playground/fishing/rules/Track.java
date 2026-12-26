package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import org.joml.Vector3f;

/**
 * Where something was and how it went, told once: until told again it is taken to go on in the same way, on a bow of a
 * circle. The server knows what the clients make of it and tells them anew only when that is too far from the truth.
 */
public record Track(int tick, float x, float y, float z, float yaw, float pitch, float speed, float turns) {

    /** After so many ticks without news it is thought to stand. */
    private static final double LASTS = 36;

    /** The yaw it has by then: 0 looks along z, a quarter turn along x. */
    public float yaw(double tick) {
        return yaw + turns * (float) seconds(tick);
    }

    private double seconds(double tick) {
        return Math.clamp(tick - this.tick, -4, LASTS) / 20;
    }

    public Vector3f at(double tick, Vector3f to) {
        double t = seconds(tick);
        double flat = speed * Math.cos(pitch);
        double dx;
        double dz;
        if (Math.abs(turns) < 1e-3) {
            dx = flat * t * Math.sin(yaw);
            dz = flat * t * Math.cos(yaw);
        } else {
            double end = yaw + turns * t;
            dx = flat / turns * (Math.cos(yaw) - Math.cos(end));
            dz = flat / turns * (Math.sin(end) - Math.sin(yaw));
        }
        return to.set((float) (x + dx), (float) (y + speed * Math.sin(pitch) * t), (float) (z + dz));
    }

    // ---- in eight bytes

    private static final float FINE = 64f;

    /** The numbers, packed; the tick is told apart. */
    public long pack() {
        long bits = 0;
        bits = bits << 13 | whole((z + 10f) * FINE, 13);
        bits = bits << 12 | whole((x + 20f) * FINE, 12);
        bits = bits << 12 | whole((y + 18f) * FINE, 12);
        bits = bits << 8 | Math.round(yaw / (2 * Math.PI) * 256) & 255;
        bits = bits << 6 | whole((pitch / 1.6f + 1f) * 31.5f, 6);
        bits = bits << 7 | whole(speed * 8f, 7);
        bits = bits << 6 | whole((turns / 4f + 1f) * 31.5f, 6);
        return bits;
    }

    private static long whole(float value, int bits) {
        return Math.clamp(Math.round(value), 0, (1 << bits) - 1);
    }

    public static Track unpack(int tick, long bits) {
        float turns = ((bits & 63) / 31.5f - 1f) * 4f;
        float speed = (bits >> 6 & 127) / 8f;
        float pitch = ((bits >> 13 & 63) / 31.5f - 1f) * 1.6f;
        float yaw = (float) ((bits >> 19 & 255) / 256.0 * 2 * Math.PI);
        float y = (bits >> 27 & 4095) / FINE - 18f;
        float x = (bits >> 39 & 4095) / FINE - 20f;
        float z = (bits >> 51 & 8191) / FINE - 10f;
        // half a step is no turn at all
        return new Track(tick, x, y, z, yaw, Math.abs(pitch) < 0.026f ? 0f : pitch, speed, Math.abs(turns) < 0.07f ? 0f : turns);
    }
}
