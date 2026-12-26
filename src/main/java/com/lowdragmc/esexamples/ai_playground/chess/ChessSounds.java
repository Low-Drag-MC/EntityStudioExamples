package com.lowdragmc.esexamples.ai_playground.chess;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The example's sound events; the sounds are made by {@code tools/ai_playground/chess/sounds.py}. */
public final class ChessSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ChessExample.NS);
    private static final Map<String, Supplier<SoundEvent>> EVENTS = new HashMap<>();

    static {
        for (String name : List.of(
                "step_light", "step_heavy", "hoof", "glide", "armour", "draw", "swing", "slash", "bash", "shatter", "rubble",
                "quake", "charge", "levitate", "light_burst", "rise", "promote", "bell_check", "horn_start", "horn_win",
                "horn_draw", "king_falls", "pick", "place", "refuse", "hover", "ambience")) {
            EVENTS.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ChessExample.id(name))));
        }
    }

    private ChessSounds() {}

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    /** The event of the name it has in {@code sounds.json}. */
    public static SoundEvent of(String name) {
        return EVENTS.get(name).get();
    }
}
