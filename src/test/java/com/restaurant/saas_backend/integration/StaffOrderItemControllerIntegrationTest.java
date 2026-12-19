package com.restaurant.saas_backend.integration;

import com.restaurant.saas_backend.model.*;
import com.restaurant.saas_backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
public class StaffOrderItemControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    private User primaryStaffUser;
    private User primaryAdminUser;
    private User customerUser;

    private MenuItem primaryMenuItem;
    private MenuItem secondaryMenuItem;

    private Order primaryTenantOrder;
    private Order secondaryTenantOrder;

    private OrderItem primaryOrderItem;
    private OrderItem secondaryOrderItem;

    @BeforeEach
    void setUp() {
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        menuItemRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // 1. Create Restaurants (Tenants)
        Restaurant primaryRestaurant = new Restaurant();
        primaryRestaurant.setName("Primary Bistro");
        primaryRestaurant.setEmail("contact@primarybistro.com");
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);

        Restaurant secondaryRestaurant = new Restaurant();
        secondaryRestaurant.setName("Secondary Diner");
        secondaryRestaurant.setEmail("contact@secondarydiner.com");
        secondaryRestaurant = restaurantRepository.save(secondaryRestaurant);

        // 2. Create Users
        primaryStaffUser = new User();
        primaryStaffUser.setEmail("staff@primary.com");
        primaryStaffUser.setPasswordHash("password123");
        primaryStaffUser.setRole(Role.ROLE_STAFF);
        primaryStaffUser.setRestaurant(primaryRestaurant);
        primaryStaffUser = userRepository.save(primaryStaffUser);

        primaryAdminUser = new User();
        primaryAdminUser.setEmail("admin@primary.com");
        primaryAdminUser.setPasswordHash("password123");
        primaryAdminUser.setRole(Role.ROLE_RESTAURANT_ADMIN);
        primaryAdminUser.setRestaurant(primaryRestaurant);
        primaryAdminUser = userRepository.save(primaryAdminUser);

        User secondaryStaffUser = new User();
        secondaryStaffUser.setEmail("staff@secondary.com");
        secondaryStaffUser.setPasswordHash("password123");
        secondaryStaffUser.setRole(Role.ROLE_STAFF);
        secondaryStaffUser.setRestaurant(secondaryRestaurant);
        userRepository.save(secondaryStaffUser);

        customerUser = new User();
        customerUser.setEmail("customer@test.com");
        customerUser.setPasswordHash("password123");
        customerUser.setRole(Role.ROLE_CUSTOMER);
        customerUser.setRestaurant(primaryRestaurant);
        customerUser = userRepository.save(customerUser);

        // 3. Create Categories and Menu Items
        Category primaryCategory = new Category();
        primaryCategory.setName("Mains");
        primaryCategory.setRestaurant(primaryRestaurant);
        primaryCategory = categoryRepository.save(primaryCategory);

        primaryMenuItem = new MenuItem();
        primaryMenuItem.setName("Steak");
        primaryMenuItem.setPrice(new BigDecimal("25.00"));
        primaryMenuItem.setAvailable(true);
        primaryMenuItem.setRestaurant(primaryRestaurant);
        primaryMenuItem.setCategory(primaryCategory);
        primaryMenuItem = menuItemRepository.save(primaryMenuItem);

        Category secondaryCategory = new Category();
        secondaryCategory.setName("Desserts");
        secondaryCategory.setRestaurant(secondaryRestaurant);
        secondaryCategory = categoryRepository.save(secondaryCategory);

        secondaryMenuItem = new MenuItem();
        secondaryMenuItem.setName("Cake");
        secondaryMenuItem.setPrice(new BigDecimal("6.00"));
        secondaryMenuItem.setAvailable(true);
        secondaryMenuItem.setRestaurant(secondaryRestaurant);
        secondaryMenuItem.setCategory(secondaryCategory);
        secondaryMenuItem = menuItemRepository.save(secondaryMenuItem);

        // 4. Create Orders
        primaryTenantOrder = new Order();
        primaryTenantOrder.setRestaurant(primaryRestaurant);
        primaryTenantOrder.setUser(customerUser);
        primaryTenantOrder.setOrderStatus(OrderStatus.PENDING);
        primaryTenantOrder.setTotalAmount(new BigDecimal("25.00"));
        primaryTenantOrder = orderRepository.save(primaryTenantOrder);

        secondaryTenantOrder = new Order();
        secondaryTenantOrder.setRestaurant(secondaryRestaurant);
        secondaryTenantOrder.setUser(customerUser);
        secondaryTenantOrder.setOrderStatus(OrderStatus.PENDING);
        secondaryTenantOrder.setTotalAmount(new BigDecimal("6.00"));
        secondaryTenantOrder = orderRepository.save(secondaryTenantOrder);

        // 5. Create Order Items
        primaryOrderItem = new OrderItem();
        primaryOrderItem.setOrder(primaryTenantOrder);
        primaryOrderItem.setMenuItem(primaryMenuItem);
        primaryOrderItem.setQuantity(1);
        primaryOrderItem.setUnitPrice(new BigDecimal("25.00"));
        primaryOrderItem.setSubtotal(new BigDecimal("25.00"));
        primaryOrderItem = orderItemRepository.save(primaryOrderItem);

        secondaryOrderItem = new OrderItem();
        secondaryOrderItem.setOrder(secondaryTenantOrder);
        secondaryOrderItem.setMenuItem(secondaryMenuItem);
        secondaryOrderItem.setQuantity(1);
        secondaryOrderItem.setUnitPrice(new BigDecimal("6.00"));
        secondaryOrderItem.setSubtotal(new BigDecimal("6.00"));
        secondaryOrderItem = orderItemRepository.save(secondaryOrderItem);
    }

    // ==========================================
    // READ OPERATIONS
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/orders/{orderId}/items")
    class GetOrderItemsByOrderIdTests {

        @Test
        @DisplayName("Returns list of order items for an order belonging to current tenant")
        void getOrderItemsByOrderId_SameTenant_ReturnsItems() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders/" + primaryTenantOrder.getId() + "/items")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(primaryOrderItem.getId().intValue())))
                    .andExpect(jsonPath("$[0].quantity", is(1)));
        }

        @Test
        @DisplayName("Returns 404 Not Found when attempting to access another tenant's order items")
        void getOrderItemsByOrderId_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders/" + secondaryTenantOrder.getId() + "/items")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Returns 403 Forbidden for non-staff user (CUSTOMER)")
        void getOrderItemsByOrderId_CustomerRole_Returns403() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders/" + primaryTenantOrder.getId() + "/items")
                            .with(authenticatedUser(customerUser)))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("GET /api/v1/staff/order-items/{id}")
    class GetOrderItemByIdTests {

        @Test
        @DisplayName("Returns single order item details for current tenant")
        void getOrderItemById_SameTenant_ReturnsItem() throws Exception {
            mockMvc.perform(get("/api/v1/staff/order-items/" + primaryOrderItem.getId())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(primaryOrderItem.getId().intValue())))
                    .andExpect(jsonPath("$.unitPrice", is(25.00)));
        }

        @Test
        @DisplayName("Returns 404 Not Found when requesting order item belonging to another tenant")
        void getOrderItemById_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(get("/api/v1/staff/order-items/" + secondaryOrderItem.getId())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("GET /api/v1/staff/menu-items/{menuItemId}/order-items")
    class GetOrderItemsByMenuItemIdTests {

        @Test
        @DisplayName("Allows ADMIN to view order items for a menu item in their tenant")
        void getOrderItemsByMenuItemId_AdminSameTenant_ReturnsItems() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items/" + primaryMenuItem.getId() + "/order-items")
                            .with(authenticatedUser(primaryAdminUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(primaryOrderItem.getId().intValue())));
        }

        @Test
        @DisplayName("Returns 403 Forbidden when STAFF role attempts to access admin endpoint")
        void getOrderItemsByMenuItemId_StaffRole_Returns403() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items/" + primaryMenuItem.getId() + "/order-items")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Returns 404 Not Found when ADMIN requests menu item belonging to another tenant")
        void getOrderItemsByMenuItemId_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(get("/api/v1/staff/menu-items/" + secondaryMenuItem.getId() + "/order-items")
                            .with(authenticatedUser(primaryAdminUser)))
                    .andExpect(status().isNotFound());
        }
    }

    // ==========================================
    // WRITE / UPDATE / DELETE OPERATIONS
    // ==========================================

    @Nested
    @DisplayName("POST /api/v1/staff/orders/{orderId}/items")
    class AddOrderItemTests {

        @Test
        @DisplayName("Successfully adds an order item to a same-tenant order via params")
        void addOrderItem_SameTenant_Returns201Created() throws Exception {
            mockMvc.perform(post("/api/v1/staff/orders/" + primaryTenantOrder.getId() + "/items")
                            .param("menuItemId", String.valueOf(primaryMenuItem.getId()))
                            .param("quantity", "2")
                            .param("specialInstructions", "Extra well done")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.quantity", is(2)))
                    .andExpect(jsonPath("$.menuItem.id", is(primaryMenuItem.getId().intValue())));
        }

        @Test
        @DisplayName("Returns 404 Not Found when adding item to another tenant's order")
        void addOrderItem_OtherTenantOrder_Returns404() throws Exception {
            mockMvc.perform(post("/api/v1/staff/orders/" + secondaryTenantOrder.getId() + "/items")
                            .param("menuItemId", String.valueOf(primaryMenuItem.getId()))
                            .param("quantity", "1")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Returns 404 Not Found when attempting to add another tenant's menu item")
        void addOrderItem_OtherTenantMenuItem_Returns404() throws Exception {
            mockMvc.perform(post("/api/v1/staff/orders/" + primaryTenantOrder.getId() + "/items")
                            .param("menuItemId", String.valueOf(secondaryMenuItem.getId()))
                            .param("quantity", "1")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("PUT /api/v1/staff/order-items/{id}")
    class UpdateOrderItemTests {

        @Test
        @DisplayName("Successfully updates order item quantity and special instructions")
        void updateOrderItem_SameTenant_ReturnsUpdatedItem() throws Exception {
            mockMvc.perform(put("/api/v1/staff/order-items/" + primaryOrderItem.getId())
                            .param("quantity", "3")
                            .param("specialInstructions", "No salt")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(primaryOrderItem.getId().intValue())))
                    .andExpect(jsonPath("$.quantity", is(3)));
        }

        @Test
        @DisplayName("Returns 404 Not Found when updating another tenant's order item")
        void updateOrderItem_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(put("/api/v1/staff/order-items/" + secondaryOrderItem.getId())
                            .param("quantity", "5")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("DELETE /api/v1/staff/order-items/{id}")
    class DeleteOrderItemTests {

        @Test
        @DisplayName("Successfully deletes order item for current tenant")
        void deleteOrderItem_SameTenant_Returns204NoContent() throws Exception {
            mockMvc.perform(delete("/api/v1/staff/order-items/" + primaryOrderItem.getId())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("Returns 404 Not Found when deleting another tenant's order item")
        void deleteOrderItem_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(delete("/api/v1/staff/order-items/" + secondaryOrderItem.getId())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isNotFound());
        }
    }
}
