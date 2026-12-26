package com.lowdragmc.esexamples.ai_playground.shop;

import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import java.util.EnumMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/** Where every good is, and what is wrong with it. */
public final class Stock {

    public enum Where {
        SHELF,
        /** In the keeper's wings or talons. */
        KEEPER,
        COUNTER,
        /** Under a thief's arm. */
        THIEF,
        /** Out of the shop: bought, or stolen for good. */
        GONE
    }

    /** One good's state. */
    private static final class Item {
        Where where = Where.SHELF;
        /** The thief, by the entity's number. */
        int holder = -1;
        /** Which of its places is flawed, or -1. */
        int flaw = -1;
        /** On the server: ticks until it is on its shelf again. */
        int back;
    }

    /** What part of the goods has something wrong with it. */
    private static final float FLAWED = 0.5f;

    private final Map<Good, Item> items = new EnumMap<>(Good.class);

    public Stock() {
        for (Good good : Good.values()) {
            items.put(good, new Item());
        }
    }

    public Where where(Good good) {
        return items.get(good).where;
    }

    public boolean isOnShelf(Good good) {
        return where(good) == Where.SHELF;
    }

    /** The number of the entity that has {@code good} under its arm, or -1. */
    public int holder(Good good) {
        return items.get(good).holder;
    }

    /** What {@code entity} has under its arm, or null. */
    public Good heldBy(int entity) {
        for (Map.Entry<Good, Item> entry : items.entrySet()) {
            if (entry.getValue().where == Where.THIEF && entry.getValue().holder == entity) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** Which place of {@code good} is flawed, or -1. */
    public int flaw(Good good) {
        return items.get(good).flaw;
    }

    void put(Good good, Where where) {
        Item item = items.get(good);
        item.where = where;
        item.holder = -1;
        item.back = 0;
    }

    void give(Good good, int thief) {
        put(good, Where.THIEF);
        items.get(good).holder = thief;
    }

    /** It comes back on its shelf after {@code ticks}, another of its kind. */
    void restockIn(Good good, int ticks) {
        items.get(good).back = ticks;
    }

    /** Ticks; returns whether something came back. */
    boolean tick(RandomGenerator random) {
        boolean came = false;
        for (Item item : items.values()) {
            if (item.back > 0 && --item.back == 0) {
                item.where = Where.SHELF;
                item.holder = -1;
                item.flaw = roll(random);
                came = true;
            }
        }
        return came;
    }

    /** Everything that is out of the shop is on its shelf again, and nobody knows what is wrong with which. */
    void renew(RandomGenerator random) {
        for (Item item : items.values()) {
            if (item.where == Where.GONE) {
                item.where = Where.SHELF;
                item.back = 0;
            }
            if (item.where == Where.SHELF) {
                item.flaw = roll(random);
            }
        }
    }

    /** Whatever was in somebody's hands or on the counter is on its shelf, and what is out of the shop comes back after {@code ticks}. */
    void settle(int ticks) {
        for (Good good : Good.values()) {
            if (where(good) == Where.GONE) {
                restockIn(good, ticks);
            } else {
                put(good, Where.SHELF);
            }
        }
    }

    /** @param spot which of its places is flawed from now on, or -1 */
    public void setFlaw(Good good, int spot) {
        items.get(good).flaw = spot;
    }

    private static int roll(RandomGenerator random) {
        return random.nextFloat() < FLAWED ? random.nextInt(Good.SPOTS) : -1;
    }

    public String save() {
        StringBuilder out = new StringBuilder();
        for (Item item : items.values()) {
            out.append(out.isEmpty() ? "" : " ").append(item.where.ordinal()).append(',').append(item.holder).append(',').append(item.flaw);
        }
        return out.toString();
    }

    /** As {@link #save} wrote it; what it cannot read stays on its shelf. */
    public static Stock load(String line) {
        Stock stock = new Stock();
        String[] parts = line.split(" ");
        for (Good good : Good.values()) {
            if (good.ordinal() < parts.length) {
                String[] numbers = parts[good.ordinal()].split(",");
                if (numbers.length == 3) {
                    Item item = stock.items.get(good);
                    item.where = Where.values()[Math.clamp(Integer.parseInt(numbers[0]), 0, Where.values().length - 1)];
                    item.holder = Integer.parseInt(numbers[1]);
                    item.flaw = Integer.parseInt(numbers[2]);
                }
            }
        }
        return stock;
    }
}
