package com.lowdragmc.esexamples.vehicle.sim;

/**
 * The gearbox: the selected gear, the neutral gap while shifting, and an automatic box's shift decisions.
 *
 * @implNote Unreal {@code FSimpleTransmissionSim} (TransmissionSystem.cpp:21-100, TransmissionSystem.h:103-223).
 */
public final class TransmissionSim {

    private TransmissionSim() {}

    /** Reverse gears are negative, neutral is 0; out-of-range gears are clamped to the ones that exist. */
    public static int clampGear(VehicleTransmissionSettings t, int gear) {
        return Math.max(-t.reverseGearRatios.size(), Math.min(t.forwardGearRatios.size(), gear));
    }

    /**
     * Selects {@code gear}. A change goes through neutral for the gear change time unless {@code immediate} or that
     * time is 0.
     *
     * @implNote {@code SetGear}, TransmissionSystem.cpp:21-39.
     */
    public static void setGear(VehicleTransmissionSettings t, VehicleState st, int gear, boolean immediate) {
        st.targetGear = clampGear(t, gear);
        if (st.targetGear != st.currentGear) {
            if (immediate || t.gearChangeTime == 0) {
                st.currentGear = st.targetGear;
            } else {
                st.currentGear = 0;
                st.gearChangeTime = t.gearChangeTime;
            }
        }
    }

    /** One gear above the target. {@code ChangeUp}, TransmissionSystem.h:103-106. */
    public static void changeUp(VehicleTransmissionSettings t, VehicleState st) {
        setGear(t, st, st.targetGear + 1, false);
    }

    /** One gear below the target. {@code ChangeDown}, TransmissionSystem.h:109-112. */
    public static void changeDown(VehicleTransmissionSettings t, VehicleState st) {
        setGear(t, st, st.targetGear - 1, false);
    }

    /**
     * Gear ratio times final drive; negative for reverse, 0 in neutral.
     *
     * @implNote {@code GetGearRatio}, TransmissionSystem.cpp:41-57.
     */
    public static double gearRatio(VehicleTransmissionSettings t, int gear) {
        gear = clampGear(t, gear);
        if (gear > 0) {
            return t.forwardGearRatios.get(gear - 1) * (double) t.finalRatio;
        } else if (gear < 0) {
            return -t.reverseGearRatios.get(-gear - 1) * (double) t.finalRatio;
        }
        return 0;
    }

    public static boolean changingGear(VehicleState st) {
        return st.currentGear != st.targetGear;
    }

    /** In neutral or between gears: the engine runs free. {@code IsOutOfGear}, TransmissionSystem.h:170-173. */
    public static boolean outOfGear(VehicleState st) {
        return st.currentGear == 0 || changingGear(st);
    }

    /**
     * An automatic box shifts up at the change-up RPM and down at the change-down RPM (never down into neutral; in
     * reverse "up" and "down" swap so the magnitude follows the RPM), unless already shifting or not allowed to.
     * Then a shift in progress counts down and lands.
     *
     * <p>An automatic box sitting in neutral with the engine at or above the change-up RPM shifts down, into reverse.
     * Unreal does the same; it rarely matters because the input processing puts the car in first as soon as there is
     * throttle.
     *
     * @implNote {@code Simulate}, TransmissionSystem.cpp:59-100.
     */
    public static void simulate(VehicleTransmissionSettings t, VehicleState st, boolean automatic, double dt) {
        if (automatic && !changingGear(st) && st.allowedToChangeGear) {
            if (st.transmissionEngineRPM >= t.changeUpRPM) {
                if (st.currentGear > 0) {
                    changeUp(t, st);
                } else {
                    changeDown(t, st);
                }
            } else if (st.transmissionEngineRPM <= t.changeDownRPM && Math.abs(st.currentGear) > 1) {
                if (st.currentGear > 0) {
                    changeDown(t, st);
                } else {
                    changeUp(t, st);
                }
            }
        }
        if (st.currentGear != st.targetGear) {
            st.gearChangeTime -= dt;
            if (st.gearChangeTime <= 0) {
                st.gearChangeTime = 0;
                st.currentGear = st.targetGear;
            }
        }
    }
}
