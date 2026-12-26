package com.lowdragmc.esexamples.ai_playground.claw;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The example's sound events. */
public final class ClawSounds {

    /** Every name the example plays. */
    public static final List<String> NAMES = List.of(
            "coin", "motor", "drop", "close", "gripped", "slipped", "empty", "release", "won", "double", "pays", "nudge", "tilt",
            "happening", "refill", "big", "beat", "clap", "misclap", "placed", "sold", "full", "broke", "anew", "surprise", "slurp",
            "squeak", "throw", "catch", "land", "ui", "look", "proud", "sulk", "pot_loop", "music", "music_big_loop");

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ClawExample.NS);
    private static final Map<String, Supplier<SoundEvent>> EVENTS = new HashMap<>();

    static {
        for (String name : NAMES) {
            EVENTS.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ClawExample.id(name))));
        }
    }

    private ClawSounds() {}

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    /** The event of the name it has in {@code sounds.json}. */
    public static SoundEvent of(String name) {
        return EVENTS.get(name).get();
    }
}
