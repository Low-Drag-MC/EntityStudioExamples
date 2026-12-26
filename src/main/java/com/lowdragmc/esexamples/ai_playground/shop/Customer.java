package com.lowdragmc.esexamples.ai_playground.shop;

import com.lowdragmc.esexamples.ai_playground.shop.rules.Errand;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Shopping;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Suspicion;
import java.util.Collection;
import java.util.Comparator;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Somebody in the shop, or on an errand of it. The first part is sent to the clients, the second the server keeps. */
public final class Customer {

    /** In how many steps the suspicion is sent. */
    private static final int STEPS = 20;

    private final UUID id;
    /** Their entity's number, or -1 while they are away. */
    int entity = -1;
    /** Stands at the counter and talks. */
    boolean atCounter;
    /** The good they have a hand on, or null, and since how many ticks. */
    @Nullable
    Good reaching;
    int reached;
    @Nullable
    Shopping shopping;
    /** 0 to {@link #STEPS}. */
    private int suspected;
    /** The most stars they have had for each errand. */
    private final int[] best = new int[Errand.values().length];

    // ---- on the server

    final Suspicion suspicion = new Suspicion();
    /** How the keeper feels about them: -3 to 3. */
    int mood;
    /** Where they are in the shop, and where they were a tick ago. */
    final Vector3f at = new Vector3f();
    final Vector3f was = new Vector3f();
    boolean inside;
    /** Ticks since they were last inside, and since the keeper greeted them. */
    int outsideFor = 10000;
    int away;
    /** Has the shop's list on their screen. */
    boolean wears;
    /** Ticks for which the keeper does not turn its head for their steps. */
    int usedTo;

    Customer(UUID id) {
        this.id = id;
    }

    public UUID id() {
        return id;
    }

    public int entity() {
        return entity;
    }

    public boolean isAtCounter() {
        return atCounter;
    }

    /** The errand they are on, or have just ended; null for who only looks around. */
    @Nullable
    public Shopping shopping() {
        return shopping;
    }

    public boolean isOnErrand() {
        return shopping != null && shopping.isRunning();
    }

    @Nullable
    public Good reaching() {
        return reaching;
    }

    /** How sure the keeper is that they are up to something: 0 to 1. */
    public float suspected() {
        return suspected / (float) STEPS;
    }

    /** The most stars they have had for {@code errand}. */
    public int best(Errand errand) {
        return best[errand.ordinal()];
    }

    /** Whether there is anything of them worth keeping while they are gone. */
    boolean hasStars() {
        for (int stars : best) {
            if (stars > 0) {
                return true;
            }
        }
        return false;
    }

    /** Forgets who has been away for longest until no more than {@code most} are known; nobody who is here. */
    static void forget(Collection<Customer> customers, int most) {
        while (customers.size() > most) {
            Customer longest = customers.stream()
                    .filter(customer -> customer.away > 0)
                    .max(Comparator.comparingInt(customer -> customer.away))
                    .orElse(null);
            if (longest == null) {
                return;
            }
            customers.remove(longest);
        }
    }

    /** Their errand is over: its stars are kept when they are more than before. */
    void score() {
        int errand = shopping.errand().ordinal();
        best[errand] = Math.max(best[errand], shopping.stars());
    }

    /** Takes over what the server knows for the clients; returns whether that is new to them. */
    boolean suspect() {
        int now = Math.round(suspicion.level() * STEPS);
        boolean changed = now != suspected;
        suspected = now;
        return changed;
    }

    String save() {
        return id + "," + entity + "," + (atCounter ? 1 : 0) + "," + (reaching == null ? -1 : reaching.ordinal()) + ","
                + suspected + "," + best[0] + best[1] + best[2] + "," + (shopping == null ? "" : shopping.save());
    }

    /** @throws IllegalArgumentException when {@code line} is none of {@link #save} */
    static Customer load(String line) {
        String[] parts = line.split(",", -1);
        if (parts.length != 7) {
            throw new IllegalArgumentException("not a customer: " + line);
        }
        Customer customer = new Customer(UUID.fromString(parts[0]));
        customer.entity = Integer.parseInt(parts[1]);
        customer.atCounter = parts[2].equals("1");
        int good = Integer.parseInt(parts[3]);
        customer.reaching = good < 0 || good >= Good.values().length ? null : Good.values()[good];
        customer.suspected = Integer.parseInt(parts[4]);
        for (int i = 0; i < customer.best.length && i < parts[5].length(); i++) {
            customer.best[i] = Character.digit(parts[5].charAt(i), 10);
        }
        customer.shopping = parts[6].isEmpty() ? null : Shopping.load(parts[6]);
        return customer;
    }
}
