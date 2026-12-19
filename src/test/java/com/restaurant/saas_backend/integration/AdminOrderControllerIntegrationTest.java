package com.restaurant.saas_backend.integration;

import com.restaurant.saas_backend.model.*;
import com.restaurant.saas_backend.repository.OrderRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class AdminOrderControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private UserRepository userRepository;

    private Order order1;
    private Order order2;
    private Restaurant restaurant2;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // Seed Restaurant 1
        Restaurant restaurant1 = new Restaurant();
        restaurant1.setName("Bistro One");
        restaurant1.setEmail("bistro1@test.com");
        restaurant1 = restaurantRepository.save(restaurant1);

        // Seed Restaurant 2 (for multi-tenant cross-checks)
        restaurant2 = new Restaurant();
        restaurant2.setName("Bistro Two");
        restaurant2.setEmail("bistro2@test.com");
        restaurant2 = restaurantRepository.save(restaurant2);

        // Seed Super Admin User (matching test JWT subject superadmin@system.com)
        User superAdminUser = new User();
        superAdminUser.setEmail("superadmin@system.com");
        superAdminUser.setFirstName("Super");
        superAdminUser.setLastName("Admin");
        superAdminUser.setPasswordHash("hashedPassword123!");
        superAdminUser.setRole(Role.ROLE_SUPER_ADMIN);
        superAdminUser.setRestaurant(restaurant1);
        superAdminUser.setActivated(true);
        userRepository.save(superAdminUser);

        // Seed Regular Admin User (to verify 403 Forbidden access)
        User adminUser = new User();
        adminUser.setEmail("admin@system.com");
        adminUser.setFirstName("Admin");
        adminUser.setLastName("User");
        adminUser.setPasswordHash("hashedPassword123!");
        adminUser.setRole(Role.RESTAURANT_ADMIN);
        adminUser.setRestaurant(restaurant1);
        adminUser.setActivated(true);
        userRepository.save(adminUser);

        // Seed Order 1 under Restaurant 1
        // Seed Order 1 under Restaurant 1
        order1 = new Order();
        order1.setRestaurant(restaurant1);
        order1.setOrderStatus(OrderStatus.RECEIVED);
        order1.setPaymentStatus(PaymentStatus.PAID);
        order1.setPaymentMethod(PaymentMethod.CASH);
        order1.setTableNumber(String.valueOf(5));
        order1.setTotalAmount(new BigDecimal("45.50"));
        order1 = orderRepository.save(order1);

        // Seed Order 2 under Restaurant 2
        order2 = new Order();
        order2.setRestaurant(restaurant2);
        order2.setOrderStatus(OrderStatus.IN_PREPARATION);
        order2.setPaymentStatus(PaymentStatus.PENDING);
        order2.setPaymentMethod(PaymentMethod.CARD);
        order2.setTableNumber(String.valueOf(12));
        order2.setTotalAmount(new BigDecimal("82.00"));
        order2 = orderRepository.save(order2);
    }

    // ============================================
    // SUPER ADMIN - READ OPERATIONS
    // ============================================

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void getAllOrdersInSystem_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].totalAmount", containsInAnyOrder(45.50, 82.00)));
    }

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void getOrdersForTenantByAdmin_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders/tenants/{tenantId}", restaurant2.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(order2.getId().intValue())))
                .andExpect(jsonPath("$[0].orderStatus", is("IN_PREPARATION")));
    }

    // ============================================
    // SUPER ADMIN - WRITE / OVERRIDE OPERATIONS
    // ============================================

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void forceUpdateOrderStatus_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/orders/{orderId}/force-status", order1.getId())
                        .param("status", "COMPLETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(order1.getId().intValue())))
                .andExpect(jsonPath("$.orderStatus", is("COMPLETED")));
    }

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void forceDeleteOrder_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/orders/{orderId}/force-delete", order2.getId()))
                .andExpect(status().isNoContent());

        // Verify order has been purged from repository
        mockMvc.perform(get("/api/v1/admin/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(order1.getId().intValue())));
    }

    // ============================================
    // SECURITY & AUTHORIZATION TESTS
    // ============================================

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void orderAdminEndpoints_AsRegularAdmin_ReturnsForbidden() throws Exception {
        // Regular ADMIN should be rejected because class has @PreAuthorize("hasRole('SUPER_ADMIN')")
        mockMvc.perform(get("/api/v1/admin/orders"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "staff@system.com", roles = {"STAFF"})
    void orderAdminEndpoints_AsStaff_ReturnsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders"))
                .andExpect(status().isForbidden());
    }

    @Test
    void orderAdminEndpoints_Unauthenticated_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders"))
                .andExpect(status().isUnauthorized());
    }
}