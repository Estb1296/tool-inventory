package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.dto.CreateEmployeeRequest;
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.securityContext;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class EmployeeControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Restaurant primaryRestaurant;
    private User adminUser;
    private User staffUser;
    private User customerUser;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // 1. Setup Tenant
        primaryRestaurant = new Restaurant();
        primaryRestaurant.setName("Gourmet Kitchen");
        primaryRestaurant.setEmail("contact@gourmetkitchen.com");
        primaryRestaurant.setPhone("1234567890");
        primaryRestaurant.setAddress("123 Main St");
        primaryRestaurant.setSubscriptionStatus("ACTIVE");
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);

        // 2. Setup Authenticated Context Users
        adminUser = createUser("admin@gourmetkitchen.com", Role.ROLE_RESTAURANT_ADMIN, primaryRestaurant);
        staffUser = createUser("staff@gourmetkitchen.com", Role.ROLE_STAFF, primaryRestaurant);
        customerUser = createUser("customer@domain.com", Role.ROLE_CUSTOMER, primaryRestaurant);

        primaryRestaurant.setOwnerId(adminUser.getId());
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private User createUser(String email, Role role, Restaurant restaurant) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("hashed_password_123");
        user.setFirstName("Test");
        user.setLastName("User");
        user.setActivated(true);
        user.setRole(role);
        user.setRestaurant(restaurant);
        return userRepository.save(user);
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

    @Nested
    @DisplayName("POST /api/v1/employees - Onboard Employee")
    class OnboardEmployeeTests {

        @Test
        @DisplayName("When unauthenticated -> Returns 401 Unauthorized")
        void createEmployee_Unauthenticated_Returns401() throws Exception {
            CreateEmployeeRequest request = buildValidRequest();

            mockMvc.perform(post("/api/v1/employees")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("When role is CUSTOMER -> Returns 403 Forbidden")
        void createEmployee_CustomerRole_Returns403() throws Exception {
            CreateEmployeeRequest request = buildValidRequest();

            mockMvc.perform(post("/api/v1/employees")
                            .with(authenticatedUser(customerUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("When role is STAFF -> Returns 403 Forbidden (Prevents peer onboarding)")
        void createEmployee_StaffRole_Returns403() throws Exception {
            CreateEmployeeRequest request = buildValidRequest();

            mockMvc.perform(post("/api/v1/employees")
                            .with(authenticatedUser(staffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("When role is ADMIN -> Successfully onboard employee bound to manager's tenant")
        void createEmployee_AdminRole_Success() throws Exception {
            CreateEmployeeRequest request = buildValidRequest();

            mockMvc.perform(post("/api/v1/employees")
                            .with(authenticatedUser(adminUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.email", is("newstaff@gourmetkitchen.com")))
                    .andExpect(jsonPath("$.role", is("ROLE_STAFF")))
                    .andExpect(jsonPath("$.firstName", is("Jane")))
                    .andExpect(jsonPath("$.lastName", is("Doe")));

            // Database Assertion: Verify strict tenant binding in storage
            User savedEmployee = userRepository.findByEmail("newstaff@gourmetkitchen.com").orElse(null);
            assertNotNull(savedEmployee);
            assertNotNull(savedEmployee.getRestaurant());
            assertEquals(primaryRestaurant.getId(), savedEmployee.getRestaurant().getId());
            assertEquals(Role.ROLE_STAFF, savedEmployee.getRole());
        }

        @Test
        @DisplayName("When payload fails validation -> Returns 400 Bad Request")
        void createEmployee_InvalidPayload_Returns400() throws Exception {
            CreateEmployeeRequest request = new CreateEmployeeRequest(); // Blank fields trigger @NotBlank

            mockMvc.perform(post("/api/v1/employees")
                            .with(authenticatedUser(adminUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }
    }

    private CreateEmployeeRequest buildValidRequest() {
        CreateEmployeeRequest request = new CreateEmployeeRequest();
        request.setEmail("newstaff@gourmetkitchen.com");
        request.setPassword("SecurePass123!");
        request.setFirstName("Jane");
        request.setLastName("Doe");
        request.setPhone("5551234567");
        return request;
    }
}
