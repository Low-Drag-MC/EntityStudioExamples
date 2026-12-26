package com.lowdragmc.esexamples.ai_playground.fishing.rules;

/**
 * How a boat lies in the water: up and down, bow and stern, side to side. It has weight, so it comes after the waves and
 * swings on by itself. Every side works this out for itself over the water it shows: it follows from where the boat is.
 */
public final class Rocking {

    private static final float DT = 0.05f;
    /** How far out the water is felt at, along and across. */
    private static final float ALONG = 1.3f;
    private static final float ACROSS = 0.62f;
    /** Its rim: across, up and ahead of its middle, at the bow, the flanks and the stern. */
    private static final float[][] RIM = {
        {0f, 0.47f, 1.55f}, {0.45f, 0.44f, 0.7f}, {-0.45f, 0.44f, 0.7f}, {0.70f, 0.46f, -0.4f}, {-0.70f, 0.46f, -0.4f}, {0.52f, 0.56f, -1.55f},
        {-0.52f, 0.56f, -1.55f}
    };
    /** With its rim nearer to the water than this it is pushed up, and nearer than that it never comes. */
    private static final float SHIPS = 0.26f;
    private static final float LEAST = 0.06f;

    public float y;
    /** Bow up, radians. */
    public float pitch;
    /** The side of x (as it looks along z) down, radians. */
    public float roll;
    private float up;
    private float pitches;
    private float rolls;

    public Rocking set(Rocking o) {
        y = o.y;
        pitch = o.pitch;
        roll = o.roll;
        up = o.up;
        pitches = o.pitches;
        rolls = o.rolls;
        return this;
    }

    /** Lies at once as the water does. */
    public void settle(Hull hull, double tick, float weather) {
        float[] at = felt(hull, tick, weather);
        y = at[0];
        pitch = at[1];
        roll = at[2];
        up = pitches = rolls = 0f;
    }

    private static float[] felt(Hull hull, double tick, float weather) {
        double sin = Math.sin(hull.yaw);
        double cos = Math.cos(hull.yaw);
        float bow = Water.high(hull.x + ALONG * sin, hull.z + ALONG * cos, tick, weather);
        float stern = Water.high(hull.x - ALONG * sin, hull.z - ALONG * cos, tick, weather);
        float right = Water.high(hull.x + ACROSS * cos, hull.z - ACROSS * sin, tick, weather);
        float left = Water.high(hull.x - ACROSS * cos, hull.z + ACROSS * sin, tick, weather);
        return new float[] {
            (bow + stern + right + left) / 4f, (float) Math.atan((bow - stern) / (2 * ALONG)), (float) Math.atan((left - right) / (2 * ACROSS))
        };
    }

    /**
     * One tick over the water of {@code tick}.
     *
     * @param lean what weighs on the side of x, and
     * @param nod on the bow, both about 1 for a grown man there or a strong fish at the line
     */
    public void step(Hull hull, double tick, float weather, float lean, float nod) {
        float[] at = felt(hull, tick, weather);
        // the stroke lifts the bow, the oars coming back let it down
        float heave = hull.stroke >= Hull.DIPS && hull.stroke < Hull.LIFTS ? hull.ahead * 0.35f : 0f;
        up += (30f * (at[0] - y) - 4.2f * up) * DT;
        pitches += (24f * (at[1] - pitch) - 2.6f * pitches - 1.7f * nod + heave) * DT;
        rolls += (17f * (0.8f * at[2] - roll) - 1.5f * rolls + 3.0f * lean - 0.9f * hull.spin * hull.speed() * 0.3f) * DT;
        y += up * DT;
        pitch = Math.clamp(pitch + pitches * DT, -0.6f, 0.6f);
        roll = Math.clamp(roll + rolls * DT, -0.75f, 0.75f);
        // the water does not come over its side, however it is knocked about: it swims up first
        float free = freeboard(hull, tick, weather);
        if (free < SHIPS) {
            up += 90f * (SHIPS - free) * DT;
            y += Math.max(0f, LEAST - free);
        }
    }

    /** How high the lowest place of its rim is over the water there. */
    public float freeboard(Hull hull, double tick, float weather) {
        double sin = Math.sin(hull.yaw);
        double cos = Math.cos(hull.yaw);
        double least = 9;
        for (float[] at : RIM) {
            double high = y + at[1] * Math.cos(pitch) * Math.cos(roll) + at[2] * Math.sin(pitch) - at[0] * Math.sin(roll);
            least = Math.min(least, high - Water.high(hull.x + at[0] * cos + at[2] * sin, hull.z - at[0] * sin + at[2] * cos, tick, weather));
        }
        return (float) least;
    }

    /** Knocked: up, and over to the side of x, in blocks and radians a second. */
    public void knock(float up, float pitch, float roll) {
        this.up += up;
        pitches += pitch;
        rolls += roll;
    }
}
