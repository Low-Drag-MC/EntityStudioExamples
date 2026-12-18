package com.lowdragmc.esexamples.cinderfall;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The weapons as items. An item is only what the hand holds: what it looks like held and how the body moves with it
 * is the prefab {@link HeldWeapons} puts on for it, so the item model is drawn in the inventory and in first person
 * only (its third-person scale is zero).
 */
public final class CinderfallItems {

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, CinderfallExample.NS);

    /** The blade ZuiJin. */
    public static final DeferredHolder<Item, Item> ZUIJIN =
            ITEMS.register("zuijin", () -> new Item(new Item.Properties().stacksTo(1)));

    private CinderfallItems() {}

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() == CreativeModeTabs.COMBAT) {
                event.accept(ZUIJIN.get());
            }
        });
    }
}
