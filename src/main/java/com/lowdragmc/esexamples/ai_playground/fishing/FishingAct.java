package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What a player asks of a bottle. A message of its own: the bottle belongs to nobody, and EntityStudio's calls to the server
 * are for what a player owns. The server looks at who asks and whether they may ({@link BottleComponent#act}).
 *
 * @param number what the action says about it
 * @param much the same, for what is not a whole number
 */
public record FishingAct(int bottle, Action action, int number, float much) implements CustomPacketPayload {

    public enum Action {
        /** This client shows the bottle now, and has to be told how it stands. */
        LOOK,
        ENTER,
        LEAVE,
        /** Into the boat of that number. */
        BOARD,
        /** Out of the boat: onto the pier beside it, or brought back through the water. */
        ASHORE,
        /** Throws, that hard. */
        CAST,
        /** Takes that lure. */
        LURE,
        /** Lets the lure hang so deep. */
        DEPTH,
        TWITCH,
        /** Strikes; the number is the tick of what the player saw. */
        STRIKE,
        WEIGH,
        BUY,
        /** Takes the message. */
        PLUCK,
        /** A new voyage. */
        AGAIN
    }

    public static final Type<FishingAct> TYPE = new Type<>(FishingExample.id("act"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FishingAct> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FishingAct::bottle,
            ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
            FishingAct::action,
            ByteBufCodecs.VAR_INT, FishingAct::number,
            ByteBufCodecs.FLOAT, FishingAct::much,
            FishingAct::new);

    @Override
    public Type<FishingAct> type() {
        return TYPE;
    }

    static void handle(FishingAct act, IPayloadContext context) {
        Entity host = context.player().level().getEntity(act.bottle);
        BottleComponent bottle = host == null ? null : ESEntityRuntime.find(host, BottleComponent.class);
        if (bottle != null && context.player() instanceof ServerPlayer player && Float.isFinite(act.much)) {
            bottle.act(player, act.action, act.number, act.much);
        }
    }
}
