package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;

/** Who commands which side. */
public record Seat(UUID player, String name, Side side) {

    static Seat of(Player player, Side side) {
        return new Seat(player.getUUID(), player.getGameProfile().getName(), side);
    }

    public boolean has(Player player) {
        return this.player.equals(player.getUUID());
    }

    /** All of them as one line; a player's name has neither of the two marks in it. */
    static String save(List<Seat> seats) {
        StringBuilder line = new StringBuilder();
        seats.forEach(seat -> line.append(seat.player).append(' ').append(seat.name).append(' ').append(seat.side.ordinal()).append('\n'));
        return line.toString();
    }

    static List<Seat> load(String line) {
        List<Seat> seats = new ArrayList<>();
        for (String one : line.split("\n")) {
            String[] parts = one.split(" ");
            if (parts.length == 3) {
                seats.add(new Seat(UUID.fromString(parts[0]), parts[1], parts[2].equals("1") ? Side.MICE : Side.TOYS));
            }
        }
        return seats;
    }
}
