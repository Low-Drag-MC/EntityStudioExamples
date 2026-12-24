package com.lowdragmc.esexamples.gravity;

import com.lowdragmc.entitystudio.core.movement.instant.SetGravityEffect;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.gravity.rules.Room;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3dc;

/**
 * Into the room and out of it: a click on any wall from the outside goes in, and whoever leaves, however they do, is put
 * back where they were with what they were. That is kept with the player, so it holds for one who comes back after the
 * server went down in the middle of a game.
 */
final class Door {

    /** The mount of what a player wears while they play. */
    static final String MOUNT = "es_examples_gravity_kit";

    private static final String BEFORE = "es_examples_gravity:before";

    private Door() {}

    static void register(IEventBus bus) {
        bus.addListener(PlayerInteractEvent.EntityInteract.class, event -> {
            ArenaComponent arena = ESEntityRuntime.find(event.getTarget(), ArenaComponent.class);
            if (arena == null || event.getHand() != InteractionHand.MAIN_HAND) {
                return;
            }
            if (event.getEntity() instanceof ServerPlayer player) {
                arena.round().enter(player);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> leaveWherever(event.getEntity()));
        // what was not given back then
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> giveBack((ServerPlayer) event.getEntity()));
        // the room hurts them in its own way, and Minecraft's falls are none of it
        bus.addListener(LivingIncomingDamageEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player
                    && ESEntityRuntime.find(player, KitComponent.class) != null
                    && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                event.setCanceled(true);
            }
        });
    }

    private static void leaveWherever(Entity entity) {
        KitComponent kit = ESEntityRuntime.find(entity, KitComponent.class);
        ArenaComponent arena = kit == null ? null : kit.arena();
        if (entity instanceof ServerPlayer player) {
            if (arena != null && arena.roundOrNull() != null) {
                arena.roundOrNull().leave(player);
            } else {
                giveBack(player);
            }
        }
    }

    /** Puts {@code player} into the room at {@code place}, with the kit on. */
    static void goIn(ServerPlayer player, ArenaComponent arena, Vector3dc place) {
        Vec3 from = outside(player.position(), arena);
        CompoundTag before = new CompoundTag();
        before.putDouble("x", from.x);
        before.putDouble("y", from.y);
        before.putDouble("z", from.z);
        before.putFloat("yaw", player.getYRot());
        before.putInt("mode", player.gameMode.getGameModeForPlayer().getId());
        player.getPersistentData().put(BEFORE, before);

        player.stopRiding();
        player.setGameMode(GameType.ADVENTURE);
        player.getInventory().selected = 0;
        player.teleportTo(player.serverLevel(), place.x(), place.y(), place.z(), 180f, 0f);
        IESEntity.of(player).addESMount(new ESMount(MOUNT, GravityExample.KIT, ESMountFlags.CONTROL_ONLY));
    }

    /** Where to put somebody who leaves: where they came from, or before the room when that is in it. */
    private static Vec3 outside(Vec3 at, ArenaComponent arena) {
        Vec3 origin = arena.origin();
        double half = Room.HALF + Room.WALL + 0.4;
        boolean within = Math.abs(at.x - origin.x) < half
                && Math.abs(at.z - origin.z) < half
                && at.y > origin.y - Room.WALL - 2
                && at.y < origin.y + Room.HEIGHT + Room.WALL;
        return within ? new Vec3(origin.x, origin.y - Room.WALL, origin.z + half + 1) : at;
    }

    /** Takes the kit off and puts the player back; nothing for one who has not been in a room. */
    static void giveBack(ServerPlayer player) {
        if (IESEntity.of(player).esMount(MOUNT) != null) {
            MovementComponent mover = ESEntityRuntime.drivingMover(player);
            if (mover != null) {
                mover.queueInstantEffect(SetGravityEffect.cleared());
            }
            IESEntity.of(player).removeESMount(MOUNT);
        }
        if (player.getPersistentData().contains(BEFORE, Tag.TAG_COMPOUND)) {
            CompoundTag before = player.getPersistentData().getCompound(BEFORE);
            player.getPersistentData().remove(BEFORE);
            player.setGameMode(GameType.byId(before.getInt("mode")));
            player.fallDistance = 0f;
            player.setDeltaMovement(Vec3.ZERO);
            player.teleportTo(
                    player.serverLevel(),
                    before.getDouble("x"),
                    before.getDouble("y"),
                    before.getDouble("z"),
                    before.getFloat("yaw"),
                    0f);
        }
    }
}
