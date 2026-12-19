package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.model.OrderStatus;
import com.restaurant.saas_backend.model.PaymentMethod;
import com.restaurant.saas_backend.model.PaymentStatus;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.OrderRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class CustomerOrderControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Restaurant testRestaurant;
    private Order order1;
    private Order order2;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        userRepository.deleteAll();
        restaurantRepository.deleteAll();

        // Seed Restaurant
        testRestaurant = new Restaurant();
        testRestaurant.setName("Bistro One");
        testRestaurant.setEmail("bistro1@test.com");
        testRestaurant = restaurantRepository.save(testRestaurant);

        // Seed Customer User (matches mock user username customer@test.com)
        User customerUser = new User();
        customerUser.setEmail("customer@test.com");
        customerUser.setFirstName("Alex");
        customerUser.setLastName("Customer");
        customerUser.setPasswordHash("hashedPassword123!");
        customerUser.setRole(Role.ROLE_CUSTOMER);
        customerUser.setRestaurant(testRestaurant);
        customerUser.setActivated(true);
        customerUser = userRepository.save(customerUser);

        // Seed Order 1 (Older order - RECEIVED)
        order1 = new Order();
        order1.setRestaurant(testRestaurant);
        order1.setUser(customerUser);
        order1.setOrderStatus(OrderStatus.RECEIVED);
        order1.setPaymentStatus(PaymentStatus.PAID);
        order1.setPaymentMethod(PaymentMethod.CASH);
        order1.setTableNumber("5");
        order1.setTotalAmount(new BigDecimal("32.50"));
        order1 = orderRepository.save(order1);

        // Seed Order 2 (Newer order - PENDING)
        order2 = new Order();
        order2.setRestaurant(testRestaurant);
        order2.setUser(customerUser);
        order2.setOrderStatus(OrderStatus.PENDING);
        order2.setPaymentStatus(PaymentStatus.PENDING);
        order2.setPaymentMethod(PaymentMethod.CARD);
        order2.setTableNumber("5");
        order2.setTotalAmount(new BigDecimal("18.00"));
        order2 = orderRepository.save(order2);
    }

    // ============================================
    // CREATE ORDER
    // ============================================

    @Test
    @WithMockUser(username = "customer@test.com", roles = {"CUSTOMER"})
    void createOrder_AsCustomer_Success() throws Exception {
        Order newOrderRequest = new Order();
        newOrderRequest.setTableNumber("12");
        newOrderRequest.setPaymentMethod(PaymentMethod.CARD);
        newOrderRequest.setPaymentStatus(PaymentStatus.PENDING);
        newOrderRequest.setTotalAmount(new BigDecimal("45.00"));

        mockMvc.perform(post("/api/v1/customer/orders")
                        .param("restaurantId", testRestaurant.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newOrderRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.tableNumber", is("12")))
                .andExpect(jsonPath("$.totalAmount", is(45.00)));
    }

    // ============================================
    // READ OPERATIONS
    // ============================================

    @Test
    @WithMockUser(username = "customer@test.com", roles = {"CUSTOMER"})
    void getMyOrders_AsCustomer_ReturnsOrderHistory() throws Exception {
        mockMvc.perform(get("/api/v1/customer/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].totalAmount", containsInAnyOrder(32.50, 18.00)));
    }

    @Test
    @WithMockUser(username = "customer@test.com", roles = {"CUSTOMER"})
    void getMyLatestOrder_AsCustomer_ReturnsMostRecentOrder() throws Exception {
        mockMvc.perform(get("/api/v1/customer/orders/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(order2.getId().intValue())))
                .andExpect(jsonPath("$.orderStatus", is("PENDING")))
                .andExpect(jsonPath("$.totalAmount", is(18.00)));
    }

    @Test
    @WithMockUser(username = "customer@test.com", roles = {"CUSTOMER"})
    void getOrderById_AsCustomer_Success() throws Exception {
        mockMvc.perform(get("/api/v1/customer/orders/{orderId}", order1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(order1.getId().intValue())))
                .andExpect(jsonPath("$.orderStatus", is("RECEIVED")))
                .andExpect(jsonPath("$.totalAmount", is(32.50)));
    }

    // ============================================
    // CANCEL ORDER
    // ============================================

    @Test
    @WithMockUser(username = "customer@test.com", roles = {"CUSTOMER"})
    void cancelMyOrder_PendingOrder_Success() throws Exception {
        mockMvc.perform(delete("/api/v1/customer/orders/{orderId}/cancel", order2.getId()))
                .andExpect(status().isNoContent());
    }

    // ============================================
    // SECURITY & UNAUTHENTICATED ACCESS
    // ============================================

    @Test
    void customerOrderEndpoints_Unauthenticated_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/customer/orders"))
                .andExpect(status().isUnauthorized());
    }
}
