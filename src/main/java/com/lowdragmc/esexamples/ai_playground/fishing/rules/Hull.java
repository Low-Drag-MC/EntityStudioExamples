package com.lowdragmc.esexamples.ai_playground.fishing.rules;

/**
 * How a boat goes over the water, seen from above: strokes of the oars, the water's drag, what pulls at a line, and what it
 * runs into. The server and the client of who rows do the same steps with the same strokes, so the rower need not wait to
 * see what the oars did; the numbers are all it takes to begin again from any step.
 */
public final class Hull {

    /** From stem to stern and from side to side. */
    public static final float LONG = 3.3f;
    public static final float WIDE = 1.45f;
    /** A stroke, in ticks, and the part of it the oars are in the water. */
    public static final int STROKE = 22;
    public static final int DIPS = 5;
    public static final int LIFTS = 14;

    /** The two circles its outline is taken for: how far before and behind the middle, and how wide. */
    private static final float ENDS = 0.85f;
    private static final float ROUND = 0.78f;

    private static final float ROWS = 4.1f;
    private static final float BACKS = 2.6f;
    private static final float TURNS = 3.1f;
    private static final float DT = 0.05f;

    public float x;
    public float z;
    /** 0 looks along z, to the bottle's bottom; a quarter turn looks along x. */
    public float yaw;
    public float vx;
    public float vz;
    public float spin;
    /** Where in the stroke the oars are, 0 to {@link #STROKE}; 0 while they rest. */
    public int stroke;
    /** What that stroke is for, kept to its end: ahead or back, and a turn. */
    public int ahead;
    public int turn;
    /** How hard it ran into something in the last step, blocks a second. */
    public float bump;

    public Hull() {}

    public Hull(float x, float z, float yaw) {
        this.x = x;
        this.z = z;
        this.yaw = yaw;
    }

    public Hull set(Hull o) {
        x = o.x;
        z = o.z;
        yaw = o.yaw;
        vx = o.vx;
        vz = o.vz;
        spin = o.spin;
        stroke = o.stroke;
        ahead = o.ahead;
        turn = o.turn;
        bump = o.bump;
        return this;
    }

    public float speed() {
        return (float) Math.sqrt(vx * vx + vz * vz);
    }

    /** Whether the oars go in with this step: a splash. */
    public boolean dips() {
        return stroke == DIPS;
    }

    /**
     * One tick.
     *
     * @param ahead 1 for a stroke ahead, −1 for one back
     * @param turn 1 to turn towards x, −1 away from it
     * @param pullX what pulls it, blocks a second each second, at the place ({@code atX}, {@code atZ}) of the boat
     * @param other the other boat, or null
     */
    public void step(int ahead, int turn, float pullX, float pullZ, float atX, float atZ, Hull other) {
        if (stroke == 0 && (ahead != 0 || turn != 0)) {
            this.ahead = Integer.signum(ahead);
            this.turn = Integer.signum(turn);
            stroke = 1;
        } else if (stroke > 0) {
            if (stroke < DIPS) {
                // until the oars are in one may still think better of it
                this.ahead = Integer.signum(ahead);
                this.turn = Integer.signum(turn);
            }
            stroke = stroke + 1 >= STROKE ? 0 : stroke + 1;
        }
        float fx = (float) Math.sin(yaw);
        float fz = (float) Math.cos(yaw);
        float go = vx * fx + vz * fz;
        float slip = vx * fz - vz * fx;
        if (stroke >= DIPS && stroke < LIFTS) {
            float swing = (float) Math.sin(Math.PI * (stroke - DIPS + 0.5) / (LIFTS - DIPS)) * 1.45f;
            go += (this.ahead > 0 ? ROWS : this.ahead < 0 ? -BACKS : 0f) * swing * DT;
            spin += this.turn * TURNS * swing * DT;
        }
        // it glides on ahead and hardly goes sideways
        go -= (0.24f * go + 0.075f * go * Math.abs(go)) * DT;
        slip -= 2.4f * slip * DT;
        spin -= 1.7f * spin * DT;
        vx = fx * go + fz * slip;
        vz = fz * go - fx * slip;
        vx += pullX * DT;
        vz += pullZ * DT;
        // pulled at one end it comes round
        spin += (atZ * pullX - atX * pullZ) * 0.32f * DT;
        x += vx * DT;
        z += vz * DT;
        yaw += spin * DT;
        bump = 0f;
        for (int end = -1; end <= 1; end += 2) {
            hit(end, other);
        }
    }

    private void hit(int end, Hull other) {
        float ex = end * ENDS * (float) Math.sin(yaw);
        float ez = end * ENDS * (float) Math.cos(yaw);
        float px = x + ex;
        float pz = z + ez;
        // the glass at the water, whose normal leans along the bottle at its shoulder and its round end
        float r = Bottle.radius(pz) - 0.5f - ROUND;
        if (Math.abs(px) > r) {
            float slope = (Bottle.radius(pz + 0.2f) - Bottle.radius(pz - 0.2f)) / 0.4f;
            float n = (float) Math.sqrt(1 + slope * slope);
            off(ex, ez, -Math.signum(px) / n, slope / n, (Math.abs(px) - r) / n);
        }
        if (pz > Bottle.END - 1.2f - ROUND) {
            off(ex, ez, 0f, -1f, pz - (Bottle.END - 1.2f - ROUND));
        }
        box(ex, ez, px, pz, Bottle.DECK_HALF, Bottle.DECK_TO);
        box(ex, ez, px, pz, Bottle.JETTY_HALF, Bottle.JETTY_TO);
        round(ex, ez, px - Bottle.STACK.b().x, pz - Bottle.STACK.b().z, Bottle.STACK.r() + ROUND);
        if (other != null) {
            for (int o = -1; o <= 1; o += 2) {
                round(ex, ez, px - other.x - o * ENDS * (float) Math.sin(other.yaw),
                        pz - other.z - o * ENDS * (float) Math.cos(other.yaw), 2 * ROUND);
            }
        }
    }

    private void round(float ex, float ez, float dx, float dz, float r) {
        float far = (float) Math.sqrt(dx * dx + dz * dz);
        if (far < r && far > 1e-4f) {
            off(ex, ez, dx / far, dz / far, r - far);
        }
    }

    /** Off a part of the pier, which begins at the neck. */
    private void box(float ex, float ez, float px, float pz, float half, float to) {
        float nx = Math.clamp(px, -half, half);
        float nz = Math.min(pz, to);
        float dx = px - nx;
        float dz = pz - nz;
        if (dx == 0f && dz == 0f) {
            if (to - pz < half - Math.abs(px)) {
                off(ex, ez, 0f, 1f, to - pz + ROUND);
            } else {
                off(ex, ez, Math.signum(px), 0f, half - Math.abs(px) + ROUND);
            }
        } else {
            round(ex, ez, dx, dz, ROUND);
        }
    }

    /** Pushed off by {@code deep} along (nx, nz), at the place (ex, ez) of the boat. */
    private void off(float ex, float ez, float nx, float nz, float deep) {
        x += nx * deep;
        z += nz * deep;
        // how fast that end comes in: the boat's way and its turning
        float in = (vx + spin * ez) * nx + (vz - spin * ex) * nz;
        if (in < 0f) {
            float arm = ez * nx - ex * nz;
            float push = -1.25f * in / (1f + arm * arm * 0.8f);
            vx += push * nx;
            vz += push * nz;
            spin += push * arm * 0.8f;
            bump = Math.max(bump, -in);
        }
    }
}
