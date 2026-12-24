package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.preload.ESPreload;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A weapon's prefab worn while its item is in the main hand of a player wearing the built-in player: put on as the
 * item comes into the hand, taken off as it leaves, so changing the held item changes the weapon. Server side; the
 * mount replicates by itself.
 *
 * <p>Looked at when either side changes, both told by an event whatever changed them — a slot picked, a command, a
 * death, another mod: the hand by NeoForge's {@link LivingEquipmentChangeEvent}, the body by EntityStudio's
 * {@code es:entity/mount_changed}. The body counts because a weapon is made for the built-in player's skeleton and
 * layers; on anything else its rig would stand at rest beside the player. And once as a player comes into the game,
 * logged in or respawned, which no change reports: a respawned player is a new object, what it holds and wears carried
 * over rather than changed.
 *
 * <p>One mount, {@link #MOUNT}, for every weapon: a second weapon replaces the first rather than being worn beside it.
 * Something else worn on that mount (put on by a command, another mod) is left alone unless a weapon of ours replaces
 * it.
 *
 * <p>All else a weapon does to its wearer is its prefab's: how the body faces ({@link WielderFacingComponent}), its
 * weight ({@link #ZUIJIN_SPEED}). What every weapon gives alike is the fighter's, worn beside it ({@link Fighters}).
 */
public final class HeldWeapons {

    /** The mount a held weapon goes on, as the built-in examples' weapons use. */
    public static final String MOUNT = "mainhand";

    public static final ResourceLocation ZUIJIN = ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "zuijin");
    public static final ResourceLocation XINGQI = ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "xingqi");

    /**
     * How fast the blade lets its wearer move, of what they would: a walk of 2.68 blocks a second and a sprint of 3.48.
     * An effect its prefab grants while it is worn, on {@code es:move_speed}, which Minecraft's movement speed follows.
     */
    public static final float ZUIJIN_SPEED = 0.62f;

    /** The effect that slows the blade's wearer by {@link #ZUIJIN_SPEED}, by reference. */
    public static final String ZUIJIN_WEIGHT =
            "file(./ldlib2/assets/" + CinderfallExample.NS + "/ability/zuijin_weight.es_effect.nbt)";

    private record Weapon(Supplier<? extends Item> item, ResourceLocation prefab) {}

    private static final List<Weapon> WEAPONS =
            List.of(new Weapon(CinderfallItems.ZUIJIN, ZUIJIN), new Weapon(CinderfallItems.XINGQI, XINGQI));

    private HeldWeapons() {}

    static void register(IEventBus bus) {
        // one is drawn in the middle of things: what it plays is loaded as the world is entered, not then
        List<ResourceLocation> prefabs = Stream.concat(
                        WEAPONS.stream().map(Weapon::prefab), Stream.of(Fighters.FIGHTER))
                .toList();
        ESPreload.client().keepPreloaded(prefabs);
        ESPreload.server().keepPreloaded(prefabs);
        bus.addListener(LivingEquipmentChangeEvent.class, event -> {
            if (event.getSlot() == EquipmentSlot.MAINHAND && event.getEntity() instanceof Player player) {
                sync(player);
            }
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> watch(event.getEntity()));
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> watch(event.getEntity()));
    }

    /**
     * {@code player} as it comes into the game: matched to what it holds and wears now, and again whenever its body
     * changes. Heard for as long as this player object lasts, which a dimension change keeps; a respawn makes a new one.
     */
    private static void watch(Player player) {
        if (player.level().isClientSide()) {
            return;
        }
        Body.of(player).onMountChanged(changed -> {
            if (ESMount.BODY.equals(changed.mount())) {
                sync(player);
            }
        });
        sync(player);
    }

    /** Puts on or takes off the weapon so that it matches what {@code player} holds and wears. Server side. */
    public static void sync(Player player) {
        if (player.level().isClientSide()) {
            return;
        }
        IESEntity body = IESEntity.of(player);
        boolean builtIn = wearsTheBuiltInPlayer(body);
        if (!builtIn) {
            Fighters.takeOff(body);
        }
        ESMount worn = body.esMount(MOUNT);
        Weapon wanted = builtIn ? weaponFor(player.getMainHandItem()) : null;
        if (wanted == null) {
            if (worn != null && isWeapon(worn.prefab())) {
                body.removeESMount(MOUNT);
            }
            return;
        }
        Fighters.putOn(body);
        if (worn == null || !worn.prefab().equals(wanted.prefab())) {
            body.addESMount(new ESMount(MOUNT, wanted.prefab(), ESMountFlags.ADDITIVE));
        }
    }

    @Nullable
    private static Weapon weaponFor(ItemStack held) {
        for (Weapon weapon : WEAPONS) {
            if (held.is(weapon.item().get())) {
                return weapon;
            }
        }
        return null;
    }

    /** Whether {@code held} is one of the example's weapons. */
    static boolean isWeapon(ItemStack held) {
        return weaponFor(held) != null;
    }

    private static boolean wearsTheBuiltInPlayer(IESEntity body) {
        ESMount worn = body.esMount(ESMount.BODY);
        return worn != null && worn.prefab().equals(PlayerPrefab.ID);
    }

    private static boolean isWeapon(ResourceLocation prefab) {
        for (Weapon weapon : WEAPONS) {
            if (weapon.prefab().equals(prefab)) {
                return true;
            }
        }
        return false;
    }
}
