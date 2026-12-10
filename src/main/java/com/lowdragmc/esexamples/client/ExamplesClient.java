package com.lowdragmc.esexamples.client;

import com.lowdragmc.entitystudio.client.prefab.ComponentIcons;
import com.lowdragmc.esexamples.ExampleTypes;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** The client's half of this mod's setup: how its components look in the editor. */
public final class ExamplesClient {

    private ExamplesClient() {}

    public static void init(IEventBus modBus) {
        // after common setup, which registered the types the icons are for
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> {
            ComponentIcons.register(ExampleTypes.seat, new ItemStackTexture(Items.SADDLE));
        }));
    }
}
