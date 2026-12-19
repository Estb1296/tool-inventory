package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.dto.LoginRequest;
import com.restaurant.saas_backend.dto.RegisterRequest;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class AuthControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Restaurant testRestaurant;
    private User seededUser;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // Seed Restaurant
        testRestaurant = new Restaurant();
        testRestaurant.setName("Bistro One");
        testRestaurant.setEmail("bistro1@test.com");
        testRestaurant = restaurantRepository.save(testRestaurant);

        // Seed Existing User for Login Tests
        // Note: Ensure your userService.createUser or passwordEncoder encodes this appropriately in actual service
        User user = new User();
        user.setEmail("user@bistro.com");
        user.setFirstName("Alex");
        user.setLastName("Smith");
        user.setPasswordHash("password123!");
        user.setRole(Role.ROLE_CUSTOMER);
        user.setRestaurant(testRestaurant);
        user.setActivated(true);
        seededUser = userService.createUser(user);
    }

    // ============================================
    // LOGIN ENDPOINT TESTS
    // ============================================

    @Test
    void login_Success_ReturnsJwtTokenAndUserPayload() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setRestaurantId(testRestaurant.getId());
        request.setEmail("user@bistro.com");
        request.setPassword("password123!");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.tokenType", is("Bearer")))
                .andExpect(jsonPath("$.userId", is(seededUser.getId().intValue())))
                .andExpect(jsonPath("$.email", is("user@bistro.com")))
                .andExpect(jsonPath("$.firstName", is("Alex")))
                .andExpect(jsonPath("$.lastName", is("Smith")))
                .andExpect(jsonPath("$.role", is("ROLE_CUSTOMER")))
                .andExpect(jsonPath("$.restaurantId", is(testRestaurant.getId().intValue())));
    }

    @Test
    void login_InvalidCredentials_Returns401Unauthorized() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setRestaurantId(testRestaurant.getId());
        request.setEmail("user@bistro.com");
        request.setPassword("wrong password");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", is("Invalid email or password")));
    }

    @Test
    void login_MissingRequiredFields_Returns400BadRequest() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setEmail("user@bistro.com");
        // Missing restaurantId and password

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Restaurant ID, email, and password are required")));
    }

    // ============================================
    // REGISTER ENDPOINT TESTS
    // ============================================

    @Test
    void register_Success_CreatesUserWithDefaultRole() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setRestaurantId(testRestaurant.getId());
        request.setEmail("newuser@bistro.com");
        request.setPassword("securePassword123!");
        request.setFirstName("Jane");
        request.setLastName("Doe");
        request.setPhone("555-0199");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId", notNullValue()))
                .andExpect(jsonPath("$.email", is("newuser@bistro.com")))
                .andExpect(jsonPath("$.firstName", is("Jane")))
                .andExpect(jsonPath("$.lastName", is("Doe")))
                .andExpect(jsonPath("$.message", is("User registered successfully")));
    }

    @Test
    void register_ExistingEmail_Returns409Conflict() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setRestaurantId(testRestaurant.getId());
        request.setEmail("user@bistro.com"); // Already exists
        request.setPassword("password123!");
        request.setFirstName("Duplicate");
        request.setLastName("User");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("User with this email already exists")));
    }

    @Test
    void register_MissingRequiredFields_Returns400BadRequest() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("newuser@bistro.com");
        // Missing restaurantId and password

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Restaurant ID, email, and password are required")));
    }
}
