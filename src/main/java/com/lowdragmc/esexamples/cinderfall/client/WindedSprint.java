package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.esexamples.cinderfall.Stamina;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * No running for a player while it is exhausted ({@link Stamina#EXHAUSTED}). Minecraft starts it inside the player's own
 * movement, from the sprint key held or the forward key tapped twice, and asks nobody: so the key reads as up for as
 * long as that movement is worked out, and is as it was right after, with nothing to press again once the body has
 * recovered. A sprint the forward key started all the same ends the same tick, before the server is told of it.
 */
final class WindedSprint {

    /** Whether the sprint key was made to read as up this tick. */
    private static boolean lifted;

    private WindedSprint() {}

    static void register(IEventBus bus) {
        bus.addListener(MovementInputUpdateEvent.class, event -> {
            if (event.getEntity() instanceof LocalPlayer player && mayNotRun(player)) {
                player.setSprinting(false);
                lift(true);
            }
        });
        bus.addListener(PlayerTickEvent.Post.class, event -> {
            if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) {
                return;
            }
            lift(false);
            if (player.isSprinting() && mayNotRun(player)) {
                player.setSprinting(false);
            }
        });
    }

    private static void lift(boolean up) {
        KeyMapping key = Minecraft.getInstance().options.keySprint;
        if (up ? lifted || !key.isDown() : !lifted) {
            return;
        }
        // as a toggle, the key turns over each time it is pressed and lets nothing else change it
        key.setDown(!up || Minecraft.getInstance().options.toggleSprint().get());
        lifted = up;
    }

    private static boolean mayNotRun(LocalPlayer player) {
        AbilitySystemComponent system = AbilitySystems.of(player);
        return system != null && system.hasTag(Stamina.EXHAUSTED) && Stamina.isOnFoot(player);
    }
}
