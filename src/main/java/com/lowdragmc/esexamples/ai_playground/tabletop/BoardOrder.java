package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Order;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Refusal;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** An order of a player to their side, in the battle numbered {@code round}. */
public record BoardOrder(int board, int round, Order order) implements CustomPacketPayload {

    /** No order names more units than any side can have. */
    private static final int MOST = 256;

    public static final Type<BoardOrder> TYPE = new Type<>(TabletopExample.id("order"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BoardOrder> CODEC = StreamCodec.ofMember(BoardOrder::write, BoardOrder::read);

    @Override
    public Type<BoardOrder> type() {
        return TYPE;
    }

    private void write(RegistryFriendlyByteBuf to) {
        to.writeVarInt(board);
        to.writeVarInt(round);
        switch (order) {
            case Order.Move move -> place(to, 0, move.units(), move.x(), move.z());
            case Order.Advance advance -> place(to, 1, advance.units(), advance.x(), advance.z());
            case Order.Attack attack -> thing(to, 2, attack.units(), attack.target());
            case Order.Gather gather -> thing(to, 3, gather.units(), gather.pile());
            case Order.Deliver deliver -> units(to, 4, deliver.units());
            case Order.Build build -> {
                units(to, 5, build.units());
                to.writeByte(build.type().ordinal());
                to.writeByte(build.column());
                to.writeByte(build.row());
            }
            case Order.Help help -> thing(to, 6, help.units(), help.building());
            case Order.Stop stop -> units(to, 7, stop.units());
            case Order.Hold hold -> units(to, 8, hold.units());
            case Order.Train train -> {
                to.writeByte(9);
                to.writeVarInt(train.building());
                to.writeByte(train.type().ordinal());
            }
            case Order.Cancel cancel -> {
                to.writeByte(10);
                to.writeVarInt(cancel.building());
                to.writeByte(cancel.index());
            }
            case Order.Rally rally -> {
                to.writeByte(11);
                to.writeVarInt(rally.building());
                to.writeFloat(rally.x());
                to.writeFloat(rally.z());
                to.writeVarInt(rally.target());
            }
            case Order.Raze raze -> {
                to.writeByte(12);
                to.writeVarInt(raze.building());
            }
        }
    }

    private static void units(RegistryFriendlyByteBuf to, int kind, List<Integer> units) {
        to.writeByte(kind);
        to.writeVarInt(units.size());
        units.forEach(to::writeVarInt);
    }

    private static void place(RegistryFriendlyByteBuf to, int kind, List<Integer> units, float x, float z) {
        units(to, kind, units);
        to.writeFloat(x);
        to.writeFloat(z);
    }

    private static void thing(RegistryFriendlyByteBuf to, int kind, List<Integer> units, int thing) {
        units(to, kind, units);
        to.writeVarInt(thing);
    }

    private static BoardOrder read(RegistryFriendlyByteBuf from) {
        int board = from.readVarInt();
        int round = from.readVarInt();
        int kind = from.readByte();
        Order order = switch (kind) {
            case 0 -> new Order.Move(units(from), from.readFloat(), from.readFloat());
            case 1 -> new Order.Advance(units(from), from.readFloat(), from.readFloat());
            case 2 -> new Order.Attack(units(from), from.readVarInt());
            case 3 -> new Order.Gather(units(from), from.readVarInt());
            case 4 -> new Order.Deliver(units(from));
            case 5 -> new Order.Build(units(from), one(BuildingType.values(), from.readByte()), from.readByte(), from.readByte());
            case 6 -> new Order.Help(units(from), from.readVarInt());
            case 7 -> new Order.Stop(units(from));
            case 8 -> new Order.Hold(units(from));
            case 9 -> new Order.Train(from.readVarInt(), one(UnitType.values(), from.readByte()));
            case 10 -> new Order.Cancel(from.readVarInt(), from.readByte());
            case 11 -> new Order.Rally(from.readVarInt(), from.readFloat(), from.readFloat(), from.readVarInt());
            case 12 -> new Order.Raze(from.readVarInt());
            default -> throw new DecoderException("no order is numbered " + kind);
        };
        return new BoardOrder(board, round, order);
    }

    private static <T> T one(T[] all, int index) {
        if (index < 0 || index >= all.length) {
            throw new DecoderException("there are " + all.length + ", not number " + index);
        }
        return all[index];
    }

    private static List<Integer> units(RegistryFriendlyByteBuf from) {
        int count = from.readVarInt();
        if (count < 0 || count > MOST) {
            throw new DecoderException("an order to " + count + " units");
        }
        List<Integer> units = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            units.add(from.readVarInt());
        }
        return units;
    }

    static void handle(BoardOrder order, IPayloadContext context) {
        Entity host = context.player().level().getEntity(order.board);
        BoardComponent board = host == null ? null : ESEntityRuntime.find(host, BoardComponent.class);
        if (board != null && context.player() instanceof ServerPlayer player) {
            Refusal refusal = board.order(player, order.round, order.order);
            if (refusal != null) {
                context.reply(new BoardReply(order.board, refusal));
            }
        }
    }
}
