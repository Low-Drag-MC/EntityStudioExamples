package com.lowdragmc.esexamples.vehicle.client;

import com.lowdragmc.entitystudio.client.prefab.ComponentIcons;
import com.lowdragmc.esexamples.vehicle.VehicleTypes;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The client's half of the car's setup: how its components look in the editor, the walk up to a car's door, and the view
 * from one.
 */
public final class VehicleClient {

    private VehicleClient() {}

    public static void init(IEventBus modBus) {
        // after common setup, which registered the types the icons are for
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> {
            ComponentIcons.register(VehicleTypes.seat, new ItemStackTexture(Items.SADDLE));
        }));
        NeoForge.EVENT_BUS.addListener(MovementInputUpdateEvent.class, WalkUpInput::onMovementInput);
        RideView.register();
    }
}
