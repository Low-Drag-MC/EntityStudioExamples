package com.lowdragmc.esexamples.cinderfall;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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
    public static final DeferredHolder<Item, Item> ZUIJIN = ITEMS.register("zuijin", () -> new Weapon(NO_PUNCH, 5));

    /** The bow Xingqi. */
    public static final DeferredHolder<Item, Item> XINGQI = ITEMS.register("xingqi", () -> new Weapon(NO_BOW_PUNCH, 6));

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

    /** One whose tooltip says which key does what: {@code <its description>.move.1} and on. */
    private static final class Weapon extends Item {

        private final int moves;

        private Weapon(AttributeModifier noPunch, int moves) {
            super(new Properties()
                    .stacksTo(1)
                    .attributes(ItemAttributeModifiers.builder()
                            .add(Attributes.ATTACK_DAMAGE, noPunch, EquipmentSlotGroup.MAINHAND)
                            .build()
                            .withTooltip(false)));
            this.moves = moves;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            for (int i = 1; i <= moves; i++) {
                tooltip.add(Component.translatable(getDescriptionId() + ".move." + i).withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
