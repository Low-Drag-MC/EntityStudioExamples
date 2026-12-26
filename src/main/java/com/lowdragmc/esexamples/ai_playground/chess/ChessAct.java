package com.lowdragmc.esexamples.ai_playground.chess;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What a player asks of a board. A message of its own: the board belongs to nobody, and EntityStudio's calls to the server
 * are for what a player owns. The server looks at who asks and whether they may ({@link ChessTableComponent#act}).
 */
public record ChessAct(int table, Action action, int a, int b, int c) implements CustomPacketPayload {

    public enum Action {
        /** A new game: with whom ({@link With}), as which side, how strong a computer. */
        BEGIN,
        /** To take the empty seat. */
        JOIN,
        LEAVE,
        /** From which square, to which, and what a pawn becomes there ({@code PieceType}'s ordinal, or -1). */
        MOVE,
        TAKE_BACK,
        RESIGN,
        /** To offer a draw, to take one, or to claim one. */
        DRAW,
        DECLINE,
        /** The same two once more after a game: as they sat, or, with 1, each on the other side. */
        AGAIN
    }

    /** With whom a game is begun. */
    public enum With {
        COMPUTER,
        FRIEND,
        /** Both sides oneself. */
        SELF,
        /** The computer against itself, to look on. */
        NOBODY
    }

    public static final Type<ChessAct> TYPE = new Type<>(ChessExample.id("act"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChessAct> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChessAct::table,
            ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
            ChessAct::action,
            ByteBufCodecs.VAR_INT, ChessAct::a,
            ByteBufCodecs.VAR_INT, ChessAct::b,
            ByteBufCodecs.VAR_INT, ChessAct::c,
            ChessAct::new);

    @Override
    public Type<ChessAct> type() {
        return TYPE;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, ChessAct::handle);
    }

    private static void handle(ChessAct act, IPayloadContext context) {
        Entity host = context.player().level().getEntity(act.table);
        ChessTableComponent table = host == null ? null : ESEntityRuntime.find(host, ChessTableComponent.class);
        if (table != null && context.player() instanceof ServerPlayer player) {
            table.act(player, act.action, act.a, act.b, act.c);
        }
    }
}
