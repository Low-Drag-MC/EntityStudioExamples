package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.curve.RichCurve;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;

/**
 * How fast one control input may follow the player and the curve it goes through before the physics reads it.
 *
 * @implNote Unreal {@code FVehicleInputRateConfig} (ChaosVehicleMovementComponent.h:369-450).
 */
public final class InputRate {

    @Configurable(name = "es_examples.vehicle.input_rate.rise_rate",
            tips = "es_examples.vehicle.input_rate.rise_rate.tips")
    @ConfigNumber(range = {0, 1000}, wheel = 0.5)
    public float riseRate = 5f;

    @Configurable(name = "es_examples.vehicle.input_rate.fall_rate",
            tips = "es_examples.vehicle.input_rate.fall_rate.tips")
    @ConfigNumber(range = {0, 1000}, wheel = 0.5)
    public float fallRate = 5f;

    @Configurable(name = "es_examples.vehicle.input_rate.curve", tips = "es_examples.vehicle.input_rate.curve.tips")
    public InputCurve curve = InputCurve.LINEAR;

    /** Read when {@link #curve} is {@link InputCurve#CUSTOM}: input magnitude 0..1 to output 0..1. */
    @Configurable(name = "es_examples.vehicle.input_rate.custom_curve",
            tips = "es_examples.vehicle.input_rate.custom_curve.tips")
    public RichCurve customCurve = new RichCurve();

    public InputRate() {}

    public InputRate(float riseRate, float fallRate, InputCurve curve) {
        this.riseRate = riseRate;
        this.fallRate = fallRate;
        this.curve = curve;
    }

    /**
     * Moves {@code current} toward {@code target} by at most the rise rate (growing in magnitude, or leaving zero) or
     * the fall rate (anything else) times {@code dt}.
     *
     * @implNote {@code InterpInputValue}, ChaosVehicleMovementComponent.h:401-413.
     */
    public double interp(double dt, double current, double target) {
        double delta = target - current;
        boolean rising = ((delta > 0) == (current > 0)) || (delta != 0 && current == 0);
        double max = dt * (rising ? riseRate : fallRate);
        return current + Math.max(-max, Math.min(max, delta));
    }

    /**
     * The value the physics reads for a smoothed input.
     *
     * @implNote {@code CalcControlFunction}, ChaosVehicleMovementComponent.h:415-450. An empty custom curve passes the
     *     input through, as Unreal does.
     */
    public double apply(double value) {
        return switch (curve) {
            case CUSTOM -> {
                if (customCurve.isEmpty()) {
                    yield value;
                }
                double out = Math.max(0, Math.min(1, customCurve.eval((float) Math.abs(value))));
                yield value < 0 ? -out : out;
            }
            case SQUARED -> value < 0 ? -value * value : value * value;
            case LINEAR -> value;
        };
    }

    public void copyFrom(InputRate other) {
        riseRate = other.riseRate;
        fallRate = other.fallRate;
        curve = other.curve;
        customCurve.set(other.customCurve);
    }
}
