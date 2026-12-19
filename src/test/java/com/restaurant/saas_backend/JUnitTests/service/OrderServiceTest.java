package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.dto.PosOrderRequest;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.*;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.OrderRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.SecurityUtils;
import com.restaurant.saas_backend.service.OrderService;
import com.restaurant.saas_backend.service.RestaurantService;
import lombok.Getter;
import lombok.Setter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private MenuItemRepository menuItemRepository;

    @Mock
    private RestaurantRepository restaurantRepository;

    @Setter
    @Getter
    @Mock
    private RestaurantService restaurantService;

    @InjectMocks
    private OrderService orderService;

    private MockedStatic<SecurityUtils> mockedSecurityUtils;

    private User mockUser;
    private Restaurant mockRestaurant;
    private Order mockOrder;

    @BeforeEach
    void setUp() {
        mockedSecurityUtils = mockStatic(SecurityUtils.class);

        mockRestaurant = new Restaurant();
        mockRestaurant.setId(1L);
        mockRestaurant.setName("Test Bistro");

        mockUser = new User();
        mockUser.setId(10L);
        mockUser.setEmail("user@test.com");
        mockUser.setRestaurant(mockRestaurant);

        mockOrder = new Order();
        mockOrder.setId(100L);
        mockOrder.setUser(mockUser);
        mockOrder.setRestaurant(mockRestaurant);
        mockOrder.setOrderStatus(OrderStatus.PENDING);
        mockOrder.setPaymentStatus(PaymentStatus.PENDING);
    }

    @AfterEach
    void tearDown() {
        mockedSecurityUtils.close();
    }

    private void mockAuthenticatedUser() {
        mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.of("user@test.com"));
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(mockUser));
    }

    // ==========================================
    // SECURITY / HELPER TESTS
    // ==========================================

    @Nested
    @DisplayName("Security & Helper Methods")
    class SecurityHelperTests {

        @Test
        @DisplayName("getCurrentUserRestaurantId - Success")
        void getCurrentUserRestaurantId_Success() {
            mockAuthenticatedUser();

            Long restaurantId = orderService.getCurrentUserRestaurantId();

            assertEquals(1L, restaurantId);
        }

        @Test
        @DisplayName("getCurrentUserRestaurantId - Throws IllegalStateException when user has no restaurant")
        void getCurrentUserRestaurantId_NoRestaurant_ThrowsException() {
            mockUser.setRestaurant(null);
            mockAuthenticatedUser();

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> orderService.getCurrentUserRestaurantId());

            assertTrue(ex.getMessage().contains("not assigned to any restaurant tenant"));
        }

        @Test
        @DisplayName("getCurrentAuthenticatedUser - Throws IllegalStateException when unauthenticated")
        void getCurrentAuthenticatedUser_Unauthenticated_ThrowsException() {
            mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.empty());

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> orderService.getOrdersForCurrentUser());

            assertEquals("No authenticated user found", ex.getMessage());
        }
    }

    // ==========================================
    // CUSTOMER METHOD TESTS
    // ==========================================

    @Nested
    @DisplayName("Customer Methods")
    class CustomerMethodTests {

        @Test
        @DisplayName("getOrdersForCurrentUser - Success")
        void getOrdersForCurrentUser_Success() {
            mockAuthenticatedUser();
            when(orderRepository.findByUserId(10L)).thenReturn(List.of(mockOrder));

            List<Order> orders = orderService.getOrdersForCurrentUser();

            assertFalse(orders.isEmpty());
            assertEquals(1, orders.size());
            verify(orderRepository).findByUserId(10L);
        }

        @Test
        @DisplayName("getOrdersForCurrentUser - Throws ResourceNotFoundException when empty")
        void getOrdersForCurrentUser_Empty_ThrowsException() {
            mockAuthenticatedUser();
            when(orderRepository.findByUserId(10L)).thenReturn(Collections.emptyList());

            assertThrows(ResourceNotFoundException.class,
                    () -> orderService.getOrdersForCurrentUser());
        }

        @Test
        @DisplayName("getLatestOrderForCurrentUser - Success")
        void getLatestOrderForCurrentUser_Success() {
            mockAuthenticatedUser();
            when(orderRepository.findFirstByUserIdOrderByCreatedAtDesc(10L)).thenReturn(Optional.of(mockOrder));

            Order latest = orderService.getLatestOrderForCurrentUser();

            assertNotNull(latest);
            assertEquals(100L, latest.getId());
            verify(orderRepository).findFirstByUserIdOrderByCreatedAtDesc(10L);
        }

        @Test
        @DisplayName("createOrderForCurrentUser - Success")
        void createOrderForCurrentUser_Success() {
            mockAuthenticatedUser();
            when(restaurantRepository.findById(1L)).thenReturn(Optional.of(mockRestaurant));
            when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

            Order newOrder = new Order();
            Order result = orderService.createOrderForCurrentUser(1L, newOrder);

            assertNotNull(result);
            assertEquals(OrderStatus.PENDING, result.getOrderStatus());
            assertEquals(PaymentStatus.PENDING, result.getPaymentStatus());
            assertEquals(mockRestaurant, result.getRestaurant());
            assertEquals(mockUser, result.getUser());
            verify(orderRepository).save(newOrder);
        }

        @Test
        @DisplayName("getCustomerOrderById - Throws ResourceNotFoundException when accessing another user's order")
        void getCustomerOrderById_UnauthorizedUser_ThrowsException() {
            mockAuthenticatedUser();

            when(orderRepository.findByIdAndUserId(100L, 10L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> orderService.getCustomerOrderById(100L));
        }

        @Test
        @DisplayName("cancelCustomerOrder - Success")
        void cancelCustomerOrder_Success() {
            mockAuthenticatedUser();
            when(orderRepository.findByIdAndUserId(100L, 10L)).thenReturn(Optional.of(mockOrder));

            orderService.cancelCustomerOrder(100L);

            assertEquals(OrderStatus.CANCELLED, mockOrder.getOrderStatus());
            verify(orderRepository).save(mockOrder);
        }

        @Test
        @DisplayName("cancelCustomerOrder - Throws InvalidInputException when order is not PENDING")
        void cancelCustomerOrder_NonPendingOrder_ThrowsException() {
            mockAuthenticatedUser();
            mockOrder.setOrderStatus(OrderStatus.IN_PREPARATION);
            when(orderRepository.findByIdAndUserId(100L, 10L)).thenReturn(Optional.of(mockOrder));

            assertThrows(InvalidInputException.class,
                    () -> orderService.cancelCustomerOrder(100L));
            verify(orderRepository, never()).save(any());
        }
    }

    // ==========================================
    // STAFF METHOD TESTS
    // ==========================================

    @Nested
    @DisplayName("Staff Methods")
    class StaffMethodTests {

        @Test
        @DisplayName("getOrdersForCurrentRestaurant - Success")
        void getOrdersForCurrentRestaurant_Success() {
            mockAuthenticatedUser();
            when(orderRepository.findByRestaurantId(1L)).thenReturn(List.of(mockOrder));

            List<Order> orders = orderService.getOrdersForCurrentRestaurant();

            assertEquals(1, orders.size());
            verify(orderRepository).findByRestaurantId(1L);
        }

        @Test
        @DisplayName("getStaffOrderById - Throws ResourceNotFoundException when accessing another tenant's order")
        void getStaffOrderById_CrossTenant_ThrowsException() {
            mockAuthenticatedUser();

            when(orderRepository.findByIdAndRestaurantId(100L, 1L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> orderService.getStaffOrderById(100L));
        }

        @Test
        @DisplayName("getOrderByRestaurantIdAndStatus - Cross Tenant Throws AccessDeniedException")
        void getOrderByRestaurantIdAndStatus_CrossTenant_ThrowsAccessDeniedException() {
            mockAuthenticatedUser();

            assertThrows(AccessDeniedException.class,
                    () -> orderService.getOrderByRestaurantIdAndStatus(2L, OrderStatus.PENDING));
        }

        @Test
        @DisplayName("updateOrderStatusForCurrentRestaurant - Success")
        void updateOrderStatusForCurrentRestaurant_Success() {
            mockAuthenticatedUser();
            when(orderRepository.findByIdAndRestaurantId(100L, 1L)).thenReturn(Optional.of(mockOrder));
            when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

            Order updated = orderService.updateOrderStatusForCurrentRestaurant(100L, OrderStatus.IN_PREPARATION);

            assertEquals(OrderStatus.IN_PREPARATION, updated.getOrderStatus());
            verify(orderRepository).save(mockOrder);
        }

        @Test
        @DisplayName("updateOrderStatusForCurrentRestaurant - Throws InvalidInputException when newStatus is null")
        void updateOrderStatusForCurrentRestaurant_NullStatus_ThrowsException() {
            assertThrows(InvalidInputException.class,
                    () -> orderService.updateOrderStatusForCurrentRestaurant(100L, null));
        }
    }

    // ==========================================
    // POS / COUNTER CHECKOUT TESTS
    // ==========================================

    @Nested
    @DisplayName("POS Order Creation")
    class PosOrderTests {

        @Test
        @DisplayName("createPosOrder - Success")
        void createPosOrder_Success() {
            mockAuthenticatedUser();

            MenuItem menuItem = new MenuItem();
            menuItem.setId(50L);
            menuItem.setPrice(new BigDecimal("12.50"));
            menuItem.setRestaurant(mockRestaurant);

            PosOrderRequest.OrderItemRequest itemReq = new PosOrderRequest.OrderItemRequest();
            itemReq.setMenuItemId(50L);
            itemReq.setQuantity(2);

            PosOrderRequest request = new PosOrderRequest();
            request.setItems(List.of(itemReq));
            request.setOrderType(OrderType.WALK_IN);
            request.setPaymentMethod(PaymentMethod.CASH);
            request.setTableNumber("T4");

            when(menuItemRepository.findById(50L)).thenReturn(Optional.of(menuItem));
            when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

            Order createdPosOrder = orderService.createPosOrder(request);

            assertNotNull(createdPosOrder);
            assertEquals(new BigDecimal("25.00"), createdPosOrder.getTotalAmount());
            assertEquals(OrderStatus.RECEIVED, createdPosOrder.getOrderStatus());
            assertEquals(PaymentStatus.PAID, createdPosOrder.getPaymentStatus());
            assertEquals(1, createdPosOrder.getItems().size());
            verify(orderRepository).save(any(Order.class));
        }

        @Test
        @DisplayName("createPosOrder - Throws InvalidInputException when menu item belongs to another tenant")
        void createPosOrder_CrossTenantItem_ThrowsException() {
            mockAuthenticatedUser();

            Restaurant otherRestaurant = new Restaurant();
            otherRestaurant.setId(20L);

            MenuItem menuItem = new MenuItem();
            menuItem.setId(50L);
            menuItem.setPrice(new BigDecimal("12.50"));
            menuItem.setRestaurant(otherRestaurant);

            PosOrderRequest.OrderItemRequest itemReq = new PosOrderRequest.OrderItemRequest();
            itemReq.setMenuItemId(50L);
            itemReq.setQuantity(1);

            PosOrderRequest request = new PosOrderRequest();
            request.setItems(List.of(itemReq));

            when(menuItemRepository.findById(50L)).thenReturn(Optional.of(menuItem));

            InvalidInputException ex = assertThrows(InvalidInputException.class,
                    () -> orderService.createPosOrder(request));

            assertTrue(ex.getMessage().contains("does not belong to this restaurant"));
            verify(orderRepository, never()).save(any());
        }

        @Test
        @DisplayName("createPosOrder - Throws InvalidInputException when request or items list is empty")
        void createPosOrder_EmptyRequest_ThrowsException() {
            PosOrderRequest request = new PosOrderRequest();
            request.setItems(Collections.emptyList());

            assertThrows(InvalidInputException.class, () -> orderService.createPosOrder(request));
        }
    }

    // ==========================================
    // ADMIN METHOD TESTS
    // ==========================================

    @Nested
    @DisplayName("Admin Methods")
    class AdminMethodTests {

        @Test
        @DisplayName("forceUpdateOrderStatusForAdmin - Success")
        void forceUpdateOrderStatusForAdmin_Success() {
            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));
            when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

            Order result = orderService.forceUpdateOrderStatusForAdmin(100L, OrderStatus.COMPLETED);

            assertEquals(OrderStatus.COMPLETED, result.getOrderStatus());
            verify(orderRepository).save(mockOrder);
        }

        @Test
        @DisplayName("forceDeleteOrderForAdmin - Success")
        void forceDeleteOrderForAdmin_Success() {
            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));

            orderService.forceDeleteOrderForAdmin(100L);

            verify(orderRepository).delete(mockOrder);
        }

        @Test
        @DisplayName("forceDeleteOrderForAdmin - Throws ResourceNotFoundException when order does not exist")
        void forceDeleteOrderForAdmin_NotFound_ThrowsException() {
            when(orderRepository.findById(999L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> orderService.forceDeleteOrderForAdmin(999L));
        }
    }
}