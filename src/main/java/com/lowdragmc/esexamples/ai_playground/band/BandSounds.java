package com.lowdragmc.esexamples.ai_playground.band;

import com.lowdragmc.esexamples.ai_playground.band.rules.Part;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The example's sound events; the sounds are made by {@code tools/ai_playground/band/music/}. */
public final class BandSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, BandExample.NS);
    private static final Map<String, Supplier<SoundEvent>> EVENTS = new HashMap<>();

    static {
        for (String song : Songs.IDS) {
            for (Part part : Part.values()) {
                add(track(song, part));
            }
            add(preview(song));
        }
        List.of("combo", "crowd_boo", "crowd_cheer", "crowd_loop", "curtain", "hit1", "hit2", "hit3", "hit4", "miss",
                "spotlight", "star", "ui_pick", "ui_start").forEach(BandSounds::add);
    }

    private BandSounds() {}

    private static void add(String name) {
        EVENTS.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(BandExample.id(name))));
    }

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    /** The event of the name it has in {@code sounds.json}. */
    public static SoundEvent of(String name) {
        return EVENTS.get(name).get();
    }

    /** What {@code part} plays in {@code song}. */
    public static String track(String song, Part part) {
        return song + "_" + part.id();
    }

    /** A few bars of {@code song} to choose it by. */
    public static String preview(String song) {
        return song + "_preview";
    }
}
