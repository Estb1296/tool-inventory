package com.restaurant.saas_backend.JUnitTests.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.controller.AuthController;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.security.jwt.TokenProvider;
import com.restaurant.saas_backend.service.UserService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(AuthController.class)
class AuthControllerRegisterTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @MockBean
    private TokenProvider tokenProvider;

    @MockBean
    private RestaurantRepository restaurantRepository;

    @ParameterizedTest
    @ValueSource(strings = {"SUPER_ADMIN", "RESTAURANT_ADMIN"})
    void registerIgnoresClientSuppliedAdminRole(String requestedRole) throws Exception {
        Restaurant restaurant = new Restaurant();
        restaurant.setId(1L);

        when(userService.existsByEmail(anyString())).thenReturn(false);
        when(restaurantRepository.findById(1L)).thenReturn(Optional.of(restaurant));
        when(userService.createUser(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(42L);
            return user;
        });

        Map<String, Object> body = Map.of(
                "restaurantId", 1,
                "email", "roletest@example.com",
                "password", "TestPass123!",
                "firstName", "Role",
                "lastName", "Test",
                "role", requestedRole
        );

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userService).createUser(captor.capture());
        assertEquals(Role.ROLE_CUSTOMER, captor.getValue().getRole(),
                "Client requested " + requestedRole + " but got a different role");
    }
}