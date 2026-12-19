package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.dto.PosOrderRequest;
import com.restaurant.saas_backend.model.*;
import com.restaurant.saas_backend.repository.*;
import lombok.Setter;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
public class StaffOrderControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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

    private Restaurant primaryRestaurant;
    private Restaurant secondaryRestaurant;

    private User primaryStaffUser;
    @Setter
    private User primaryAdminUser;
    private User customerUser;

    private MenuItem primaryMenuItem;
    private Order primaryTenantOrder;
    private Order secondaryTenantOrder;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        menuItemRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // 1. Create Restaurants (Tenants)
        primaryRestaurant = new Restaurant();
        primaryRestaurant.setName("Primary Bistro");
        primaryRestaurant.setEmail("contact@primarybistro.com");
        primaryRestaurant = restaurantRepository.save(primaryRestaurant);

        secondaryRestaurant = new Restaurant();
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

        MenuItem secondaryMenuItem = new MenuItem();
        secondaryMenuItem.setName("Cake");
        secondaryMenuItem.setPrice(new BigDecimal("6.00"));
        secondaryMenuItem.setAvailable(true);
        secondaryMenuItem.setRestaurant(secondaryRestaurant);
        secondaryMenuItem.setCategory(secondaryCategory);
        menuItemRepository.save(secondaryMenuItem);

        // 4. Create Orders for both tenants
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
    }

    // ==========================================
    // IMPLICIT TENANT ROUTE TESTS
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/orders (Kitchen Queue)")
    class ImplicitTenantQueueTests {

        @Test
        @DisplayName("Returns only live orders belonging to current staff restaurant tenant")
        void getLiveKitchenQueue_ReturnsTenantIsolatedOrders() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(primaryTenantOrder.getId().intValue())))
                    .andExpect(jsonPath("$[0].restaurant.id", is(primaryRestaurant.getId().intValue())));
        }

        @Test
        @DisplayName("Returns orders filtered by OrderStatus for current tenant")
        void getOrdersByStatus_ReturnsFilteredTenantOrders() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders/status/PENDING")
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].orderStatus", is("PENDING")));
        }

        @Test
        @DisplayName("Returns 403 Forbidden for non-staff role (CUSTOMER)")
        void getLiveKitchenQueue_CustomerRole_Returns403() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders")
                            .with(authenticatedUser(customerUser)))
                    .andExpect(status().isForbidden());
        }
    }

    // ==========================================
    // EXPLICIT TENANT ROUTE TESTS (Auditing/Reports)
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/orders/restaurant/* (Explicit Tenant Reports)")
    class ExplicitTenantReportTests {

        @Test
        @DisplayName("Returns orders when explicit restaurantId matches authenticated staff tenant")
        void getOrdersByRestaurant_SameTenant_ReturnsOrders() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders/restaurant/" + primaryRestaurant.getId())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(primaryTenantOrder.getId().intValue())));
        }

        @Test
        @DisplayName("Returns 403 Forbidden when trying to access another restaurant's explicit report")
        void getOrdersByRestaurant_OtherTenant_Returns403() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders/restaurant/" + secondaryRestaurant.getId())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isForbidden());
        }
    }

    // ==========================================
    // READ / UPDATE / DELETE OPERATIONS
    // ==========================================

    @Nested
    @DisplayName("GET /api/v1/staff/orders/{orderId} (Single Order)")
    class GetSingleOrderTests {

        @Test
        @DisplayName("Returns order details when order belongs to current staff tenant")
        void getStaffOrderById_SameTenant_ReturnsOrder() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders/" + primaryTenantOrder.getId())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(primaryTenantOrder.getId().intValue())))
                    .andExpect(jsonPath("$.orderStatus", is("PENDING")));
        }

        @Test
        @DisplayName("Returns 404 Not Found when fetching an order from another tenant")
        void getStaffOrderById_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(get("/api/v1/staff/orders/" + secondaryTenantOrder.getId())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("PATCH /api/v1/staff/orders/{orderId}/status")
    class UpdateOrderStatusTests {

        @Test
        @DisplayName("Successfully updates order status via query param")
        void updateOrderStatus_SameTenant_ReturnsUpdatedOrder() throws Exception {
            mockMvc.perform(patch("/api/v1/staff/orders/" + primaryTenantOrder.getId() + "/status")
                            .param("status", OrderStatus.RECEIVED.name()) // Use valid enum constant name
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(primaryTenantOrder.getId().intValue())))
                    .andExpect(jsonPath("$.orderStatus", is(OrderStatus.RECEIVED.name())));
        }

        @Test
        @DisplayName("Returns 404 Not Found when updating status of another tenant's order")
        void updateOrderStatus_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(patch("/api/v1/staff/orders/" + secondaryTenantOrder.getId() + "/status")
                            .param("status", OrderStatus.RECEIVED.name())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("DELETE /api/v1/staff/orders/{orderId}")
    class DeleteOrderTests {

        @Test
        @DisplayName("Allows ADMIN to delete order belonging to their tenant")
        void deleteOrder_AdminSameTenant_Returns204() throws Exception {
            mockMvc.perform(delete("/api/v1/staff/orders/" + primaryTenantOrder.getId())
                            .with(authenticatedUser(primaryAdminUser)))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("Returns 403 Forbidden when STAFF user attempts deletion")
        void deleteOrder_StaffRole_Returns403() throws Exception {
            mockMvc.perform(delete("/api/v1/staff/orders/" + primaryTenantOrder.getId())
                            .with(authenticatedUser(primaryStaffUser)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Returns 404 Not Found when ADMIN attempts to delete another tenant's order")
        void deleteOrder_OtherTenant_Returns404() throws Exception {
            mockMvc.perform(delete("/api/v1/staff/orders/" + secondaryTenantOrder.getId())
                            .with(authenticatedUser(primaryAdminUser)))
                    .andExpect(status().isNotFound());
        }
    }

    // ==========================================
    // POS CHECKOUT OPERATIONS
    // ==========================================

    @Nested
    @DisplayName("POST /api/v1/staff/orders/checkout")
    class PosCheckoutTests {

        @Test
        @DisplayName("Successfully processes POS checkout for staff tenant")
        void processPosCheckout_ValidPayload_Returns201Created() throws Exception {
            PosOrderRequest request = getPosOrderRequest();

            mockMvc.perform(post("/api/v1/staff/orders/checkout")
                            .with(authenticatedUser(primaryStaffUser))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.restaurant.id", is(primaryRestaurant.getId().intValue())));
        }

        private @NonNull PosOrderRequest getPosOrderRequest() {
            PosOrderRequest.OrderItemRequest itemRequest = new PosOrderRequest.OrderItemRequest();
            itemRequest.setMenuItemId(primaryMenuItem.getId());
            itemRequest.setQuantity(2);
            itemRequest.setNotes("No onions");

            PosOrderRequest request = new PosOrderRequest();
            request.setOrderType(OrderType.WALK_IN);
            request.setPaymentMethod(PaymentMethod.CASH);
            request.setTableNumber("T-1");
            request.setItems(List.of(itemRequest));
            return request;
        }
    }
}