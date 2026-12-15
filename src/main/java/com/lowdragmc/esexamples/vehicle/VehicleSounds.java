package com.lowdragmc.esexamples.vehicle;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The car's sound events; the sounds themselves are in {@code assets/es_examples_vehicle/sounds.json}. */
public final class VehicleSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, VehicleExample.NS);

    /** {@link #ENGINE}'s id, for what names a sound by its id (an audio component). */
    public static final String ENGINE_ID = VehicleExample.NS + ":engine";

    /** A car's engine running, a loop whose pitch the car turns with its revs. */
    public static final Supplier<SoundEvent> ENGINE = SOUNDS.register(
            "engine", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.parse(ENGINE_ID)));

    private VehicleSounds() {}

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
