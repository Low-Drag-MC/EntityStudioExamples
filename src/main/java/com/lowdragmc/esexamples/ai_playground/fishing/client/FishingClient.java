package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.client.prefab.UIProviders;
import com.lowdragmc.esexamples.ai_playground.fishing.BottleComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.KitComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The game on a client: which look goes with which component, and what of Minecraft's own events it has to hear. */
public final class FishingClient {

    private FishingClient() {}

    public static void init(IEventBus modBus) {
        BottleComponent.views = SeaView::new;
        KitComponent.views = Angling::new;
        modBus.addListener(
                FMLClientSetupEvent.class, event -> event.enqueueWork(() -> UIProviders.register(Parts.HUD, Hud::build)));
        IEventBus bus = NeoForge.EVENT_BUS;
        Night.register(bus);
        Riders.register(bus);
        bus.addListener(EventPriority.LOWEST, ClientTickEvent.Post.class, event -> {
            SeaView view = Minecraft.getInstance().player == null ? null : SeaView.mine();
            if (view != null) {
                view.afterTick();
            }
        });
        // the bottle has its own music
        bus.addListener(SelectMusicEvent.class, event -> {
            if (Night.inside() != null) {
                event.overrideMusic(null);
            }
        });
        // EntityStudio takes the wheel from the hotbar; what it does instead is heard here
        bus.addListener(EventPriority.HIGH, InputEvent.MouseScrollingEvent.class, event -> {
            Angling mine = Angling.mine();
            if (mine != null && mine.turns(event.getScrollDeltaY())) {
                event.setCanceled(true);
            }
        });
    }
}
