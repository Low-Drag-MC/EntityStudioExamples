package com.lowdragmc.esexamples.ai_playground.shop.rules;

import java.util.Locale;

/** What the shop sells: one of each. */
public enum Good {
    BREAD(8, Flaw.MOULD),
    JAM(12, Flaw.MOULD),
    CHEESE(16, Flaw.MOULD),
    TEAPOT(28, Flaw.CRACK),
    FIREFLIES(24, Flaw.CRACK),
    BLANKET(20, Flaw.HOLE),
    BOOTS(32, Flaw.HOLE),
    DUCK(14, Flaw.CHIP),
    CLOCK(46, Flaw.CHIP),
    CRYSTAL(60, Flaw.CRACK),
    ASTROLABE(72, Flaw.RUST),
    POTION(38, Flaw.CRACK);

    /** In how many places a good may be flawed. */
    public static final int SPOTS = 4;

    private final int price;
    private final Flaw flaw;

    Good(int price, Flaw flaw) {
        this.price = price;
        this.flaw = flaw;
    }

    /** What the owl asks to begin with, in coins. */
    public int price() {
        return price;
    }

    /** What is wrong with it when something is. */
    public Flaw flaw() {
        return flaw;
    }

    /** Its name in files, ids and texts. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
