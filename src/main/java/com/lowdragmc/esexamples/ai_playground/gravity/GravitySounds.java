package com.lowdragmc.esexamples.ai_playground.gravity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The example's sound events; the sounds are made by {@code tools/ai_playground/gravity/sound/}. */
public final class GravitySounds {

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, GravityExample.NS);
    private static final Map<String, Supplier<SoundEvent>> EVENTS = new HashMap<>();

    static {
        List.of(
                "barrel", "charged", "clear", "count", "crack", "crate", "down", "draw_orb", "draw_pulse",
                "draw_tether", "firework", "fuse_loop", "gravity_kill", "gust_loop", "heal", "hit", "hurt", "jump", "kill",
                "land", "landed", "lost", "music_calm", "music_danger", "music_fight", "orb", "orb_burst",
                "orb_ready", "panel", "pulse", "pulse_hit", "rise", "room_loop", "scald", "shards", "smash", "spit", "step",
                "strike", "teapot_loop", "teapot_smash", "tether_loop", "tether_miss", "tether_take", "tether_throw",
                "tumble", "turn", "urn_crack", "urn_roar", "urn_slam", "urn_smash", "urn_step", "wave", "whistle", "windup",
                "won")
                .forEach(name -> EVENTS.put(
                        name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(GravityExample.id(name)))));
    }

    private GravitySounds() {}

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    /** The event of the name it has in {@code sounds.json}. */
    public static SoundEvent of(String name) {
        return EVENTS.get(name).get();
    }
}
