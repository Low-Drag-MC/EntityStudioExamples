package com.lowdragmc.esexamples.ai_playground.shop;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CustomerTest {

    private static Customer away(int ticks) {
        Customer customer = new Customer(UUID.randomUUID());
        customer.away = ticks;
        return customer;
    }

    @Test
    void whoIsAwayForLongestIsForgottenFirst() {
        Customer here = away(0);
        Customer lately = away(10);
        Customer long1 = away(500);
        Customer long2 = away(400);
        List<Customer> customers = new ArrayList<>(List.of(long1, here, long2, lately));
        Customer.forget(customers, 4);
        assertEquals(4, customers.size(), "there is room for all of them");
        Customer.forget(customers, 3);
        assertEquals(List.of(here, long2, lately), customers);
        Customer.forget(customers, 2);
        assertEquals(List.of(here, lately), customers);
    }

    @Test
    void nobodyWhoIsHereIsForgotten() {
        List<Customer> customers = new ArrayList<>(List.of(away(0), away(3), away(0)));
        Customer.forget(customers, 1);
        assertEquals(2, customers.size());
        assertEquals(0, customers.get(0).away + customers.get(1).away);
    }
}
