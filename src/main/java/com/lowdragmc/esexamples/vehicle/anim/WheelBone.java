package com.lowdragmc.esexamples.vehicle.anim;

import com.lowdragmc.entitystudio.core.animgraph.control.SettingsRowCodec;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;

/**
 * One row of the Wheel Controller: a bone, and the wheel of the car's movement it follows. UE's
 * {@code FWheelSimulationData}, which names the bone and the wheel the same way.
 */
public final class WheelBone {

    @Configurable(name = "es_examples_vehicle.wheel_controller.bone", tips = "es_examples_vehicle.wheel_controller.bone.tips")
    public BoneName bone = BoneName.EMPTY;

    /** Which wheel of the car's movement, counted from 0 in the order its wheels are listed. */
    @Configurable(name = "es_examples_vehicle.wheel_controller.wheel", tips = "es_examples_vehicle.wheel_controller.wheel.tips")
    public int wheel;

    /**
     * Whether the bone turns about the axle. Off for what is steered and sprung with a wheel but does not roll with
     * it, as a brake caliper: UE moves one bone per wheel, and has the caliper out of the car's model or rigged under
     * a bone that does not turn.
     */
    @Configurable(name = "es_examples_vehicle.wheel_controller.spin", tips = "es_examples_vehicle.wheel_controller.spin.tips")
    public boolean spin = true;

    public WheelBone() {}

    public WheelBone(String bone, int wheel, boolean spin) {
        this.bone = BoneName.of(bone);
        this.wheel = wheel;
        this.spin = spin;
    }

    public static WheelBone parse(String text) {
        return SettingsRowCodec.parse(text, new WheelBone());
    }

    public static String write(WheelBone row) {
        return SettingsRowCodec.write(row);
    }
}
