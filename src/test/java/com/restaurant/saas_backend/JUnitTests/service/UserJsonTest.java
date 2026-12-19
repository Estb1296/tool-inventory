package com.restaurant.saas_backend.JUnitTests.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class UserJsonTest {

    @Test
    void passwordHashIsNotSerialized() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setEmail("a@example.com");
        user.setPasswordHash("$2a$10$secrethash");
        user.setRole(Role.ROLE_CUSTOMER);

        String json = new ObjectMapper().writeValueAsString(user);

        assertFalse(json.contains("passwordHash"), "passwordHash field leaked: " + json);
        assertFalse(json.contains("secrethash"), "hash value leaked: " + json);
    }
}