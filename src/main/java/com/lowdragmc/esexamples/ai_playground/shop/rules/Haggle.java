package com.lowdragmc.esexamples.ai_playground.shop.rules;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

/**
 * Haggling over one good. The owl knows the least it would take and never says so, but its eyes do: they widen as an offer
 * comes near it ({@link #delight}). It comes down a part of the way at each offer, loses patience at each, and more of it
 * at a bad one.
 */
public final class Haggle {

    /** What the owl can be praised for. One of them is its pride today. */
    public enum Topic {
        FEATHERS,
        SHOP,
        WISDOM
    }

    /** What it answers. */
    public enum Answer {
        /** Names its price. */
        ASKS,
        SOLD,
        /** Comes down. */
        LOWER,
        /** Does not go any lower: take it or leave it. */
        FIRM,
        /** An offer far too low. */
        INSULTED,
        /** No more than was offered before. */
        AGAIN,
        /** Praised for its pride. */
        FLATTERED,
        /** Praised for something it does not care for. */
        UNMOVED,
        /** Praised once too often. */
        SEES_THROUGH,
        /** Shown a flaw that is there. */
        ADMITS,
        /** Shown one that is not. */
        NO_FLAW,
        /** Shown the same one again. */
        KNOWN,
        /** The customer turns to go, and is called back with a better price. */
        CALLS_BACK,
        LETS_GO,
        /** Has had enough: the good goes back to its place. */
        PUTS_AWAY
    }

    /** The least it takes, as a part of the price. */
    private static final float FLOOR_FROM = 0.54f;
    private static final float FLOOR_TO = 0.66f;
    /** An offer below this part of what it asks for is an insult. */
    private static final float INSULT = 0.46f;
    private static final float FLAW_ASK = 0.84f;
    private static final float FLAW_FLOOR = 0.80f;
    private static final float PRIDE_ASK = 0.93f;
    private static final float PRIDE_FLOOR = 0.94f;
    /** How near an offer must be, as a part of the price, for the owl to call one back. */
    private static final float NEAR = 0.24f;

    private final Good good;
    private final Topic pride;
    private final boolean flawed;
    private final Set<Topic> praised = EnumSet.noneOf(Topic.class);

    private float floor;
    private int ask;
    private int offered;
    private int patience;
    /** From -3, offended, to 3, delighted. */
    private int mood;
    private boolean flawShown;
    private boolean wentOnce;
    private boolean over;

    /**
     * @param pride what the owl is proud of today
     * @param flawed whether something is wrong with {@code good}
     * @param mood how it feels about this customer: -3 to 3
     */
    public Haggle(Good good, Topic pride, boolean flawed, int mood, Random random) {
        this.good = good;
        this.pride = pride;
        this.flawed = flawed;
        this.mood = Math.clamp(mood, -3, 3);
        float share = FLOOR_FROM + (FLOOR_TO - FLOOR_FROM) * random.nextFloat() - 0.015f * this.mood;
        floor = good.price() * share;
        ask = good.price();
        patience = 5 + random.nextInt(2) + (this.mood > 0 ? 1 : 0);
    }

    public Good good() {
        return good;
    }

    /** What it asks now. */
    public int ask() {
        return ask;
    }

    /** The best offer so far, 0 before the first. */
    public int offered() {
        return offered;
    }

    public int mood() {
        return mood;
    }

    /** How many more bad moments it bears; at 0 its price is the last. */
    public int patience() {
        return patience;
    }

    public boolean isOver() {
        return over;
    }

    public boolean isFirm() {
        return patience <= 0;
    }

    public boolean flawShown() {
        return flawShown;
    }

    public boolean hasPraised(Topic topic) {
        return praised.contains(topic);
    }

    /** The least it takes, in coins. */
    public int least() {
        return Math.min(ask, Math.max(1, (int) Math.ceil(floor)));
    }

    /** What its eyes say to {@code offer}: 0 nothing, 1 that it would take it. */
    public static float delight(int offer, int least, int ask) {
        float from = least * 0.72f;
        float t = Math.clamp((offer - from) / Math.max(1f, Math.min(ask, least) - from), 0f, 1f);
        return t * t;
    }

    /** The customer pays what is asked. */
    public Answer accept() {
        if (over) {
            return Answer.PUTS_AWAY;
        }
        over = true;
        return Answer.SOLD;
    }

    /** The customer offers {@code coins}. */
    public Answer offer(int coins) {
        if (over) {
            return Answer.PUTS_AWAY;
        }
        if (coins >= ask) {
            return accept();
        }
        if (coins <= offered) {
            return annoyed(1, Answer.AGAIN);
        }
        if (coins < ask * INSULT) {
            mood = Math.max(-3, mood - 1);
            return annoyed(2, Answer.INSULTED);
        }
        offered = coins;
        if (isFirm()) {
            // it said so
            return putAway();
        }
        patience--;
        int least = least();
        // it goes down towards the offer, but no further than it can
        float to = Math.max(least, coins);
        float part = Math.clamp(0.34f + 0.05f * mood, 0.2f, 0.5f);
        int lower = Math.max(least, Math.round(ask - (ask - to) * part));
        if (coins >= lower || coins >= least && lower - coins <= Math.max(1, good.price() / 20)) {
            ask = coins;
            return accept();
        }
        boolean moved = lower < ask;
        ask = lower;
        return isFirm() || !moved ? firm() : Answer.LOWER;
    }

    /** The customer praises the owl's {@code topic}. */
    public Answer praise(Topic topic) {
        if (over) {
            return Answer.PUTS_AWAY;
        }
        if (!praised.add(topic) || praised.size() > 2) {
            mood = Math.max(-3, mood - 1);
            return annoyed(1, Answer.SEES_THROUGH);
        }
        if (topic != pride) {
            return Answer.UNMOVED;
        }
        mood = Math.min(3, mood + 1);
        patience++;
        cheaper(PRIDE_ASK, PRIDE_FLOOR);
        return Answer.FLATTERED;
    }

    /** The customer shows a place on the good; {@code there} says whether that is where its flaw is. */
    public Answer pointAt(boolean there) {
        if (over) {
            return Answer.PUTS_AWAY;
        }
        if (!there || !flawed) {
            mood = Math.max(-3, mood - 1);
            return annoyed(1, Answer.NO_FLAW);
        }
        if (flawShown) {
            return Answer.KNOWN;
        }
        flawShown = true;
        patience++;
        cheaper(FLAW_ASK, FLAW_FLOOR);
        return Answer.ADMITS;
    }

    /** The customer turns to go. Once, and with a fair offer on the counter, that is the best thing to do. */
    public Answer walkAway() {
        if (over) {
            return Answer.LETS_GO;
        }
        if (!wentOnce && offered > 0 && ask - offered <= good.price() * NEAR && ask > least()) {
            wentOnce = true;
            ask = Math.max(least(), Math.round((ask + offered) / 2f));
            patience = Math.max(patience, 1);
            return Answer.CALLS_BACK;
        }
        over = true;
        return Answer.LETS_GO;
    }

    private void cheaper(float ofAsk, float ofFloor) {
        floor *= ofFloor;
        ask = Math.max(least(), Math.round(ask * ofAsk));
    }

    private Answer annoyed(int much, Answer answer) {
        if (isFirm()) {
            return putAway();
        }
        patience = Math.max(0, patience - much);
        return answer;
    }

    private Answer firm() {
        patience = 0;
        return Answer.FIRM;
    }

    private Answer putAway() {
        over = true;
        mood = Math.max(-3, mood - 1);
        return Answer.PUTS_AWAY;
    }
}
