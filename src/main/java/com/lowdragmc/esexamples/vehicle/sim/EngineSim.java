package com.lowdragmc.esexamples.vehicle.sim;

/**
 * The engine: its speed follows the wheels while in gear and revs freely against its own inertia out of gear, never
 * dropping below idle; its torque comes from the torque curve at its current speed.
 *
 * @implNote Unreal {@code FSimpleEngineSim} (EngineSystem.cpp:29-76, EngineSystem.h:52-166). The engine is always
 *     started: nothing in the vehicle stops it.
 */
public final class EngineSim {

    private EngineSim() {}

    /**
     * Tells the engine whether it is coupled to the wheels and, if it is, the speed they turn it at.
     *
     * @implNote {@code SetEngineRPM}, EngineSystem.h:85-92.
     */
    public static void setEngineRPM(VehicleEngineSettings e, VehicleState st, boolean freeRunning, double rpm) {
        st.engineFreeRunning = freeRunning;
        if (!freeRunning) {
            double clamped = Math.max(e.engineIdleRPM, Math.min(e.maxRPM, Math.abs(rpm)));
            st.engineTargetSpeed = rpmToOmega(clamped);
        }
    }

    /** {@code SetThrottle}: clamped to 0..1. */
    public static void setThrottle(VehicleState st, double throttle) {
        st.engineThrottle = Math.max(0, Math.min(1, throttle));
    }

    /**
     * Full-throttle torque at {@code rpm}: none at the rev limit, otherwise the curve's share of the max torque, read
     * with the speed held between idle and the limit when {@code limitToIdle}.
     *
     * @param torqueGraph the torque curve as {@link Curves#normalised} samples it over 0..max RPM
     * @implNote {@code GetTorqueFromRPM}, EngineSystem.cpp:29-42.
     */
    public static double torqueFromRPM(VehicleEngineSettings e, float[] torqueGraph, double rpm, boolean limitToIdle) {
        if (Math.abs(rpm - e.maxRPM) < 1 || e.maxRPM == 0) {
            return 0;
        }
        if (limitToIdle) {
            rpm = Math.max(e.engineIdleRPM, Math.min(e.maxRPM, rpm));
        }
        return Curves.normalisedValue(torqueGraph, rpm, e.maxRPM, e.maxTorque);
    }

    /** Torque the engine makes now: throttle times the curve at the current RPM. {@code GetEngineTorque}. */
    public static double engineTorque(VehicleEngineSettings e, float[] torqueGraph, VehicleState st) {
        return st.engineThrottle * torqueFromRPM(e, torqueGraph, st.engineRPM, true);
    }

    /** @implNote {@code Simulate}, EngineSystem.cpp:44-76. */
    public static void simulate(VehicleEngineSettings e, float[] torqueGraph, VehicleState st, double dt) {
        double idleSpeed = rpmToOmega(e.engineIdleRPM);
        double maxSpeed = rpmToOmega(e.maxRPM);
        if (st.engineFreeRunning) {
            st.engineOmega += engineTorque(e, torqueGraph, st) * dt / e.engineRevUpMOI;
            if (maxSpeed > 0) {
                double x = (st.engineOmega - 0.5 * idleSpeed) / maxSpeed;
                st.engineOmega -= e.engineRevDownRate * x * x * dt;
            }
        } else {
            st.engineOmega += (st.engineTargetSpeed - st.engineOmega) * 4.0 * dt;
        }
        if (st.engineOmega < idleSpeed) {
            st.engineOmega = idleSpeed;
        }
        st.engineRPM = omegaToRPM(st.engineOmega);
    }

    public static double rpmToOmega(double rpm) {
        return rpm * Math.PI / 30.0;
    }

    public static double omegaToRPM(double omega) {
        return omega * 30.0 / Math.PI;
    }
}
