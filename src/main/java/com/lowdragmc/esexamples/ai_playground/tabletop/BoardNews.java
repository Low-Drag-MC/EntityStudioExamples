package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * How a battle goes on, told to who looks on: {@code Picture}'s bytes, either what changed since the last ones or
 * everything there is.
 */
public record BoardNews(int board, int round, boolean whole, byte[] bytes) implements CustomPacketPayload {

    private static final int MOST = 1 << 16;

    public static final Type<BoardNews> TYPE = new Type<>(TabletopExample.id("news"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BoardNews> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BoardNews::board,
            ByteBufCodecs.VAR_INT, BoardNews::round,
            ByteBufCodecs.BOOL, BoardNews::whole,
            ByteBufCodecs.byteArray(MOST), BoardNews::bytes,
            BoardNews::new);

    @Override
    public Type<BoardNews> type() {
        return TYPE;
    }

    static void handle(BoardNews news, IPayloadContext context) {
        Entity host = context.player().level().getEntity(news.board);
        BoardComponent board = host == null ? null : ESEntityRuntime.find(host, BoardComponent.class);
        if (board != null && board.view() != null) {
            board.view().hear(news);
        }
    }
}
