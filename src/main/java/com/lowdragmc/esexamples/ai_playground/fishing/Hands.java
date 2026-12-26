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
 * What a player's hands do, told every tick: the strokes of the oars, numbered, and the rod.
 *
 * @param stroke the number of this tick's stroke, or 0 for who does not row
 * @param keys {@link #AHEAD} and the others, added up
 * @param yaw where one looks, in the rules' way
 */
public record Hands(int bottle, int stroke, int keys, float yaw, float pitch) implements CustomPacketPayload {

    public static final int AHEAD = 1;
    public static final int BACK = 2;
    /** Towards the rules' x as the boat looks along z: to the left. */
    public static final int LEFT = 4;
    public static final int RIGHT = 8;
    public static final int REELS = 16;
    public static final int GIVES = 32;

    private static final float FINE = 9000f;

    public static final Type<Hands> TYPE = new Type<>(FishingExample.id("hands"));

    public static final StreamCodec<RegistryFriendlyByteBuf, Hands> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Hands::bottle,
            ByteBufCodecs.VAR_INT, Hands::stroke,
            ByteBufCodecs.VAR_INT, Hands::keys,
            ByteBufCodecs.SHORT.map(s -> s / FINE, f -> (short) Math.round(f * FINE)), Hands::yaw,
            ByteBufCodecs.SHORT.map(s -> s / FINE, f -> (short) Math.round(f * FINE)), Hands::pitch,
            Hands::new);

    boolean has(int key) {
        return (keys & key) != 0;
    }

    int ahead() {
        return (has(AHEAD) ? 1 : 0) - (has(BACK) ? 1 : 0);
    }

    int turn() {
        return (has(LEFT) ? 1 : 0) - (has(RIGHT) ? 1 : 0);
    }

    @Override
    public Type<Hands> type() {
        return TYPE;
    }

    static void handle(Hands hands, IPayloadContext context) {
        Entity host = context.player().level().getEntity(hands.bottle);
        BottleComponent bottle = host == null ? null : ESEntityRuntime.find(host, BottleComponent.class);
        if (bottle != null && context.player() instanceof ServerPlayer player) {
            bottle.hands(player, hands);
        }
    }
}
