package com.lowdragmc.esexamples.ai_playground.shop.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Answer;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Topic;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ErrandTest {

    private static final int DAYS = 4000;

    /** What a customer pays for a good, or -1 when it was put away. */
    private interface Customer {
        int pay(Haggle haggle, boolean flawed, Random random);
    }

    /** Takes the first price. */
    private static final Customer SHY = (haggle, flawed, random) -> {
        haggle.accept();
        return haggle.ask();
    };

    /** Offers half and goes up by a little, never looks at the good and never says a kind word. */
    private static final Customer PLAIN = (haggle, flawed, random) -> {
        int offer = Math.round(haggle.good().price() * 0.5f);
        while (!haggle.isOver()) {
            if (haggle.isFirm()) {
                haggle.accept();
                break;
            }
            haggle.offer(offer);
            offer += Math.max(1, haggle.good().price() / 14);
        }
        return haggle.ask();
    };

    /** Finds the flaw, praises twice, reads its eyes, and turns to go once. */
    private static final Customer CLEVER = (haggle, flawed, random) -> {
        if (flawed) {
            haggle.pointAt(true);
        }
        Topic first = Topic.values()[random.nextInt(3)];
        if (haggle.praise(first) != Answer.FLATTERED) {
            haggle.praise(Topic.values()[(first.ordinal() + 1) % 3]);
        }
        int offer = 1;
        while (Haggle.delight(offer, haggle.least(), haggle.ask()) < 0.8f) {
            offer++;
        }
        while (!haggle.isOver() && !haggle.isFirm()) {
            haggle.offer(offer);
            offer = Math.min(offer + 1, haggle.ask());
        }
        if (!haggle.isOver()) {
            haggle.walkAway();
            haggle.accept();
        }
        return haggle.ask();
    };

    private static float share(Errand errand, Customer customer) {
        Random random = new Random(7);
        int done = 0;
        for (int day = 0; day < DAYS; day++) {
            int purse = errand.purse();
            Topic pride = Topic.values()[random.nextInt(3)];
            for (Good good : errand.list()) {
                boolean flawed = random.nextBoolean();
                purse -= customer.pay(new Haggle(good, pride, flawed, 0, random), flawed, random);
            }
            done += purse >= 0 ? 1 : 0;
        }
        return done / (float) DAYS;
    }

    @Test
    void thePurseIsTooSmallForThePrices() {
        for (Errand errand : Errand.values()) {
            assertTrue(errand.purse() < errand.listPrice() * 0.8f);
            assertEquals(0f, share(errand, SHY));
        }
    }

    @Test
    void haggingWellIsEnough() {
        for (Errand errand : Errand.values()) {
            float share = share(errand, CLEVER);
            assertTrue(share > 0.93f, errand + ": " + share);
        }
    }

    @Test
    void theFirstErrandForgivesAndTheLastDoesNot() {
        float first = share(Errand.BREAKFAST, PLAIN);
        float last = share(Errand.FESTIVAL, PLAIN);
        assertTrue(first > 0.55f, "breakfast " + first);
        assertTrue(last < 0.45f, "festival " + last);
    }

    @Test
    void theErrandIsDoneWithTheLastGood() {
        Shopping shopping = new Shopping(Errand.BREAKFAST);
        assertTrue(shopping.buy(Good.BREAD, 5));
        assertTrue(shopping.buy(Good.JAM, 8));
        assertFalse(shopping.buy(Good.JAM, 1), "nobody buys the same thing twice");
        assertNull(shopping.title());
        assertFalse(shopping.buy(Good.CHEESE, 15), "14 coins are left");
        assertTrue(shopping.buy(Good.CHEESE, 9));
        assertEquals(Shopping.State.WON, shopping.state());
        assertEquals(5, shopping.purse());
        assertEquals(3, shopping.stars());
        assertEquals(Title.SILVER_TONGUE, shopping.title());
    }

    @Test
    void aTitleForEveryWay() {
        Shopping shadow = new Shopping(Errand.BREAKFAST);
        Errand.BREAKFAST.list().forEach(shadow::steal);
        assertEquals(Title.SHADOW, shadow.title());

        Shopping magpie = new Shopping(Errand.BREAKFAST);
        magpie.steal(Good.BREAD);
        magpie.buy(Good.JAM, 12);
        magpie.buy(Good.CHEESE, 12);
        assertEquals(Title.MAGPIE, magpie.title());

        Shopping honest = new Shopping(Errand.BREAKFAST);
        honest.buy(Good.BREAD, 7);
        honest.buy(Good.JAM, 9);
        honest.buy(Good.CHEESE, 11);
        assertEquals(Title.HONEST_SOUL, honest.title());
        assertEquals(2, honest.stars());

        Shopping wet = new Shopping(Errand.BREAKFAST);
        assertEquals(Shopping.FINE, wet.caught());
        Errand.BREAKFAST.list().forEach(wet::steal);
        assertEquals(Title.WET_FEET, wet.title());
    }

    @Test
    void threeStrikesAndTheCandleEndIt() {
        Shopping thief = new Shopping(Errand.BREAKFAST);
        assertEquals(10, thief.caught());
        assertEquals(10, thief.caught());
        assertEquals(7, thief.caught(), "no more than is there");
        assertEquals(Shopping.State.BARRED, thief.state());

        Shopping slow = new Shopping(Errand.BREAKFAST);
        for (int i = 0; i < Errand.BREAKFAST.seconds() * 20; i++) {
            assertTrue(slow.isRunning());
            slow.tick();
        }
        assertEquals(Shopping.State.CLOSED, slow.state());
        slow.steal(Good.BREAD);
        assertFalse(slow.has(Good.BREAD));
    }

    @Test
    void anErrandIsKeptAsOneLine() {
        Shopping shopping = new Shopping(Errand.FESTIVAL);
        shopping.buy(Good.DUCK, 9);
        shopping.steal(Good.CLOCK);
        shopping.caught();
        shopping.tick();
        Shopping again = Shopping.load(shopping.save());
        assertEquals(shopping.save(), again.save());
        assertEquals(9, again.paidFor(Good.DUCK));
        assertTrue(again.wasStolen(Good.CLOCK));
        assertEquals(1, again.strikes());
        assertThrows(IllegalArgumentException.class, () -> Shopping.load("nonsense"));
    }
}
