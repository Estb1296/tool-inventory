package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.CustomUserDetailsService.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.securityContext;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class CustomerUserControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private User customerUser;
    private User staffUser;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // Create and save a dummy Restaurant with all required fields
        Restaurant testRestaurant = new Restaurant();
        testRestaurant.setName("Test Restaurant");
        testRestaurant.setEmail("restaurant@test.com"); // Set required non-null email field
        // Add phone/address if required:

        testRestaurant = restaurantRepository.save(testRestaurant);

        // Create Customer User
        customerUser = new User();
        customerUser.setRestaurant(testRestaurant);
        customerUser.setEmail("customer@test.com");
        customerUser.setPasswordHash("hashed_password_123");
        customerUser.setFirstName("Jane");
        customerUser.setLastName("Doe");
        customerUser.setPhone("1234567890");
        customerUser.setActivated(true);
        customerUser.setRole(Role.ROLE_CUSTOMER);
        customerUser = userRepository.save(customerUser);

        // Create Staff User
        staffUser = new User();
        staffUser.setRestaurant(testRestaurant);
        staffUser.setEmail("staff@test.com");
        staffUser.setPasswordHash("hashed_password_123");
        staffUser.setFirstName("John");
        staffUser.setLastName("Staff");
        staffUser.setPhone("0987654321");
        staffUser.setActivated(true);
        staffUser.setRole(Role.ROLE_STAFF);
        staffUser = userRepository.save(staffUser);
    }
    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    protected RequestPostProcessor authenticatedUser(User user) {
        return request -> {
            CustomUserDetails principal = new CustomUserDetails(
                    user.getId(),
                    user.getEmail(),
                    user.getPasswordHash(),
                    user.getRestaurant() != null ? user.getRestaurant().getId() : null,
                    List.of(new SimpleGrantedAuthority(user.getRole().name()))
            );

            org.springframework.security.authentication.UsernamePasswordAuthenticationToken auth =
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            principal, null, principal.getAuthorities()
                    );

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);

            return securityContext(context).postProcessRequest(request);
        };
    }

    // =========================================================================
    // GET /api/v1/customers/me
    // =========================================================================
    @Nested
    @DisplayName("GET /api/v1/customers/me - Fetch Profile Tests")
    class GetMyProfileTests {

        @Test
        @DisplayName("When unauthenticated -> Should return 401 Unauthorized")
        void getMyProfile_Unauthenticated_ReturnsUnauthorized() throws Exception {
            mockMvc.perform(get("/api/v1/customers/me"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("When user has non-customer role -> Should return 403 Forbidden")
        void getMyProfile_NonCustomerRole_ReturnsForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/customers/me")
                            .with(authenticatedUser(staffUser)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("When authenticated as Customer -> Should return customer profile with 200 OK")
        void getMyProfile_ValidCustomer_ReturnsProfile() throws Exception {
            mockMvc.perform(get("/api/v1/customers/me")
                            .with(authenticatedUser(customerUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email", is("customer@test.com")))
                    .andExpect(jsonPath("$.firstName", is("Jane")))
                    .andExpect(jsonPath("$.lastName", is("Doe")))
                    .andExpect(jsonPath("$.phone", is("1234567890")));
        }
    }

    // =========================================================================
    // PUT /api/v1/customers/me
    // =========================================================================
    @Nested
    @DisplayName("PUT /api/v1/customers/me - Update Profile Tests")
    class UpdateMyProfileTests {

        @Test
        @DisplayName("When unauthenticated -> Should return 401 Unauthorized")
        void updateMyProfile_Unauthenticated_ReturnsUnauthorized() throws Exception {
            User updates = new User();
            updates.setFirstName("UpdatedFirstName");

            mockMvc.perform(put("/api/v1/customers/me")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updates)))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("When user has non-customer role -> Should return 403 Forbidden")
        void updateMyProfile_NonCustomerRole_ReturnsForbidden() throws Exception {
            User updates = new User();
            updates.setFirstName("UpdatedFirstName");

            mockMvc.perform(put("/api/v1/customers/me")
                            .with(authenticatedUser(staffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updates)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("When authenticated as Customer -> Should update permitted profile fields with 200 OK")
        void updateMyProfile_ValidCustomer_UpdatesProfileSuccessfully() throws Exception {
            User updates = new User();
            updates.setFirstName("JaneUpdated");
            updates.setLastName("DoeUpdated");
            updates.setPhone("9998887777");

            mockMvc.perform(put("/api/v1/customers/me")
                            .with(authenticatedUser(customerUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updates)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName", is("JaneUpdated")))
                    .andExpect(jsonPath("$.lastName", is("DoeUpdated")))
                    .andExpect(jsonPath("$.phone", is("9998887777")))
                    .andExpect(jsonPath("$.email", is("customer@test.com")));
        }
    }
}