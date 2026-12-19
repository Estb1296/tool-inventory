package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.service.OrderAccess;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderAccessTest {

    private static final String TOKEN = "3f2c9e1a-8d4b-4c7e-9a1f-2b6d5e8c0a11";

    private User owner;
    private User otherCustomer;
    private Order order;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(6L);
        owner.setEmail("owner@example.com");

        otherCustomer = new User();
        otherCustomer.setId(9L);
        otherCustomer.setEmail("other@example.com");

        order = new Order();
        order.setId(100L);
        order.setUser(owner);
        order.setAccessToken(TOKEN);
    }

    @Test
    @DisplayName("Logged-in owner gets access without a token")
    void loggedInOwner_gets_access() {
        assertTrue(OrderAccess.canAccess(order, owner, null));
    }

    @Test
    @DisplayName("Different logged-in customer gets no access without a token")
    void differentLoggedInCustomer_gets_no_access() {
        assertFalse(OrderAccess.canAccess(order, otherCustomer, null));
    }

    @Test
    @DisplayName("Guest with the right token gets access")
    void guestWithRightToken_gets_access() {
        assertTrue(OrderAccess.canAccess(order, null, TOKEN));
    }

    @Test
    @DisplayName("Guest with a wrong token gets no access")
    void guestWithWrongToken_gets_no_access() {
        assertFalse(OrderAccess.canAccess(order, null, "not-the-right-token"));
    }

    @Test
    @DisplayName("Guest with no token gets no access")
    void guestWithNoToken_gets_no_access() {
        assertFalse(OrderAccess.canAccess(order, null, null));
    }

    @Test
    @DisplayName("Guest gets no access to an order that was created without a token")
    void orderWithoutStoredToken_gets_no_access_to_guest() {
        order.setAccessToken(null);
        assertFalse(OrderAccess.canAccess(order, null, TOKEN));
    }
}