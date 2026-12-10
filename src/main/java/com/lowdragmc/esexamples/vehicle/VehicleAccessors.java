package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.esexamples.vehicle.sim.AerofoilSetup;
import com.lowdragmc.esexamples.vehicle.sim.ThrusterSetup;
import com.lowdragmc.esexamples.vehicle.sim.WheelSetup;
import com.lowdragmc.lowdraglib2.syncdata.AccessorRegistries;
import com.lowdragmc.lowdraglib2.syncdata.accessor.direct.CustomDirectAccessor;
import com.lowdragmc.lowdraglib2.utils.PersistedParser;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.network.codec.ByteBufCodecs;

/**
 * How the car's list elements are saved: a wheel, a wing, a thruster, each by its own {@code @Configurable} fields. A
 * list of a class LDLib2 has no saver for would not be saved at all, so these go in before anything is loaded.
 */
public final class VehicleAccessors {

    private VehicleAccessors() {}

    public static void register() {
        register(WheelSetup.class, WheelSetup::new, WheelSetup::copy);
        register(AerofoilSetup.class, AerofoilSetup::new, AerofoilSetup::copy);
        register(ThrusterSetup.class, ThrusterSetup::new, ThrusterSetup::copy);
    }

    private static <T> void register(Class<T> type, Supplier<T> create, UnaryOperator<T> copy) {
        Codec<T> codec = PersistedParser.createCodec(create);
        AccessorRegistries.registerAccessor(
                CustomDirectAccessor.builder(type)
                        .codec(codec)
                        .streamCodec(ByteBufCodecs.fromCodec(codec))
                        // edited in place by the Inspector, so what was last seen is a copy
                        .copyMark(value -> value == null ? null : copy.apply(value))
                        .build(),
                100);
    }
}
