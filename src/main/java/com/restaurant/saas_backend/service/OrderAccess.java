package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.model.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class OrderAccess {

    private OrderAccess() {}

    /**
     * A customer may act on an order if they are the logged-in user who placed it,
     * or if they present the access token that was issued at checkout.
     * Returns false when neither matches, and the caller should respond with 404.
     */
    public static boolean canAccess(Order order, User currentUser, String presentedToken) {
        if (currentUser != null && order.getUser() != null
                && order.getUser().getId().equals(currentUser.getId())) {
            return true;
        }
        if (presentedToken == null || order.getAccessToken() == null) {
            return false;
        }
        return MessageDigest.isEqual(
                order.getAccessToken().getBytes(StandardCharsets.UTF_8),
                presentedToken.getBytes(StandardCharsets.UTF_8));
    }
}
