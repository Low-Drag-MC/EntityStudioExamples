package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What a player asks of a board but for orders to its troops. A message of its own: the board belongs to nobody, and
 * EntityStudio's calls to the server are for what a player owns. The server looks at who asks and whether they may
 * ({@link BoardComponent#act}).
 */
public record BoardAct(int board, Action action, int a, int b, int c) implements CustomPacketPayload {

    public enum Action {
        /** This client shows the board now, and has to be told how it stands. */
        LOOK,
        /** A new battle: its {@link Mode}, the {@code Side} of who begins it, and the {@code Level}. */
        BEGIN,
        /** To take a free place. */
        JOIN,
        LEAVE,
        GIVE_UP
    }

    public static final Type<BoardAct> TYPE = new Type<>(TabletopExample.id("act"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BoardAct> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BoardAct::board,
            ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
            BoardAct::action,
            ByteBufCodecs.VAR_INT, BoardAct::a,
            ByteBufCodecs.VAR_INT, BoardAct::b,
            ByteBufCodecs.VAR_INT, BoardAct::c,
            BoardAct::new);

    @Override
    public Type<BoardAct> type() {
        return TYPE;
    }

    static void handle(BoardAct act, IPayloadContext context) {
        Entity host = context.player().level().getEntity(act.board);
        BoardComponent board = host == null ? null : ESEntityRuntime.find(host, BoardComponent.class);
        if (board != null && context.player() instanceof ServerPlayer player) {
            board.act(player, act.action, act.a, act.b, act.c);
        }
    }
}
