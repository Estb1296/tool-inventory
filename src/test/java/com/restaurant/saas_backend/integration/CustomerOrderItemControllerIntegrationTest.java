package com.restaurant.saas_backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.model.OrderItem;
import com.restaurant.saas_backend.model.OrderStatus;
import com.restaurant.saas_backend.model.PaymentMethod;
import com.restaurant.saas_backend.model.PaymentStatus;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.OrderItemRepository;
import com.restaurant.saas_backend.repository.OrderRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.security.CustomUserDetailsService.CustomUserDetails;

import lombok.Getter;
import lombok.Setter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.securityContext;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class CustomerOrderItemControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private CategoryRepository menuCategoryRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Setter
    @Getter
    @Autowired
    private ObjectMapper objectMapper;

    private Restaurant primaryTenant;
    private Restaurant secondaryTenant;
    private Order primaryOrder;
    private MenuItem primaryMenuItem;
    private OrderItem primaryOrderItem;

    private OrderItem secondaryOrderItem;

    @BeforeEach
    void setUp() {
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        menuItemRepository.deleteAll();
        menuCategoryRepository.deleteAll();
        restaurantRepository.deleteAll();

        // --------------------------------------------
        // SEED PRIMARY TENANT DATA
        // --------------------------------------------
        primaryTenant = new Restaurant();
        primaryTenant.setName("Burger Palace");
        primaryTenant.setEmail("burger@palace.com");
        primaryTenant = restaurantRepository.save(primaryTenant);

        Category category = new Category();
        category.setName("Main Course");
        category.setRestaurant(primaryTenant);
        category = menuCategoryRepository.save(category);

        primaryMenuItem = new MenuItem();
        primaryMenuItem.setName("Classic Cheeseburger");
        primaryMenuItem.setPrice(new BigDecimal("12.99"));
        primaryMenuItem.setCategory(category);
        primaryMenuItem.setRestaurant(primaryTenant);
        primaryMenuItem = menuItemRepository.save(primaryMenuItem);

        primaryOrder = new Order();
        primaryOrder.setRestaurant(primaryTenant);
        primaryOrder.setOrderStatus(OrderStatus.PENDING);
        primaryOrder.setPaymentStatus(PaymentStatus.PENDING);
        primaryOrder.setPaymentMethod(PaymentMethod.CARD);
        primaryOrder.setTableNumber("4");
        primaryOrder.setTotalAmount(new BigDecimal("25.98"));
        primaryOrder = orderRepository.save(primaryOrder);

        primaryOrderItem = new OrderItem();
        primaryOrderItem.setOrder(primaryOrder);
        primaryOrderItem.setMenuItem(primaryMenuItem);
        primaryOrderItem.setQuantity(2);
        primaryOrderItem.setUnitPrice(primaryMenuItem.getPrice());
        primaryOrderItem.setSpecialInstructions("No pickles");
        primaryOrderItem = orderItemRepository.save(primaryOrderItem);

        // --------------------------------------------
        // SEED SECONDARY TENANT DATA
        // --------------------------------------------
        secondaryTenant = new Restaurant();
        secondaryTenant.setName("Pizza Kingdom");
        secondaryTenant.setEmail("pizza@kingdom.com");
        secondaryTenant = restaurantRepository.save(secondaryTenant);

        Category secondaryCategory = new Category();
        secondaryCategory.setName("Pizzas");
        secondaryCategory.setRestaurant(secondaryTenant);
        secondaryCategory = menuCategoryRepository.save(secondaryCategory);

        MenuItem secondaryMenuItem = new MenuItem();
        secondaryMenuItem.setName("Pepperoni Feast");
        secondaryMenuItem.setPrice(new BigDecimal("16.99"));
        secondaryMenuItem.setCategory(secondaryCategory);
        secondaryMenuItem.setRestaurant(secondaryTenant);
        secondaryMenuItem = menuItemRepository.save(secondaryMenuItem);

        // Secondary Tenant Entities (for Layer 2 Data Scoping Tests)
        Order secondaryOrder = new Order();
        secondaryOrder.setRestaurant(secondaryTenant);
        secondaryOrder.setOrderStatus(OrderStatus.PENDING);
        secondaryOrder.setPaymentStatus(PaymentStatus.PENDING);
        secondaryOrder.setPaymentMethod(PaymentMethod.CARD);
        secondaryOrder.setTableNumber("12");
        secondaryOrder.setTotalAmount(new BigDecimal("16.99"));
        secondaryOrder = orderRepository.save(secondaryOrder);

        secondaryOrderItem = new OrderItem();
        secondaryOrderItem.setOrder(secondaryOrder);
        secondaryOrderItem.setMenuItem(secondaryMenuItem);
        secondaryOrderItem.setQuantity(1);
        secondaryOrderItem.setUnitPrice(secondaryMenuItem.getPrice());
        secondaryOrderItem.setSpecialInstructions("Extra cheese");
        secondaryOrderItem = orderItemRepository.save(secondaryOrderItem);
    }

    // ============================================
    // READ OPERATIONS
    // ============================================

    @Test
    void getOrderItemsByOrderId_PublicAccess_Success() throws Exception {
        mockMvc.perform(get("/api/v1/public/tenants/{tenantId}/orders/{orderId}/items",
                        primaryTenant.getId(), primaryOrder.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(primaryOrderItem.getId().intValue())))
                .andExpect(jsonPath("$[0].quantity", is(2)))
                .andExpect(jsonPath("$[0].specialInstructions", is("No pickles")));
    }

    @Test
    void getOrderItemById_PublicAccess_Success() throws Exception {
        mockMvc.perform(get("/api/v1/public/tenants/{tenantId}/order-items/{id}",
                        primaryTenant.getId(), primaryOrderItem.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(primaryOrderItem.getId().intValue())))
                .andExpect(jsonPath("$.quantity", is(2)))
                .andExpect(jsonPath("$.specialInstructions", is("No pickles")));
    }

    @Test
    void getOrderItemById_NonExistentItem_ReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/public/tenants/{tenantId}/order-items/{id}",
                        primaryTenant.getId(), 99999L))
                .andExpect(status().isNotFound());
    }

    // ============================================
    // CREATE OPERATIONS
    // ============================================

    @Test
    void addOrderItem_PublicAccess_Success() throws Exception {
        mockMvc.perform(post("/api/v1/public/tenants/{tenantId}/orders/{orderId}/items",
                        primaryTenant.getId(), primaryOrder.getId())
                        .param("menuItemId", primaryMenuItem.getId().toString())
                        .param("quantity", "3")
                        .param("specialInstructions", "Extra sauce"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.quantity", is(3)))
                .andExpect(jsonPath("$.specialInstructions", is("Extra sauce")));
    }

    // ============================================
    // UPDATE OPERATIONS
    // ============================================

    @Test
    void updateOrderItem_PublicAccess_Success() throws Exception {
        mockMvc.perform(put("/api/v1/public/tenants/{tenantId}/order-items/{id}",
                        primaryTenant.getId(), primaryOrderItem.getId())
                        .param("quantity", "5")
                        .param("specialInstructions", "Gluten free bun"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(primaryOrderItem.getId().intValue())))
                .andExpect(jsonPath("$.quantity", is(5)))
                .andExpect(jsonPath("$.specialInstructions", is("Gluten free bun")));
    }

    // ============================================
    // DELETE OPERATIONS
    // ============================================

    @Test
    void deleteOrderItem_PublicAccess_Success() throws Exception {
        mockMvc.perform(delete("/api/v1/public/tenants/{tenantId}/order-items/{id}",
                        primaryTenant.getId(), primaryOrderItem.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/public/tenants/{tenantId}/order-items/{id}",
                        primaryTenant.getId(), primaryOrderItem.getId()))
                .andExpect(status().isNotFound());
    }

    // ============================================
    // TENANT ISOLATION
    // ============================================

    @Test
    void getOrderItemById_CrossTenantURLAccess_ReturnsForbidden() throws Exception {
        // Layer 1 Test (Gateway / Filter Security)
        // User belonging to primaryTenant attempts to hit secondaryTenant's URL path directly.
        // TenantAuthorizationFilter intercepts and blocks the request at the gateway level (403).
        mockMvc.perform(get("/api/v1/public/tenants/{tenantId}/order-items/{id}",
                        secondaryTenant.getId(), primaryOrderItem.getId())
                        .with(userInTenant(primaryTenant.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void getOrderItemById_CrossTenantResourceAccessInOwnTenantURL_ReturnsNotFound() throws Exception {
        // Layer 2 Test (Data Scoping Security / Enumeration Prevention)
        // User accesses their OWN valid tenant URL path (primaryTenant.getId()),
        // but passes an orderItemId belonging to secondaryTenant (secondaryOrderItem.getId()).
        // Filter passes because path matches user's tenant, but repository query returns empty and throws 404.
        mockMvc.perform(get("/api/v1/public/tenants/{tenantId}/order-items/{id}",
                        primaryTenant.getId(), secondaryOrderItem.getId())
                        .with(userInTenant(primaryTenant.getId())))
                .andExpect(status().isNotFound());
    }

    // ============================================
    // HELPER METHODS
    // ============================================

    private RequestPostProcessor userInTenant(Long tenantId) {
        return request -> {
            CustomUserDetails principal = new CustomUserDetails(
                    1L,
                    "customer@test.com",
                    "password",
                    tenantId,
                    List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
            );

            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);

            // 1. Set ThreadLocal SecurityContext directly for filter execution
            SecurityContextHolder.setContext(context);

            // 2. Delegate to Spring Security's test processor to bind context to MockHttpServletRequest
            return securityContext(context).postProcessRequest(request);
        };
    }
}