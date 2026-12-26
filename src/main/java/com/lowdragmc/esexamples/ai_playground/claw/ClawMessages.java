package com.lowdragmc.esexamples.ai_playground.claw;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Arcade;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What goes between the machine and those at it, as messages of its own: the machine belongs to nobody, and EntityStudio's
 * calls to the server are for what a player owns. The server looks at who asks and whether they may.
 */
public final class ClawMessages {

    /** What a guest asks for. */
    public enum Action {
        /** This client shows the machine now and wants to be sent all of it. */
        WATCH,
        STEP_UP,
        STEP_BACK,
        /** Shakes the machine; x and z are the way. */
        NUDGE,
        /** Cheers: the number is the beat, x how far beside it, seconds. */
        CLAP,
        /** Puts the prize they have on the shelf, or feeds it to the change machine. */
        PLACE,
        SELL,
        /** A new round, once this one is over. */
        ANEW,
        /** Of a prize: takes it, throws it along the look, puts it down, hugs it. */
        TAKE,
        THROW,
        PUT_DOWN,
        HUG
    }

    /** @param target the arcade, or the prize */
    public record Act(int target, Action action, int number, float x, float z) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(ClawExample.id("act"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Act::target,
                ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
                Act::action,
                ByteBufCodecs.VAR_INT, Act::number,
                ByteBufCodecs.FLOAT, Act::x,
                ByteBufCodecs.FLOAT, Act::z,
                Act::new);

        @Override
        public Type<Act> type() {
            return TYPE;
        }
    }

    /** One tick of the levers: a number, how far they are pushed, whether the button went down. Seven bytes or so. */
    public record Steer(int arcade, int number, byte right, byte back, boolean pressed) implements CustomPacketPayload {
        public static final Type<Steer> TYPE = new Type<>(ClawExample.id("steer"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Steer> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Steer::arcade,
                ByteBufCodecs.VAR_INT, Steer::number,
                ByteBufCodecs.BYTE, Steer::right,
                ByteBufCodecs.BYTE, Steer::back,
                ByteBufCodecs.BOOL, Steer::pressed,
                Steer::new);

        public static Steer of(int arcade, Arcade.Keys keys) {
            return new Steer(arcade, keys.number(), (byte) Math.round(keys.right() * 127), (byte) Math.round(keys.back() * 127),
                    keys.pressed());
        }

        /** As the server plays them; the client plays them so too. */
        public Arcade.Keys keys() {
            return new Arcade.Keys(number, Mth.clamp(right / 127f, -1f, 1f), Mth.clamp(back / 127f, -1f, 1f), pressed);
        }

        @Override
        public Type<Steer> type() {
            return TYPE;
        }
    }

    /** What moved in a tick, packed by {@link com.lowdragmc.esexamples.ai_playground.claw.sim.Frame}. */
    public record Moves(int arcade, byte[] frame) implements CustomPacketPayload {
        public static final Type<Moves> TYPE = new Type<>(ClawExample.id("moves"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Moves> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Moves::arcade, ByteBufCodecs.BYTE_ARRAY, Moves::frame, Moves::new);

        @Override
        public Type<Moves> type() {
            return TYPE;
        }
    }

    private ClawMessages() {}

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(Act.TYPE, Act.CODEC, ClawMessages::act)
                .playToServer(Steer.TYPE, Steer.CODEC, ClawMessages::steer)
                .playToClient(Moves.TYPE, Moves.CODEC, ClawMessages::moves);
    }

    private static void act(Act act, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !Float.isFinite(act.x) || !Float.isFinite(act.z)) {
            return;
        }
        Entity target = player.level().getEntity(act.target);
        ClawComponent arcade = target == null ? null : ESEntityRuntime.find(target, ClawComponent.class);
        PrizeComponent prize = target == null ? null : ESEntityRuntime.find(target, PrizeComponent.class);
        if (arcade != null) {
            arcade.act(player, act);
        } else if (prize != null) {
            prize.act(player, act.action);
        }
    }

    private static void steer(Steer steer, IPayloadContext context) {
        Entity target = context.player().level().getEntity(steer.arcade);
        ClawComponent arcade = target == null ? null : ESEntityRuntime.find(target, ClawComponent.class);
        if (arcade != null && context.player() instanceof ServerPlayer player) {
            arcade.steer(player, steer.keys());
        }
    }

    private static void moves(Moves moves, IPayloadContext context) {
        Entity target = context.player().level().getEntity(moves.arcade);
        ClawComponent arcade = target == null ? null : ESEntityRuntime.find(target, ClawComponent.class);
        if (arcade != null && arcade.view() != null) {
            arcade.view().moves(moves.frame);
        }
    }
}
