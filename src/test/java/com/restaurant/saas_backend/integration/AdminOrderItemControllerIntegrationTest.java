package com.restaurant.saas_backend.integration;

import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.model.OrderItem;
import com.restaurant.saas_backend.model.OrderStatus;
import com.restaurant.saas_backend.model.PaymentMethod;
import com.restaurant.saas_backend.model.PaymentStatus;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.OrderItemRepository;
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

public class AdminOrderItemControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private UserRepository userRepository;

    private Restaurant testRestaurant;
    private Order testOrder;
    private OrderItem testOrderItem1;
    private OrderItem testOrderItem2;

    @BeforeEach
    void setUp() {
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        menuItemRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // Seed Restaurant
        testRestaurant = new Restaurant();
        testRestaurant.setName("Bistro One");
        testRestaurant.setEmail("bistro1@test.com");
        testRestaurant = restaurantRepository.save(testRestaurant);

        // Seed Super Admin User
        User superAdminUser = new User();
        superAdminUser.setEmail("superadmin@system.com");
        superAdminUser.setFirstName("Super");
        superAdminUser.setLastName("Admin");
        superAdminUser.setPasswordHash("hashedPassword123!");
        superAdminUser.setRole(Role.ROLE_SUPER_ADMIN);
        superAdminUser.setRestaurant(testRestaurant);
        superAdminUser.setActivated(true);
        userRepository.save(superAdminUser);

        // Seed Regular Admin User
        User adminUser = new User();
        adminUser.setEmail("admin@system.com");
        adminUser.setFirstName("Admin");
        adminUser.setLastName("User");
        adminUser.setPasswordHash("hashedPassword123!");
        adminUser.setRole(Role.ROLE_RESTAURANT_ADMIN);
        adminUser.setRestaurant(testRestaurant);
        adminUser.setActivated(true);
        userRepository.save(adminUser);

        // Seed Category & Menu Items
        Category category = new Category();
        category.setName("Entrees");
        category.setRestaurant(testRestaurant);
        category = categoryRepository.save(category);

        MenuItem burger = new MenuItem();
        burger.setName("Truffle Burger");
        burger.setPrice(new BigDecimal("18.99"));
        burger.setAvailable(true);
        burger.setRestaurant(testRestaurant);
        burger.setCategory(category);
        burger = menuItemRepository.save(burger);

        MenuItem fries = new MenuItem();
        fries.setName("Garlic Fries");
        fries.setPrice(new BigDecimal("6.50"));
        fries.setAvailable(true);
        fries.setRestaurant(testRestaurant);
        fries.setCategory(category);
        fries = menuItemRepository.save(fries);

        // Seed Order
        testOrder = new Order();
        testOrder.setRestaurant(testRestaurant);
        testOrder.setOrderStatus(OrderStatus.RECEIVED);
        testOrder.setPaymentStatus(PaymentStatus.PAID);
        testOrder.setPaymentMethod(PaymentMethod.CASH);
        testOrder.setTotalAmount(new BigDecimal("25.49"));
        testOrder = orderRepository.save(testOrder);

        // Seed OrderItems
        testOrderItem1 = new OrderItem();
        testOrderItem1.setOrder(testOrder);
        testOrderItem1.setMenuItem(burger);
        testOrderItem1.setQuantity(1);
        testOrderItem1.setUnitPrice(new BigDecimal("18.99"));
        testOrderItem1.setSpecialInstructions("No onions");
        testOrderItem1 = orderItemRepository.save(testOrderItem1);

        testOrderItem2 = new OrderItem();
        testOrderItem2.setOrder(testOrder);
        testOrderItem2.setMenuItem(fries);
        testOrderItem2.setQuantity(1);
        testOrderItem2.setUnitPrice(new BigDecimal("6.50"));
        testOrderItem2.setSpecialInstructions("Extra crispy");
        testOrderItem2 = orderItemRepository.save(testOrderItem2);
    }

    // ============================================
    // SUPER ADMIN - READ OPERATIONS
    // ============================================

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void adminGetOrderItems_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/v1/admin/tenants/{tenantId}/orders/{orderId}/items",
                        testRestaurant.getId(), testOrder.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].quantity", containsInAnyOrder(1, 1)))
                .andExpect(jsonPath("$[*].specialInstructions", containsInAnyOrder("No onions", "Extra crispy")));
    }

    // ============================================
    // SUPER ADMIN - WRITE / OVERRIDE OPERATIONS
    // ============================================

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void adminForceUpdateOrderItem_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(put("/api/v1/admin/order-items/{id}/force-update", testOrderItem1.getId())
                        .param("quantity", "3")
                        .param("specialInstructions", "Extra sauce"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(testOrderItem1.getId().intValue())))
                .andExpect(jsonPath("$.quantity", is(3)))
                .andExpect(jsonPath("$.specialInstructions", is("Extra sauce")));
    }

    @Test
    @WithMockUser(username = "superadmin@system.com", roles = {"SUPER_ADMIN"})
    void adminForceDeleteOrderItem_AsSuperAdmin_Success() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/order-items/{id}/force-delete", testOrderItem2.getId()))
                .andExpect(status().isNoContent());

        // Verify remaining count for order
        mockMvc.perform(get("/api/v1/admin/tenants/{tenantId}/orders/{orderId}/items",
                        testRestaurant.getId(), testOrder.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(testOrderItem1.getId().intValue())));
    }

    // ============================================
    // SECURITY & AUTHORIZATION TESTS
    // ============================================

    @Test
    @WithMockUser(username = "admin@system.com", roles = {"ADMIN"})
    void orderItemAdminEndpoints_AsRegularAdmin_ReturnsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/tenants/{tenantId}/orders/{orderId}/items",
                        testRestaurant.getId(), testOrder.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "staff@system.com", roles = {"STAFF"})
    void orderItemAdminEndpoints_AsStaff_ReturnsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/tenants/{tenantId}/orders/{orderId}/items",
                        testRestaurant.getId(), testOrder.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    void orderItemAdminEndpoints_Unauthenticated_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/admin/tenants/{tenantId}/orders/{orderId}/items",
                        testRestaurant.getId(), testOrder.getId()))
                .andExpect(status().isUnauthorized());
    }
}
