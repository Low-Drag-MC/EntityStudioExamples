package com.lowdragmc.esexamples.cinderfall;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The example's sound events; the sounds themselves are in {@code assets/es_examples_cinderfall/sounds.json}. */
public final class CinderfallSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, CinderfallExample.NS);

    /** The breath of a body whose stamina has run out. */
    public static final Supplier<SoundEvent> PLAYER_EXHAUSTED = sound("player.exhausted");
    /** A dodge there is not the stamina for. */
    public static final Supplier<SoundEvent> PLAYER_DENY = sound("player.deny");

    private CinderfallSounds() {}

    /** {@code name}'s id, for what names a sound by its id. */
    public static String id(String name) {
        return CinderfallExample.NS + ":" + name;
    }

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.parse(id(name))));
    }

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
