package com.lowdragmc.esexamples.vehicle.sim;

/**
 * The response curve applied to a smoothed input before the physics reads it.
 *
 * @implNote Unreal {@code EInputFunctionType}; {@code FVehicleInputRateConfig::CalcControlFunction}
 *     (ChaosVehicleMovementComponent.h:415-450).
 */
public enum InputCurve {
    LINEAR,
    /** Squared with the sign kept: finer control near the centre. */
    SQUARED,
    /** The input rate's own curve, read at the input's magnitude. */
    CUSTOM
}
