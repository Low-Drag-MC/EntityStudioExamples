package com.lowdragmc.esexamples.ai_playground.shop;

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
 * What a customer does. A message of its own: the shop belongs to nobody, and EntityStudio's calls to the server are for
 * what a player owns. The server looks at who asks and whether they may ({@link ShopComponent#act}).
 */
public record ShopAct(int shop, Action action, int number) implements CustomPacketPayload {

    public enum Action {
        /** Steps up to the counter. */
        TALK,
        /** Steps back from it. */
        LEAVE,
        RING,
        /** Takes on an errand, by its number. */
        BEGIN,
        GIVE_UP,
        /** Has read the receipt. */
        DONE,
        /** Asks for a good to be brought to the counter. */
        ASK,
        /** Reaches for a good on its shelf, or with -1 lets go. */
        REACH,
        /** Puts what is under the arm back on its shelf. */
        PUT_BACK,
        /** Offers so many coins for what is on the counter. */
        OFFER,
        ACCEPT,
        /** Praises the keeper for one of the topics. */
        PRAISE,
        /** Points at one of the places a good may be flawed at, or with -1 at any other. */
        POINT,
        WALK_AWAY,
        /** Strikes the keeper. */
        STRIKE
    }

    public static final Type<ShopAct> TYPE = new Type<>(ShopExample.id("act"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShopAct> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ShopAct::shop,
            ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
            ShopAct::action,
            ByteBufCodecs.VAR_INT, ShopAct::number,
            ShopAct::new);

    @Override
    public Type<ShopAct> type() {
        return TYPE;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, ShopAct::handle);
    }

    private static void handle(ShopAct act, IPayloadContext context) {
        Entity host = context.player().level().getEntity(act.shop);
        ShopComponent shop = host == null ? null : ESEntityRuntime.find(host, ShopComponent.class);
        if (shop != null && context.player() instanceof ServerPlayer player) {
            shop.act(player, act.action, act.number);
        }
    }
}
