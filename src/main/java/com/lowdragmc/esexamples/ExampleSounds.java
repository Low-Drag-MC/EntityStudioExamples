package com.lowdragmc.esexamples;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** This mod's sound events; the sounds themselves are in {@code assets/es_examples/sounds.json}. */
public final class ExampleSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ESExamples.MOD_ID);

    /** {@link #ENGINE}'s id, for what names a sound by its id (an audio component). */
    public static final String ENGINE_ID = ESExamples.MOD_ID + ":vehicle.engine";

    /** A car's engine running, a loop whose pitch the car turns with its revs. */
    public static final Supplier<SoundEvent> ENGINE = SOUNDS.register(
            "vehicle.engine", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.parse(ENGINE_ID)));

    private ExampleSounds() {}

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
