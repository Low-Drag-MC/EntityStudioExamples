package com.lowdragmc.esexamples.ai_playground.shop;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The example's sound events; the sounds are made by {@code tools/ai_playground/shop/sounds.py}. */
public final class ShopSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ShopExample.NS);
    private static final Map<String, Supplier<SoundEvent>> EVENTS = new HashMap<>();

    static {
        for (String name : List.of(
                "talk", "hoot_greet", "hoot_think", "hoot_laugh", "hoot_pleased", "hoot_offended", "hoot_shock", "screech",
                "hoot_sleep", "beak_clack", "hoot_sad", "talon_step", "wing_flap", "take_off", "land", "ruffle", "puff",
                "whoosh_dive", "grab", "door_chime", "counter_bell", "goods_take", "goods_put", "goods_turn", "coins",
                "coins_big", "paper", "stamp", "sign_flip", "candle_out", "trough_splash", "drip", "heart_beat", "noticed",
                "safe", "errand_begin", "got_one", "errand_won", "errand_lost", "star1", "star2", "star3", "ui_hover",
                "ui_click", "ui_offer", "ambience", "music_shop", "music_chase")) {
            EVENTS.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ShopExample.id(name))));
        }
    }

    private ShopSounds() {}

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    /** The event of the name it has in {@code sounds.json}. */
    public static SoundEvent of(String name) {
        return EVENTS.get(name).get();
    }
}
