package com.lowdragmc.esexamples.ai_playground.colossus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The game's sounds: which files play for each is {@code sounds.json}'s. */
public final class ColossusSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ColossusExample.NS);
    private static final Map<String, Supplier<SoundEvent>> EVENTS = new HashMap<>();

    static {
        for (String name : List.of(
                // the giant
                "step", "stomp", "heave", "slam", "pull_free", "sweep", "swat", "rock_pick", "rock_throw", "rock_land",
                "shake", "roar", "groan", "knee", "wake", "fall", "lies_down", "breath", "creak_loop",
                // whoever climbs it
                "grab", "hop", "slip", "roll", "land", "hurt", "raise", "plunge", "clang", "seal_breaks", "tired",
                "struck_down", "won", "climb", "wind_high_loop", "seal_hum_loop",
                // the valley
                "bloom", "valley_loop", "music_still", "music_awake", "music_climb", "music_last", "music_rest")) {
            EVENTS.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ColossusExample.id(name))));
        }
    }

    private ColossusSounds() {}

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    public static SoundEvent of(String name) {
        return EVENTS.get(name).get();
    }
}
