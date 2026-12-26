package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Refusal;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Why an order was not taken, to who gave it. */
public record BoardReply(int board, Refusal refusal) implements CustomPacketPayload {

    public static final Type<BoardReply> TYPE = new Type<>(TabletopExample.id("reply"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BoardReply> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BoardReply::board,
            ByteBufCodecs.VAR_INT.map(i -> Refusal.values()[Math.floorMod(i, Refusal.values().length)], Refusal::ordinal),
            BoardReply::refusal,
            BoardReply::new);

    @Override
    public Type<BoardReply> type() {
        return TYPE;
    }

    static void handle(BoardReply reply, IPayloadContext context) {
        Entity host = context.player().level().getEntity(reply.board);
        BoardComponent board = host == null ? null : ESEntityRuntime.find(host, BoardComponent.class);
        if (board != null && board.view() != null) {
            board.view().refused(reply.refusal);
        }
    }
}
