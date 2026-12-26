package com.lowdragmc.esexamples.ai_playground.colossus;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Ground;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Into the arena and out of it: who comes over its edge is given the kit, and who goes away over it, however they do,
 * is as they were before. What they were is kept with the player, so it holds for one who comes back after the server
 * went down in the middle of a game.
 */
public final class Door {

    /** The mount of what a player wears in the arena. */
    static final String MOUNT = "es_examples_colossus_kit";

    private static final String BEFORE = "es_examples_colossus:before";

    /** Kept from the kit's coming off until they have landed: they may have been up on the giant, and that fall is spared them. */
    private static final String FALLS = "es_examples_colossus:falls";

    /** How far outside its edge one is let go: further than one is taken in, so that nobody flickers. */
    private static final double MARGIN = 3;

    /** How far below its floor and above it somebody is still in the arena. */
    private static final double DEEP = 6;

    private static final double HIGH = 60;

    /** As near as this to the middle one is in the giant's bed, and is brought to the gate instead. */
    private static final double BED = 20;

    /** Where the gate is, as far from the middle. */
    private static final double GATE = 36;

    private Door() {}

    static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 5 == 0) {
                // the server lets them fall a tick ahead of their client: on the ground with a fall to reckon, it is yet to come
                if (player.onGround() && player.fallDistance == 0f) {
                    player.getPersistentData().remove(FALLS);
                }
                leaveIfGone(player);
            }
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> leave((ServerPlayer) event.getEntity()));
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, event -> leave((ServerPlayer) event.getEntity()));
        // what was not given back then
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> leave((ServerPlayer) event.getEntity()));
        // who dies wakes in a new body, which knows nothing of what they were
        bus.addListener(PlayerEvent.Clone.class, event -> {
            CompoundTag old = event.getOriginal().getPersistentData();
            if (old.contains(BEFORE, Tag.TAG_COMPOUND)) {
                event.getEntity().getPersistentData().put(BEFORE, old.getCompound(BEFORE).copy());
            }
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> leave((ServerPlayer) event.getEntity()));
        // the giant hurts them in its own way, and Minecraft's falls are none of it
        bus.addListener(LivingIncomingDamageEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player
                    && kit(player) != null
                    && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                event.setCanceled(true);
            }
        });
        bus.addListener(LivingFallEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player && player.getPersistentData().contains(FALLS)) {
                player.getPersistentData().remove(FALLS);
                event.setCanceled(true);
            }
        });
    }

    static KitComponent kit(Entity player) {
        return ESEntityRuntime.find(player, KitComponent.class);
    }

    static boolean wearsKit(ServerPlayer player) {
        return IESEntity.of(player).esMount(MOUNT) != null;
    }

    static boolean within(ArenaComponent arena, Entity player, double margin) {
        Vec3 middle = arena.origin();
        double x = player.getX() - middle.x;
        double z = player.getZ() - middle.z;
        double y = player.getY() - middle.y;
        double radius = Ground.RADIUS + margin;
        return player.level() == arena.hostEntity().level() && x * x + z * z < radius * radius && y > -DEEP && y < HIGH;
    }

    /** Takes in everybody who has come over the edge. */
    static void takeIn(ArenaComponent arena) {
        for (var each : arena.hostEntity().level().players()) {
            if (each instanceof ServerPlayer player
                    && walks(player)
                    && player.isAlive()
                    && !wearsKit(player)
                    && within(arena, player, -1)) {
                enter(player, arena);
            }
        }
    }

    /** Whoever only looks on, or flies, is left alone. */
    private static boolean walks(ServerPlayer player) {
        return !player.isSpectator() && !player.getAbilities().flying;
    }

    private static void enter(ServerPlayer player, ArenaComponent arena) {
        CompoundTag before = new CompoundTag();
        before.putInt("mode", player.gameMode.getGameModeForPlayer().getId());
        before.putInt("slot", player.getInventory().selected);
        player.getPersistentData().put(BEFORE, before);
        player.stopRiding();
        player.setGameMode(GameType.ADVENTURE);
        Vec3 middle = arena.origin();
        if (arena.isAsleep() && player.position().subtract(middle).horizontalDistance() < BED) {
            player.connection.teleport(middle.x, middle.y, middle.z + GATE, 180, 0);
        }
        IESEntity.of(player).addESMount(new ESMount(MOUNT, ColossusExample.KIT, ESMountFlags.CONTROL_ONLY));
    }

    private static void leaveIfGone(ServerPlayer player) {
        if (!wearsKit(player)) {
            return;
        }
        KitComponent kit = kit(player);
        if (kit == null || !kit.isJoined()) {
            return; // its tree is not built yet
        }
        ArenaComponent arena = kit.arena();
        if (arena == null || !within(arena, player, MARGIN)) {
            leave(player);
        }
    }

    /** Takes the kit off and gives back what they were; nothing for one who has not been in an arena. */
    static void leave(ServerPlayer player) {
        if (wearsKit(player)) {
            IESEntity.of(player).removeESMount(MOUNT);
        }
        if (player.getPersistentData().contains(BEFORE, Tag.TAG_COMPOUND)) {
            CompoundTag before = player.getPersistentData().getCompound(BEFORE);
            player.getPersistentData().remove(BEFORE);
            if (player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE) {
                player.setGameMode(GameType.byId(before.getInt("mode")));
            }
            player.getInventory().selected = before.getInt("slot");
            player.connection.send(new ClientboundSetCarriedItemPacket(before.getInt("slot")));
            player.fallDistance = 0f;
            player.getPersistentData().putBoolean(FALLS, true);
        }
    }
}
