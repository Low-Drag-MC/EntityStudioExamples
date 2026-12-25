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

    /** A car's engine running, a loop whose pitch the car turns with its revs. */
    public static final Supplier<SoundEvent> ENGINE = sound("engine");

    /** The nitro lighting, burning (a loop) and going out. */
    public static final Supplier<SoundEvent> NITRO_LIGHT = sound("nitro.light");

    public static final Supplier<SoundEvent> NITRO_BURN = sound("nitro.burn");
    public static final Supplier<SoundEvent> NITRO_OUT = sound("nitro.out");

    /** The body grinding along something (a loop), and running into it. */
    public static final Supplier<SoundEvent> SCRAPE = sound("body.scrape");

    public static final Supplier<SoundEvent> CRASH = sound("body.crash");

    private VehicleSounds() {}

    private static Supplier<SoundEvent> sound(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(VehicleExample.NS, name);
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
