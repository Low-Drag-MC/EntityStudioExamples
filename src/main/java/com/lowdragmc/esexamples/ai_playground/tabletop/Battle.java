package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Commander;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Event;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Level;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Order;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Refusal;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.World;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** A battle on the server: its world, the computers that play in it, and who is told how it stands. */
final class Battle {

    private final World world;
    private final Level level;
    private final long seed;
    private final Map<Side, Commander> commanders = new EnumMap<>(Side.class);
    private final Picture picture = new Picture();
    private final List<Event> events = new ArrayList<>();
    /** Who knows the picture as it was last sent. */
    private final Set<UUID> told = new HashSet<>();
    private boolean ended;

    Battle(Level level, long seed) {
        this.level = level;
        this.seed = seed;
        world = new World(FloorPlan.LAYOUT, seed);
    }

    World world() {
        return world;
    }

    /** Lets the computer play a side, or takes it from its hands. */
    void computer(Side side, boolean plays) {
        if (plays) {
            commanders.computeIfAbsent(side, s -> new Commander(world, s, level, seed * 31 + s.ordinal()));
        } else {
            commanders.remove(side);
        }
    }

    @Nullable
    Refusal give(Side side, Order order) {
        return world.give(side, order);
    }

    void step(int times) {
        for (int i = 0; i < times && world.winner() == null; i++) {
            world.step();
            // neither is always the first to think
            Side first = Side.values()[world.now() & 1];
            for (Side side : List.of(first, first.other())) {
                Commander commander = commanders.get(side);
                if (commander != null) {
                    commander.think();
                }
            }
        }
        events.addAll(world.takeEvents());
    }

    /** Tells {@code viewers} what is new; who hears it for the first time is told everything. */
    void tell(Entity board, int round, List<ServerPlayer> viewers) {
        if (ended && viewers.stream().allMatch(viewer -> told.contains(viewer.getUUID()))) {
            return;
        }
        ended = world.winner() != null;
        byte[] news = picture.tell(world, events);
        events.clear();
        byte[] all = null;
        Set<UUID> here = new HashSet<>();
        for (ServerPlayer viewer : viewers) {
            here.add(viewer.getUUID());
            boolean knows = told.contains(viewer.getUUID());
            if (!knows && all == null) {
                all = picture.all();
            }
            PacketDistributor.sendToPlayer(viewer, new BoardNews(board.getId(), round, !knows, knows ? news : all));
        }
        told.clear();
        told.addAll(here);
    }

    /** Somebody lost what they knew, or never had it. */
    void forget(UUID viewer) {
        told.remove(viewer);
    }
}
