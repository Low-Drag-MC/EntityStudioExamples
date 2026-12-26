package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.core.movement.instant.SetGravityEffect;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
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
        // the room hurts them in its own way, and Minecraft's falls are none of it
        bus.addListener(LivingIncomingDamageEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player
                    && ESEntityRuntime.find(player, KitComponent.class) != null
                    && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                event.setCanceled(true);
            }
        });
    }

    /**
     * Out of whichever room they play in. Who is in none any more, but still has something of it on, is rid of that too.
     *
     * @param moves as for {@link #giveBack}, for those
     */
    private static void leave(Entity entity, boolean moves) {
        if (entity instanceof ServerPlayer player) {
            Round.leaveAny(player);
            giveBack(player, moves);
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
        before.putBoolean("flying", player.getAbilities().flying);
        before.putInt("slot", player.getInventory().selected);
        player.getPersistentData().put(BEFORE, before);

        player.stopRiding();
        player.setGameMode(GameType.ADVENTURE);
        hold(player, 0);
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

    /** The {@code slot} of the hotbar they have in hand. Their own machine goes by its own until it is told. */
    private static void hold(ServerPlayer player, int slot) {
        player.getInventory().selected = slot;
        player.connection.send(new ClientboundSetCarriedItemPacket(slot));
    }

    /**
     * Takes the kit off and makes the player what they were; nothing for one who has not been in a room.
     *
     * @param moves whether they are put back where they were: not one who is elsewhere already
     */
    static void giveBack(ServerPlayer player, boolean moves) {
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
            hold(player, before.getInt("slot"));
            player.fallDistance = 0f;
            player.setDeltaMovement(Vec3.ZERO);
            if (moves) {
                if (before.getBoolean("flying") && player.getAbilities().mayfly) {
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                }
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
}
