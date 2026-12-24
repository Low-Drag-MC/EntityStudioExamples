package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * What fighting with the example's weapons gives a player, whichever of them is in the hand: stamina ({@link Stamina}),
 * and its health, hunger and stamina as bars in place of Minecraft's hearts. A prefab worn on a mount of its own, from
 * the first weapon drawn until none has been carried for a while ({@link FighterComponent}): so the stamina spent with
 * one weapon is still spent with the next, and with the same one put down and picked up again.
 *
 * <p>Server side; the mount replicates by itself.
 */
public final class Fighters {

    public static final String MOUNT = "fighter";

    public static final ResourceLocation FIGHTER =
            ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "fighter");

    /** The interface its HUD component names, built in code on the client. */
    public static final String HUD = CinderfallExample.NS + ":fighter_hud";

    /** The share of a full health a single blow takes to be a heavy one, heard as such. */
    private static final float HEAVY_BLOW = 0.35f;

    private Fighters() {}

    static void register(IEventBus bus) {
        bus.addListener(LivingDamageEvent.Post.class, event -> {
            LivingEntity struck = event.getEntity();
            if (event.getNewDamage() >= HEAVY_BLOW * struck.getMaxHealth()
                    && event.getSource().getEntity() != null
                    && worn(struck)) {
                struck.level().playSound(null, struck.getX(), struck.getY(0.5), struck.getZ(),
                        CinderfallSounds.event(CinderfallSounds.PLAYER_HURT_HEAVY), SoundSource.PLAYERS);
            }
        });
    }

    private static boolean worn(LivingEntity body) {
        ESMount mount = body instanceof Player ? IESEntity.of(body).esMount(MOUNT) : null;
        return mount != null && mount.prefab().equals(FIGHTER);
    }

    /** Puts the fighter on {@code body}, unless it wears something there already. */
    static void putOn(IESEntity body) {
        if (body.esMount(MOUNT) == null) {
            body.addESMount(new ESMount(MOUNT, FIGHTER, ESMountFlags.ADDITIVE));
        }
    }

    /** Takes it off {@code body}; what else is worn there stays. */
    static void takeOff(IESEntity body) {
        ESMount worn = body.esMount(MOUNT);
        if (worn != null && worn.prefab().equals(FIGHTER)) {
            body.removeESMount(MOUNT);
        }
    }

    /** Whether {@code player} has one of the example's weapons on it, wherever: in the backpack, or held by the mouse. */
    static boolean carriesAWeapon(Player player) {
        return player.getInventory().contains(HeldWeapons::isWeapon)
                || HeldWeapons.isWeapon(player.containerMenu.getCarried());
    }
}
