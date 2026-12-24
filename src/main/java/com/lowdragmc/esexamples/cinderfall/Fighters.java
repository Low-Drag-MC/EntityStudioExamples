package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

/**
 * What fighting with the example's weapons gives a player, whichever of them is in the hand: stamina ({@link Stamina}),
 * and its health, hunger and stamina as bars in place of Minecraft's hearts. A prefab worn on a mount of its own, for as
 * long as a weapon is carried in the hotbar or a hand and the body is the built-in player's: so the stamina spent with
 * one weapon is still spent with the next.
 *
 * <p>Looked at when what is carried changes, as the player's inventory tells its listeners, and when {@link HeldWeapons}
 * looks: what is worn changed, or the player came into the game. Server side; the mount replicates by itself.
 */
public final class Fighters {

    public static final String MOUNT = "fighter";

    public static final ResourceLocation FIGHTER =
            ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "fighter");

    /** The interface its HUD component names, built in code on the client. */
    public static final String HUD = CinderfallExample.NS + ":fighter_hud";

    private Fighters() {}

    /** Hears {@code player}'s hotbar and hands change, for as long as this player object lasts. */
    static void watch(Player player) {
        player.inventoryMenu.addSlotListener(new ContainerListener() {
            @Override
            public void slotChanged(AbstractContainerMenu menu, int slot, ItemStack stack) {
                // the off hand's slot is one of them here
                if (InventoryMenu.isHotbarSlot(slot)) {
                    sync(player);
                }
            }

            @Override
            public void dataChanged(AbstractContainerMenu menu, int slot, int value) {}
        });
    }

    /** Puts on or takes off the fighter so that it matches what {@code player} carries and wears. Server side. */
    public static void sync(Player player) {
        if (player.level().isClientSide()) {
            return;
        }
        IESEntity body = IESEntity.of(player);
        ESMount worn = body.esMount(MOUNT);
        boolean ours = worn != null && worn.prefab().equals(FIGHTER);
        boolean wanted = HeldWeapons.wearsTheBuiltInPlayer(body) && carriesAWeapon(player.getInventory());
        if (wanted && worn == null) {
            body.addESMount(new ESMount(MOUNT, FIGHTER, ESMountFlags.ADDITIVE));
        } else if (!wanted && ours) {
            body.removeESMount(MOUNT);
        }
    }

    private static boolean carriesAWeapon(Inventory inventory) {
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (HeldWeapons.isWeapon(inventory.items.get(slot))) {
                return true;
            }
        }
        return inventory.offhand.stream().anyMatch(HeldWeapons::isWeapon);
    }
}
