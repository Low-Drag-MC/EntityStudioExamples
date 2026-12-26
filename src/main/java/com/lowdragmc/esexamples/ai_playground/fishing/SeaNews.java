package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What moves in a bottle and what happened there, told to who sees it: the bytes of a {@link Report}. */
public record SeaNews(int bottle, byte[] bytes) implements CustomPacketPayload {

    private static final int MOST = 1 << 15;

    public static final Type<SeaNews> TYPE = new Type<>(FishingExample.id("news"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SeaNews> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SeaNews::bottle,
            ByteBufCodecs.byteArray(MOST), SeaNews::bytes,
            SeaNews::new);

    @Override
    public Type<SeaNews> type() {
        return TYPE;
    }

    static void handle(SeaNews news, IPayloadContext context) {
        Entity host = context.player().level().getEntity(news.bottle);
        BottleComponent bottle = host == null ? null : ESEntityRuntime.find(host, BottleComponent.class);
        if (bottle != null && bottle.view() != null) {
            bottle.view().hear(Report.read(news.bytes));
        }
    }
}
