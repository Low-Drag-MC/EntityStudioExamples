package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.client.prefab.UIProviders;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.Parts;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/** The client's part of the game. */
public final class ColossusClient {

    private static int ticks;

    private ColossusClient() {}

    public static void init(IEventBus modBus) {
        ColossusExample.countTicksBy(() -> ticks);
        ArenaComponent.looks = Looks::new;
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(
                () -> UIProviders.register(Parts.HUD.toString(), ColossusHud::build)));
        // before anything else of the tick: the arena's clock runs by it
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientTickEvent.Pre.class, event -> {
            if (!Minecraft.getInstance().isPaused()) {
                ticks++;
            }
        });
        // the valley has its own music
        NeoForge.EVENT_BUS.addListener(SelectMusicEvent.class, event -> {
            Player player = Minecraft.getInstance().player;
            if (player != null && mover(player) != null) {
                event.overrideMusic(null);
            }
        });
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, event -> {
            if (!Minecraft.getInstance().isPaused()) {
                Eye.frame(event.getPartialTick().getRealtimeDeltaTicks() / 20f, event.getPartialTick().getGameTimeDeltaPartialTick(true));
            }
        });
    }

    /** What moves {@code player} in an arena, or null when they are in none. */
    @Nullable
    public static ClimberMovement mover(Player player) {
        return ESEntityRuntime.drivingMover(player) instanceof ClimberMovement mover ? mover : null;
    }
}
