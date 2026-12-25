package com.lowdragmc.esexamples.vehicle.sim;

/**
 * The nitro: while the driver holds it on the accelerator in a forward gear, it empties and pushes the car along; it
 * fills again whenever it does not burn. Run dry, it stays out until it is let go and partly full again.
 *
 * @implNote Not Unreal's: its vehicles have thrusters, which burn for as long as the throttle is held.
 */
public final class NitroSim {

    /** m/s below the top speed over which the push fades out. */
    public static final double FADE_SPEED = 9;

    /** Wheels that must be on the ground: it drives the car along the road, not through the air. */
    private static final int MIN_WHEELS_ON_GROUND = 2;
    /** m/s, so that it does not go off in a car standing still. */
    private static final double MIN_SPEED = 1;

    private static final double PRESSED = 0.01;
    /** Shares of the full boost a second, as it lights and as it dies down. */
    private static final double RISE = 7;

    private static final double FALL = 5;

    private NitroSim() {}

    /** One input update: whether it burns, what is left of it, and how far up the boost is. */
    static void update(VehicleNitroSettings n, VehicleState st, RawInputs raw, double forwardSpeed, double dt) {
        if (!raw.nitro && st.nitroCharge >= n.restartCharge) {
            st.nitroSpent = false;
        }
        boolean braked = raw.parked || raw.handbrake || raw.brake > PRESSED;
        boolean burns = n.enabled
                && raw.nitro
                && !st.nitroSpent
                && !braked
                && raw.throttle >= n.minThrottle
                && forwardSpeed > MIN_SPEED
                && (st.currentGear > 0 || st.targetGear > 0)
                && wheelsOnGround(st) >= MIN_WHEELS_ON_GROUND;
        if (burns) {
            st.nitroCharge = Math.max(0, st.nitroCharge - dt / n.burnSeconds);
            // so near nothing that no tick would show it: seconds of ticks do not add up to the bottle exactly
            if (st.nitroCharge < 1e-6) {
                st.nitroCharge = 0;
                st.nitroSpent = true;
            }
            st.nitroBoost = Math.min(1, st.nitroBoost + dt * RISE);
        } else {
            st.nitroCharge = Math.min(1, st.nitroCharge + dt / n.refillSeconds);
            st.nitroBoost = braked || forwardSpeed < 0 ? 0 : Math.max(0, st.nitroBoost - dt * FALL);
        }
    }

    /** What it pushes the car forward with now, newtons. */
    static double thrust(VehicleNitroSettings n, VehicleState st, double mass) {
        if (st.nitroBoost <= 0 || st.wheelsOnGround < MIN_WHEELS_ON_GROUND || st.forwardSpeed <= 0) {
            return 0;
        }
        double fade = Math.clamp((n.topSpeed - st.forwardSpeed) / FADE_SPEED, 0, 1);
        return n.acceleration * mass * st.nitroBoost * fade;
    }

    /** By the wheels, each of which keeps its contact between ticks; the car's count of them is made anew each step. */
    private static int wheelsOnGround(VehicleState st) {
        int count = 0;
        for (WheelState w : st.wheels) {
            if (w.inContact) {
                count++;
            }
        }
        return count;
    }
}
