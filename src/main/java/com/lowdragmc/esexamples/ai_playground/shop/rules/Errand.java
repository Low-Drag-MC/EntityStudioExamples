package com.lowdragmc.esexamples.ai_playground.shop.rules;

import java.util.List;
import java.util.Locale;

/** What one is sent for: a list, a purse that is too small for it, and a candle that burns down. */
public enum Errand {
    BREAKFAST(27, 420, Good.BREAD, Good.JAM, Good.CHEESE),
    LONG_WALK(80, 480, Good.BOOTS, Good.BLANKET, Good.FIREFLIES, Good.POTION),
    FESTIVAL(148, 540, Good.DUCK, Good.TEAPOT, Good.CLOCK, Good.CRYSTAL, Good.ASTROLABE);

    private final int purse;
    private final int seconds;
    private final List<Good> list;

    Errand(int purse, int seconds, Good... list) {
        this.purse = purse;
        this.seconds = seconds;
        this.list = List.of(list);
    }

    public int purse() {
        return purse;
    }

    /** How long the shop stays open for it. */
    public int seconds() {
        return seconds;
    }

    public List<Good> list() {
        return list;
    }

    /** What the list costs without a word of haggling. */
    public int listPrice() {
        return list.stream().mapToInt(Good::price).sum();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
