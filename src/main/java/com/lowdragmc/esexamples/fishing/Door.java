package com.lowdragmc.esexamples.fishing;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.esexamples.fishing.rules.Bottle;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * Into the bottle and out of it: a click on the glass from outside goes in, and whoever leaves, however they do, is put back
 * where they were with what they were. That is kept with the player, so it holds for one who comes back after the server
 * went down in the middle of a voyage.
 */
final class Door {

    /** The mount of what a player wears in the bottle. */
    static final String MOUNT = "es_examples_fishing_kit";
    private static final String ARMS_MOUNT = "es_examples_fishing_arms";

    private static final String BEFORE = "es_examples_fishing:before";

    private Door() {}

    static void register(IEventBus bus) {
        bus.addListener(PlayerInteractEvent.EntityInteract.class, event -> {
            BottleComponent bottle = ESEntityRuntime.find(event.getTarget(), BottleComponent.class);
            if (bottle == null || event.getHand() != InteractionHand.MAIN_HAND) {
                return;
            }
            if (event.getEntity() instanceof ServerPlayer player) {
                bottle.act(player, FishingAct.Action.ENTER, 0, 0f);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        });
        // before the server saves: Minecraft leaves a vehicle with one player on it out of its chunk, and here that is the bottle
        bus.addListener(ServerStoppingEvent.class, event -> BottleComponent.games().forEach(BottleComponent::sendHome));
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> leave(event.getEntity(), true));
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, event -> leave(event.getEntity(), false));
        // what was not given back then
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> giveBack((ServerPlayer) event.getEntity(), true));
        // who dies wakes where the dead do, as what they were before; what one wears goes over to the new body
        bus.addListener(PlayerEvent.Clone.class, event -> {
            if (event.getOriginal().getPersistentData().contains(BEFORE, Tag.TAG_COMPOUND)) {
                event.getEntity().getPersistentData().put(BEFORE, event.getOriginal().getPersistentData().getCompound(BEFORE).copy());
            }
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> leave(event.getEntity(), false));
        bus.addListener(LivingIncomingDamageEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player
                    && isIn(player)
                    && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                event.setCanceled(true);
            }
        });
        // out of a boat one gets by the game's own way, which knows whether there is a pier. The server alone keeps one in:
        // a client told to let go may not have heard why yet, and would stay on for ever
        bus.addListener(EntityMountEvent.class, event -> {
            if (event.isDismounting() && !event.getLevel().isClientSide() && event.getEntityBeingMounted() != null && !event.getEntityBeingMounted().isRemoved()) {
                BottleComponent bottle = ESEntityRuntime.find(event.getEntityBeingMounted(), BottleComponent.class);
                if (bottle != null && bottle.holds(event.getEntityMounting())) {
                    event.setCanceled(true);
                }
            }
        });
    }

    static boolean isIn(ServerPlayer player) {
        return IESEntity.of(player).esMount(MOUNT) != null;
    }

    /** @param moves whether they are put back where they were: not one who is elsewhere already */
    private static void leave(Entity entity, boolean moves) {
        if (entity instanceof ServerPlayer player && isIn(player)) {
            BottleComponent.games().forEach(bottle -> bottle.leave(player, moves));
            giveBack(player, moves);
        }
    }

    /** Puts {@code player} onto the pier, with the kit on. */
    static void goIn(ServerPlayer player, Place place) {
        if (!player.getPersistentData().contains(BEFORE, Tag.TAG_COMPOUND)) {
            Vec3 from = place.isInside(player.position(), 0.5f) ? place.level(0f, 0f, Bottle.NECK_FROM - 4f).with(net.minecraft.core.Direction.Axis.Y, place.origin().y)
                    : player.position();
            CompoundTag before = new CompoundTag();
            before.putDouble("x", from.x);
            before.putDouble("y", from.y);
            before.putDouble("z", from.z);
            before.putFloat("yaw", player.getYRot());
            before.putInt("mode", player.gameMode.getGameModeForPlayer().getId());
            before.putBoolean("flying", player.getAbilities().flying);
            before.putInt("slot", player.getInventory().selected);
            player.getPersistentData().put(BEFORE, before);
        }
        player.stopRiding();
        player.setGameMode(GameType.ADVENTURE);
        ashore(player, place, Bottle.ENTRY.x, Bottle.ENTRY.z, 0f);
        IESEntity.of(player).addESMount(new ESMount(MOUNT, FishingExample.KIT, ESMountFlags.ADDITIVE));
        IESEntity.of(player).addESMount(new ESMount(ARMS_MOUNT, FishingExample.ARMS, ESMountFlags.ADDITIVE));
    }

    /** Onto the pier at (x, z), looking along {@code yaw} of the rules. */
    static void ashore(ServerPlayer player, Place place, float x, float z, float yaw) {
        Vec3 at = place.level(x, Bottle.DECK, z);
        player.fallDistance = 0f;
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(player.serverLevel(), at.x, at.y + 0.02, at.z, place.yaw(yaw), 4f);
    }

    /** Takes the kit off and puts the player back; nothing for one who has not been in a bottle. */
    static void giveBack(ServerPlayer player, boolean moves) {
        IESEntity.of(player).removeESMount(MOUNT);
        IESEntity.of(player).removeESMount(ARMS_MOUNT);
        if (player.getPersistentData().contains(BEFORE, Tag.TAG_COMPOUND)) {
            CompoundTag before = player.getPersistentData().getCompound(BEFORE);
            player.getPersistentData().remove(BEFORE);
            player.stopRiding();
            player.setGameMode(GameType.byId(before.getInt("mode")));
            if (moves && before.getBoolean("flying") && player.getAbilities().mayfly) {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            }
            player.getInventory().selected = before.getInt("slot");
            player.connection.send(new ClientboundSetCarriedItemPacket(before.getInt("slot")));
            player.fallDistance = 0f;
            player.setDeltaMovement(Vec3.ZERO);
            if (moves) {
                player.teleportTo(
                        player.serverLevel(), before.getDouble("x"), before.getDouble("y"), before.getDouble("z"), before.getFloat("yaw"), 0f);
            }
        }
    }
}
