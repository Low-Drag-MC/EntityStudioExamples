package com.lowdragmc.esexamples.cinderfall;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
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

    /**
     * Minecraft's punch taken away while the blade is in the main hand: its blows are its moves' ({@link BladeMoves}),
     * whose keys keep Minecraft's attack from being made at all; this is for an attack the server is sent all the same.
     */
    static final AttributeModifier NO_PUNCH = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "zuijin_no_punch"),
            -1.0,
            AttributeModifier.Operation.ADD_VALUE);

    /** The same for the bow: its arrows are what hurt, its limbs strike nobody. */
    static final AttributeModifier NO_BOW_PUNCH = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "xingqi_no_punch"),
            -1.0,
            AttributeModifier.Operation.ADD_VALUE);

    /** The blade ZuiJin. */
    public static final DeferredHolder<Item, Item> ZUIJIN = ITEMS.register(
            "zuijin",
            () -> new Item(new Item.Properties()
                    .stacksTo(1)
                    .attributes(ItemAttributeModifiers.builder()
                            .add(Attributes.ATTACK_DAMAGE, NO_PUNCH, EquipmentSlotGroup.MAINHAND)
                            .build())));

    /** The bow Xingqi. */
    public static final DeferredHolder<Item, Item> XINGQI = ITEMS.register(
            "xingqi",
            () -> new Item(new Item.Properties()
                    .stacksTo(1)
                    .attributes(ItemAttributeModifiers.builder()
                            .add(Attributes.ATTACK_DAMAGE, NO_BOW_PUNCH, EquipmentSlotGroup.MAINHAND)
                            .build())));

    private CinderfallItems() {}

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() == CreativeModeTabs.COMBAT) {
                event.accept(ZUIJIN.get());
                event.accept(XINGQI.get());
            }
        });
    }
}
