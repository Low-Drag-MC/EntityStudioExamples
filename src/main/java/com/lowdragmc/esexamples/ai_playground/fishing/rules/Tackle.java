package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import org.joml.Vector3f;

/**
 * What one has thrown: a cork that floats, and the lure hanging under it at the depth one chose. The server and the client
 * of who threw it do the same steps from the same throw, so one's own cork flies at once.
 */
public final class Tackle {

    public enum State {
        /** At the rod. */
        HOME,
        FLIES,
        /** The cork floats, the lure hangs. */
        SWIMS,
        /** A fish has it: see {@link Fight}. */
        FAST,
        /** Torn off: a new one is being tied on. */
        GONE
    }

    private static final float DT = 0.05f;
    private static final float GRAVITY = 18f;
    /** The slowest and the fastest throw, blocks a second. */
    private static final float SOFT = 6f;
    private static final float HARD = 17f;
    /** Ticks to tie on a new lure. */
    public static final int TIES = 60;
    /** The lure hangs at least so deep. */
    public static final float SHALLOW = 0.4f;
    private static final float HOME_AT = 2.4f;

    public State state = State.HOME;
    public LureKind lure = LureKind.BEAD;
    /** The cork. */
    public final Vector3f cork = new Vector3f();
    public final Vector3f way = new Vector3f();
    /** How deep the lure is to hang, and how deep it does by now. */
    public float depth = 1.6f;
    public float hangs;
    /** The lure is behind the cork as it is drawn along, and swings back. */
    public final Vector3f trails = new Vector3f();
    /** How much the lure dances, 0 to 1. */
    public float dance;
    /** Ticks in this state. */
    public int since;
    /** How bright the lamp on the line is, 0 to 3. */
    public int lamp;

    public void become(State next) {
        state = next;
        since = 0;
        dance = 0f;
    }

    /**
     * @param power 0 to 1
     * @param dx,dy,dz where one looks
     */
    public void cast(Vector3f tip, float dx, float dy, float dz, float power) {
        become(State.FLIES);
        cork.set(tip);
        float fast = SOFT + (HARD - SOFT) * Math.clamp(power, 0f, 1f);
        // thrown a little over where one looks, and never down at one's feet
        way.set(dx, Math.max(dy, -0.35f) + 0.32f, dz).normalize(fast);
        hangs = 0f;
        trails.zero();
    }

    /** Where the lure is. */
    public Vector3f lureAt(Vector3f to) {
        return to.set(cork.x + trails.x, cork.y - hangs, cork.z + trails.z);
    }

    /** One twitch of the rod. */
    public void twitch() {
        if (state == State.SWIMS) {
            dance = Math.min(1f, dance + 0.5f);
        }
    }

    /**
     * One tick, while no fish has it.
     *
     * @param draws blocks a second it is drawn in, or 0
     * @param line how much line there is, blocks
     * @return whether it fell into the water with this step
     */
    public boolean step(Vector3f tip, float draws, float line, double tick, float weather) {
        since++;
        dance = Math.max(0f, dance - DT * 0.7f);
        switch (state) {
            case FLIES -> {
                way.y -= GRAVITY * DT;
                way.mul(0.992f);
                cork.fma(DT, way);
                float far = cork.distance(tip);
                if (far > line) {
                    // the line is all out: it stops the cork
                    cork.sub(tip).mul(line / far).add(tip);
                    way.mul(0.2f, 1f, 0.2f);
                }
                keepIn();
                if (Bottle.onPier(cork.x, cork.z, 0f) && cork.y < Bottle.DECK + 0.1f || since > 80) {
                    become(State.HOME);
                    return false;
                }
                if (cork.y <= Water.high(cork.x, cork.z, tick, weather)) {
                    become(State.SWIMS);
                    way.mul(0.25f, 0f, 0.25f);
                    return true;
                }
            }
            case SWIMS -> {
                float dx = tip.x - cork.x;
                float dz = tip.z - cork.z;
                float far = Math.max(1e-3f, (float) Math.sqrt(dx * dx + dz * dz));
                float pull = draws;
                if (far > line) {
                    pull = Math.max(pull, (far - line) * 4f);
                }
                way.x += (dx / far * pull - way.x) * 0.25f;
                way.z += (dz / far * pull - way.z) * 0.25f;
                cork.x += way.x * DT;
                cork.z += way.z * DT;
                keepIn();
                cork.y = Water.high(cork.x, cork.z, tick, weather);
                float deepest = Math.max(SHALLOW, cork.y - Bottle.bed(cork.x, cork.z) - 0.35f);
                float to = Math.min(depth, deepest);
                hangs += Math.clamp(to - hangs, -3.2f * DT, lure.sinks * DT);
                // drawn along it comes after, and it jumps as one twitches
                float hop = dance * 0.22f * (float) Math.sin(tick * 0.9);
                trails.x += (-way.x * 0.22f * hangs / (1f + 0.3f * hangs) + hop - trails.x) * 0.15f;
                trails.z += (-way.z * 0.22f * hangs / (1f + 0.3f * hangs) - hop - trails.z) * 0.15f;
                if (far < HOME_AT && draws > 0f) {
                    become(State.HOME);
                }
            }
            case GONE -> {
                if (since >= TIES) {
                    become(State.HOME);
                }
            }
            default -> {
            }
        }
        return false;
    }

    private void keepIn() {
        float r = Bottle.radius(cork.z) - 0.5f;
        float up = Math.max(0f, cork.y);
        float half = (float) Math.sqrt(Math.max(0.1f, r * r - up * up));
        if (Math.abs(cork.x) > half) {
            cork.x = Math.signum(cork.x) * half;
            way.x *= -0.2f;
        }
        if (cork.z > Bottle.END - 1.4f) {
            cork.z = Bottle.END - 1.4f;
            way.z *= -0.2f;
        }
        if (cork.y > r * 0.95f) {
            cork.y = r * 0.95f;
            way.y = Math.min(way.y, 0f);
        }
        if (state == State.SWIMS) {
            float x = cork.x - Bottle.STACK.b().x;
            float z = cork.z - Bottle.STACK.b().z;
            float far = (float) Math.sqrt(x * x + z * z);
            float least = Bottle.STACK.r() + 0.15f;
            if (far < least && far > 1e-3f) {
                cork.x += x / far * (least - far);
                cork.z += z / far * (least - far);
            }
        }
    }
}
