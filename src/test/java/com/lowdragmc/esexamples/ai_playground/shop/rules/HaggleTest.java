package com.lowdragmc.esexamples.ai_playground.shop.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Answer;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Topic;
import java.util.Random;
import org.junit.jupiter.api.Test;

class HaggleTest {

    private static Haggle over(Good good, boolean flawed, long seed) {
        return new Haggle(good, Topic.FEATHERS, flawed, 0, new Random(seed));
    }

    @Test
    void whatIsAskedIsTaken() {
        Haggle haggle = over(Good.CLOCK, false, 1);
        assertEquals(Good.CLOCK.price(), haggle.ask());
        assertEquals(Answer.SOLD, haggle.accept());
        assertTrue(haggle.isOver());
    }

    @Test
    void aFairOfferBringsThePriceDown() {
        Haggle haggle = over(Good.CLOCK, false, 1);
        assertEquals(Answer.LOWER, haggle.offer(24));
        assertTrue(haggle.ask() < Good.CLOCK.price());
        assertTrue(haggle.ask() >= haggle.least());
    }

    @Test
    void itNeverSellsBelowTheLeastItTakes() {
        for (long seed = 0; seed < 400; seed++) {
            for (Good good : Good.values()) {
                Haggle haggle = over(good, seed % 2 == 0, seed);
                if (seed % 2 == 0) {
                    haggle.pointAt(true);
                }
                for (int coins = 1; !haggle.isOver(); coins++) {
                    int least = haggle.least();
                    if (haggle.offer(coins) == Answer.SOLD) {
                        assertTrue(haggle.ask() >= least, good + " for " + haggle.ask() + " of at least " + least);
                    }
                }
            }
        }
    }

    @Test
    void anInsultCostsPatienceAndMood() {
        Haggle haggle = over(Good.CRYSTAL, false, 3);
        int patience = haggle.patience();
        assertEquals(Answer.INSULTED, haggle.offer(5));
        assertEquals(-1, haggle.mood());
        assertEquals(patience - 2, haggle.patience());
        assertEquals(Good.CRYSTAL.price(), haggle.ask());
    }

    @Test
    void theSameOfferAgainIsNoOffer() {
        Haggle haggle = over(Good.CRYSTAL, false, 3);
        haggle.offer(32);
        int ask = haggle.ask();
        assertEquals(Answer.AGAIN, haggle.offer(32));
        assertEquals(ask, haggle.ask());
    }

    @Test
    void onlyItsPrideIsFlattered() {
        Haggle haggle = over(Good.TEAPOT, false, 4);
        assertEquals(Answer.UNMOVED, haggle.praise(Topic.SHOP));
        assertEquals(Good.TEAPOT.price(), haggle.ask());
        assertEquals(Answer.FLATTERED, haggle.praise(Topic.FEATHERS));
        assertTrue(haggle.ask() < Good.TEAPOT.price());
        assertEquals(1, haggle.mood());
        assertEquals(Answer.SEES_THROUGH, haggle.praise(Topic.WISDOM));
        assertEquals(0, haggle.mood());
    }

    @Test
    void aFlawIsAdmittedOnce() {
        Haggle haggle = over(Good.BOOTS, true, 5);
        assertEquals(Answer.NO_FLAW, haggle.pointAt(false));
        assertEquals(Answer.ADMITS, haggle.pointAt(true));
        int ask = haggle.ask();
        assertTrue(ask < Good.BOOTS.price() * 0.9f);
        assertEquals(Answer.KNOWN, haggle.pointAt(true));
        assertEquals(ask, haggle.ask());
        assertEquals(Answer.NO_FLAW, over(Good.BOOTS, false, 5).pointAt(true));
    }

    @Test
    void whoTurnsToGoIsCalledBackOnceIfTheOfferWasFair() {
        Haggle haggle = over(Good.CLOCK, false, 6);
        haggle.offer(26);
        haggle.offer(30);
        int ask = haggle.ask();
        assertEquals(Answer.CALLS_BACK, haggle.walkAway());
        assertTrue(haggle.ask() < ask);
        assertFalse(haggle.isOver());
        assertEquals(Answer.LETS_GO, haggle.walkAway());
        assertTrue(haggle.isOver());
        assertEquals(Answer.LETS_GO, over(Good.CLOCK, false, 6).walkAway());
    }

    @Test
    void itsPatienceEnds() {
        for (long seed = 0; seed < 200; seed++) {
            Haggle haggle = over(Good.ASTROLABE, false, seed);
            int rounds = 0;
            while (!haggle.isOver()) {
                haggle.offer(1);
                assertTrue(++rounds < 12);
            }
        }
    }

    @Test
    void itsEyesWidenTowardsTheLeastItTakes() {
        assertEquals(0f, Haggle.delight(10, 30, 46));
        assertEquals(1f, Haggle.delight(30, 30, 46));
        assertEquals(1f, Haggle.delight(44, 30, 46));
        float before = 0f;
        for (int offer = 20; offer <= 30; offer++) {
            float now = Haggle.delight(offer, 30, 46);
            assertTrue(now >= before);
            before = now;
        }
    }
}
