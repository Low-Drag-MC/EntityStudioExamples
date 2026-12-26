package com.lowdragmc.esexamples.ai_playground.chess;

import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Who plays one of the two sides. */
public record Seat(Kind kind, @Nullable UUID player, String name) {

    public enum Kind {
        EMPTY,
        PLAYER,
        COMPUTER
    }

    public static final Seat EMPTY = new Seat(Kind.EMPTY, null, "");
    public static final Seat COMPUTER = new Seat(Kind.COMPUTER, null, "");

    public static Seat of(Player player) {
        return new Seat(Kind.PLAYER, player.getUUID(), player.getGameProfile().getName());
    }

    public boolean isEmpty() {
        return kind == Kind.EMPTY;
    }

    public boolean isComputer() {
        return kind == Kind.COMPUTER;
    }

    public boolean isPlayer() {
        return kind == Kind.PLAYER;
    }

    public boolean has(Player player) {
        return player.getUUID().equals(this.player);
    }

    /** As one line, for a save and for the wire. */
    String save() {
        return isPlayer() ? player + " " + name : kind.name();
    }

    static Seat load(String saved) {
        int space = saved.indexOf(' ');
        try {
            return space < 0
                    ? new Seat(Kind.valueOf(saved), null, "")
                    : new Seat(Kind.PLAYER, UUID.fromString(saved.substring(0, space)), saved.substring(space + 1));
        } catch (IllegalArgumentException e) {
            return EMPTY;
        }
    }
}
