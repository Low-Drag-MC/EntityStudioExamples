package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import org.jetbrains.annotations.Nullable;

/** What this client's player is told in words, for as long as it is worth it. */
final class Notices {

    /** A fish somebody landed, as its card has it. */
    record Card(Kind kind, float size, String by, boolean mine, boolean isNew, boolean record) {}

    /** @param tone 0 for a hint, 1 for something bad, 2 for something good */
    record Word(String key, int tone, Object... with) {}

    private static final int WORDS = 50;
    private static final int CARDS = 110;
    private static final int WET = 24;
    private static final int INK = 56;

    @Nullable
    private Word word;
    private int wordFor;
    @Nullable
    private Card card;
    private int cardFor;
    private int wet;
    private int bite;
    private int ink;
    private int won = -1;

    void say(String key, int tone, Object... with) {
        word = new Word(key, tone, with);
        wordFor = WORDS;
    }

    void caught(Card card) {
        this.card = card;
        cardFor = CARDS;
        wordFor = 0;
    }

    void wet() {
        wet = WET;
        say("wet", 0);
    }

    void bites() {
        bite = 14;
        wordFor = 0;
    }

    void inks() {
        ink = INK;
    }

    void won() {
        won = 0;
        wordFor = 0;
    }

    /** Nothing of what was before is of any concern now. */
    void again() {
        won = -1;
        cardFor = wordFor = wet = bite = ink = 0;
    }

    void tick() {
        wordFor = Math.max(0, wordFor - 1);
        cardFor = Math.max(0, cardFor - 1);
        wet = Math.max(0, wet - 1);
        bite = Math.max(0, bite - 1);
        ink = Math.max(0, ink - 1);
        if (won >= 0) {
            won++;
        }
    }

    @Nullable
    Word word() {
        return wordFor > 0 ? word : null;
    }

    @Nullable
    Card card() {
        return cardFor > 0 ? card : null;
    }

    /** How much of the picture is water, from 0 to 1. */
    float wetness(float partial) {
        float left = Math.max(0f, wet - partial) / WET;
        return Math.min(1f, left * 1.8f);
    }

    /** How thick the squid's ink is before one's eyes, 0 to 1. */
    float ink() {
        return Math.min(1f, 1.6f * ink / INK);
    }

    boolean isBitten() {
        return bite > 0;
    }

    /** Ticks since the message was taken, or −1. */
    int sinceWon() {
        return won;
    }
}
