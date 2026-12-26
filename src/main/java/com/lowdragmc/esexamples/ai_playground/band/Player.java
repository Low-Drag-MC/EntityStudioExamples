package com.lowdragmc.esexamples.ai_playground.band;

import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import java.util.UUID;

/** One of up to four who play along in a show, as everybody sees them. */
public final class Player {

    final UUID id;
    final String name;
    final int entity;
    final Level level;
    int score;
    int row;
    int longest;
    /** Until when, in the level's time, their great croak lasts. */
    int croaks;
    /** Whether they have gone before the end. */
    boolean left;
    /** On the server: of how many notes they have told what came of them, and when they last told anything. */
    int told;
    int toldAt;

    Player(UUID id, String name, int entity, Level level) {
        this.id = id;
        this.name = name;
        this.entity = entity;
        this.level = level;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public int entity() {
        return entity;
    }

    public Level level() {
        return level;
    }

    public int score() {
        return score;
    }

    public int row() {
        return row;
    }

    public int longest() {
        return longest;
    }

    public int croaks() {
        return croaks;
    }

    public boolean hasLeft() {
        return left;
    }

    String save() {
        return String.join(
                ",", id.toString(), name, "" + entity, "" + level.ordinal(), "" + score, "" + row, "" + longest, "" + croaks, left ? "1" : "0");
    }

    static Player load(String text) {
        String[] part = text.split(",");
        Player player = new Player(
                UUID.fromString(part[0]), part[1], Integer.parseInt(part[2]), Level.values()[Integer.parseInt(part[3])]);
        player.score = Integer.parseInt(part[4]);
        player.row = Integer.parseInt(part[5]);
        player.longest = Integer.parseInt(part[6]);
        player.croaks = Integer.parseInt(part[7]);
        player.left = part[8].equals("1");
        return player;
    }
}
