package com.lowdragmc.esexamples.ai_playground.shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.shop.Stock.Where;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import java.util.Random;
import org.junit.jupiter.api.Test;

class StockTest {

    private static final int THIEF = 42;

    /** A shop's goods in the middle of everything that may go on with them, as they are after they were saved and loaded. */
    private static Stock loaded() {
        Stock stock = new Stock();
        stock.setFlaw(Good.BREAD, 1);
        stock.put(Good.BREAD, Where.KEEPER);
        stock.put(Good.CHEESE, Where.COUNTER);
        stock.give(Good.JAM, THIEF);
        stock.put(Good.CLOCK, Where.GONE);
        stock.restockIn(Good.CLOCK, 7);
        return Stock.load(stock.save());
    }

    @Test
    void whatIsSavedIsLoaded() {
        Stock stock = loaded();
        assertEquals(Where.KEEPER, stock.where(Good.BREAD));
        assertEquals(1, stock.flaw(Good.BREAD));
        assertEquals(Where.COUNTER, stock.where(Good.CHEESE));
        assertEquals(Good.JAM, stock.heldBy(THIEF));
        assertEquals(Where.GONE, stock.where(Good.CLOCK));
        assertTrue(stock.isOnShelf(Good.DUCK));
    }

    @Test
    void whatWasInSomebodysHandsIsOnItsShelfOnceSettled() {
        Stock stock = loaded();
        stock.settle(5);
        assertTrue(stock.isOnShelf(Good.BREAD));
        assertEquals(1, stock.flaw(Good.BREAD), "it is the same bread");
        assertTrue(stock.isOnShelf(Good.CHEESE));
        assertTrue(stock.isOnShelf(Good.JAM));
        assertNull(stock.heldBy(THIEF));
        assertTrue(stock.isOnShelf(Good.DUCK));
    }

    @Test
    void whatWasOutOfTheShopComesBackOnceSettled() {
        Stock stock = loaded();
        stock.settle(5);
        Random random = new Random(1);
        for (int tick = 1; tick < 5; tick++) {
            assertFalse(stock.tick(random));
            assertEquals(Where.GONE, stock.where(Good.CLOCK));
        }
        assertTrue(stock.tick(random));
        assertTrue(stock.isOnShelf(Good.CLOCK));
    }
}
