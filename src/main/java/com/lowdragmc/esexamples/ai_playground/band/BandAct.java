package com.lowdragmc.esexamples.ai_playground.band;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What somebody at the stage does. A message of its own: the stage belongs to nobody, and EntityStudio's calls to the server
 * are for what a player owns. The server looks at who asks and whether they may ({@link StageComponent#act}).
 */
public record BandAct(int stage, Action action, List<Integer> numbers) implements CustomPacketPayload {

    /** More numbers than any action has are not read. */
    private static final int MOST = 8;

    public enum Action {
        /** Begins a show: the song's number and the level's. */
        START,
        /** Plays along in the one that is about to begin: the level's number. */
        JOIN,
        /** Stops playing. */
        LEAVE,
        /**
         * How one plays, a few times a second. Since the last report: how many perfect, good, ok, missed and stray; then the
         * points, the notes in a row and the most in a row of the whole song.
         */
        REPORT,
        /** Lets out the great croak. */
        CROAK
    }

    public static final Type<BandAct> TYPE = new Type<>(BandExample.id("act"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BandAct> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BandAct::stage,
            ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
            BandAct::action,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MOST)), BandAct::numbers,
            BandAct::new);

    @Override
    public Type<BandAct> type() {
        return TYPE;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, BandAct::handle);
    }

    private static void handle(BandAct act, IPayloadContext context) {
        Entity host = context.player().level().getEntity(act.stage);
        StageComponent stage = host == null ? null : ESEntityRuntime.find(host, StageComponent.class);
        if (stage != null && context.player() instanceof ServerPlayer player) {
            stage.act(player, act.action, act.numbers);
        }
    }

    /** Number {@code at}, or 0 when it was not sent. */
    static int number(List<Integer> numbers, int at) {
        return at < numbers.size() ? numbers.get(at) : 0;
    }
}
