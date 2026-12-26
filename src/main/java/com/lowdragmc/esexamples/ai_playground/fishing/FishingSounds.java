package com.lowdragmc.esexamples.ai_playground.fishing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The example's sound events. */
public final class FishingSounds {

    /** Every name the example plays. */
    public static final List<String> NAMES = List.of(
            "cast", "plop", "nibble", "bite", "scared", "spat", "hooked", "leaps", "falls", "snaps", "catch", "new_kind", "record", "flops", "lure",
            "stroke", "bump", "splash", "wade", "inks", "weighed", "bought", "page", "click", "clicks",
            "storm_comes", "thunder", "roars", "aims", "rams", "misses", "dives", "breach", "crash", "sinks", "plucked", "gives", "dawn", "broke", "won",
            "reel_loop", "run_loop", "strain_loop", "lap_loop", "waves_loop", "rain_loop", "wind_loop", "lamp_loop", "light_loop",
            "music", "music_storm", "music_dawn");

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, FishingExample.NS);
    private static final Map<String, Supplier<SoundEvent>> EVENTS = new HashMap<>();

    static {
        for (String name : NAMES) {
            EVENTS.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(FishingExample.id(name))));
        }
    }

    private FishingSounds() {}

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    /** The event of the name it has in {@code sounds.json}. */
    public static SoundEvent of(String name) {
        return EVENTS.get(name).get();
    }
}
