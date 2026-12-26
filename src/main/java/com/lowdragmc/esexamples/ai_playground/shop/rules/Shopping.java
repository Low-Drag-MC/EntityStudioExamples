package com.lowdragmc.esexamples.ai_playground.shop.rules;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/** One customer's errand: what they have of the list and how they got it, their purse, their strikes and their candle. */
public final class Shopping {

    public enum State {
        RUNNING,
        WON,
        /** Thrown out: three strikes. */
        BARRED,
        /** The candle went out first. */
        CLOSED,
        GIVEN_UP
    }

    /** How often one may be caught before one is thrown out for good. */
    public static final int STRIKES = 3;
    /** What being caught costs, as far as the purse goes. */
    public static final int FINE = 10;
    /** The part of the purse that has to be left for the star of thrift. */
    private static final float THRIFT = 0.15f;
    /** The part of the price below which one has a silver tongue. */
    private static final float SILVER = 0.66f;

    /** What a stolen good stands for in {@link #got}. */
    private static final int STOLEN = -1;

    private final Errand errand;
    private final Map<Good, Integer> got = new EnumMap<>(Good.class);
    private int purse;
    private int strikes;
    private int ticksLeft;
    private State state = State.RUNNING;

    public Shopping(Errand errand) {
        this.errand = errand;
        purse = errand.purse();
        ticksLeft = errand.seconds() * 20;
    }

    public Errand errand() {
        return errand;
    }

    public State state() {
        return state;
    }

    public boolean isRunning() {
        return state == State.RUNNING;
    }

    public int purse() {
        return purse;
    }

    public int strikes() {
        return strikes;
    }

    public int ticksLeft() {
        return ticksLeft;
    }

    /** From 1, just lit, to 0. */
    public float candle() {
        return ticksLeft / (errand.seconds() * 20f);
    }

    public boolean has(Good good) {
        return got.containsKey(good);
    }

    /** Whether {@code good} is on the list and still to be got. */
    public boolean wants(Good good) {
        return isRunning() && errand.list().contains(good) && !has(good);
    }

    public Set<Good> goods() {
        return got.keySet();
    }

    public boolean wasStolen(Good good) {
        return got.getOrDefault(good, 0) == STOLEN;
    }

    /** What was paid for {@code good}; 0 for what was not. */
    public int paidFor(Good good) {
        return Math.max(0, got.getOrDefault(good, 0));
    }

    public int paid() {
        return got.values().stream().mapToInt(price -> Math.max(0, price)).sum();
    }

    public int stolen() {
        return (int) got.values().stream().filter(price -> price == STOLEN).count();
    }

    /** Whether it is theirs now: false when the purse cannot pay it. Also what is not on the list may be bought. */
    public boolean buy(Good good, int price) {
        if (!isRunning() || price > purse || price < 0 || has(good)) {
            return false;
        }
        purse -= price;
        got.put(good, price);
        checkDone();
        return true;
    }

    /** They got away with {@code good}. */
    public void steal(Good good) {
        if (isRunning() && !has(good)) {
            got.put(good, STOLEN);
            checkDone();
        }
    }

    /** They were caught: a strike, and a fine. Returns what they paid of it. */
    public int caught() {
        if (!isRunning()) {
            return 0;
        }
        int fine = Math.min(FINE, purse);
        purse -= fine;
        strikes++;
        if (strikes >= STRIKES) {
            state = State.BARRED;
        }
        return fine;
    }

    /** The candle burns on by a tick. */
    public void tick() {
        if (isRunning() && --ticksLeft <= 0) {
            ticksLeft = 0;
            state = State.CLOSED;
        }
    }

    public void giveUp() {
        if (isRunning()) {
            state = State.GIVEN_UP;
        }
    }

    private void checkDone() {
        if (got.keySet().containsAll(errand.list())) {
            state = State.WON;
        }
    }

    // ---- how it was done

    /** One star for the goods themselves. */
    public boolean isStarred() {
        return state == State.WON;
    }

    /** One for never having been caught. */
    public boolean isClean() {
        return state == State.WON && strikes == 0;
    }

    /** One for a purse that is not empty. */
    public boolean isThrifty() {
        return state == State.WON && purse >= Math.ceil(errand.purse() * THRIFT);
    }

    public int stars() {
        return (isStarred() ? 1 : 0) + (isClean() ? 1 : 0) + (isThrifty() ? 1 : 0);
    }

    /** Null while there is nothing to be called anything for. */
    @Nullable
    public Title title() {
        if (state != State.WON) {
            return null;
        }
        if (strikes > 0) {
            return strikes == 1 ? Title.WET_FEET : Title.TROUGH_REGULAR;
        }
        if (stolen() == got.size()) {
            return Title.SHADOW;
        }
        if (stolen() > 0) {
            return Title.MAGPIE;
        }
        int worth = got.keySet().stream().mapToInt(Good::price).sum();
        return paid() <= worth * SILVER ? Title.SILVER_TONGUE : Title.HONEST_SOUL;
    }

    // ---- as one line

    /** The time left is given in whole seconds, so that it does not change with every tick. */
    public String save() {
        StringBuilder out = new StringBuilder();
        out.append(errand.ordinal()).append(' ').append(state.ordinal()).append(' ').append(purse).append(' ')
                .append(strikes).append(' ').append((ticksLeft + 19) / 20 * 20);
        got.forEach((good, price) -> out.append(' ').append(good.ordinal()).append('=').append(price));
        return out.toString();
    }

    /** @throws IllegalArgumentException when {@code line} is none of {@link #save} */
    public static Shopping load(String line) {
        try {
            String[] parts = line.split(" ");
            Shopping shopping = new Shopping(Errand.values()[Integer.parseInt(parts[0])]);
            shopping.state = State.values()[Integer.parseInt(parts[1])];
            shopping.purse = Integer.parseInt(parts[2]);
            shopping.strikes = Integer.parseInt(parts[3]);
            shopping.ticksLeft = Integer.parseInt(parts[4]);
            for (int i = 5; i < parts.length; i++) {
                String[] pair = parts[i].split("=");
                shopping.got.put(Good.values()[Integer.parseInt(pair[0])], Integer.parseInt(pair[1]));
            }
            return shopping;
        } catch (IndexOutOfBoundsException | NumberFormatException e) {
            throw new IllegalArgumentException("not an errand: " + line, e);
        }
    }
}
