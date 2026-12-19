package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.*;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.OrderItemRepository;
import com.restaurant.saas_backend.repository.OrderRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.SecurityUtils;
import com.restaurant.saas_backend.service.OrderItemService;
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
class OrderItemServiceTest {

    private static final String VALID_TOKEN = "valid-token";

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private MenuItemRepository menuItemRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private OrderItemService orderItemService;

    private MockedStatic<SecurityUtils> mockedSecurityUtils;

    private Order mockOrder;
    private MenuItem mockMenuItem;
    private OrderItem mockOrderItem;
    private User mockStaffUser;
    private final Long tenantId = 1L;

    @BeforeEach
    void setUp() {
        mockedSecurityUtils = mockStatic(SecurityUtils.class);

        Restaurant mockRestaurant = new Restaurant();
        mockRestaurant.setId(tenantId);

        mockOrder = new Order();
        mockOrder.setId(100L);
        mockOrder.setRestaurant(mockRestaurant);
        mockOrder.setOrderStatus(OrderStatus.PENDING);
        mockOrder.setTotalAmount(BigDecimal.ZERO);
        mockOrder.setAccessToken(VALID_TOKEN);

        mockMenuItem = new MenuItem();
        mockMenuItem.setId(50L);
        mockMenuItem.setRestaurant(mockRestaurant);
        mockMenuItem.setPrice(BigDecimal.valueOf(12.50));

        mockOrderItem = new OrderItem();
        mockOrderItem.setId(10L);
        mockOrderItem.setOrder(mockOrder);
        mockOrderItem.setMenuItem(mockMenuItem);
        mockOrderItem.setQuantity(2);
        mockOrderItem.setUnitPrice(BigDecimal.valueOf(12.50));

        mockStaffUser = new User();
        mockStaffUser.setId(5L);
        mockStaffUser.setEmail("staff@restaurant.com");
        mockStaffUser.setRestaurant(mockRestaurant);
    }

    @AfterEach
    void tearDown() {
        mockedSecurityUtils.close();
    }

    private void mockAuthenticatedUser(User user) {
        mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.of(user.getEmail()));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    // ==========================================
    // 1. PUBLIC / CUSTOMER FLOW TESTS
    // ==========================================

    @Nested
    @DisplayName("Customer Flow Tests")
    class CustomerFlowTests {

        @Test
        @DisplayName("addOrderItemForCustomer - Success & Recalculates Order Total")
        void addOrderItemForCustomer_Success() {
            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));
            when(menuItemRepository.findById(50L)).thenReturn(Optional.of(mockMenuItem));
            when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));
            when(orderItemRepository.findByOrderId(100L)).thenReturn(List.of(mockOrderItem));

            OrderItem result = orderItemService.addOrderItemForCustomer(100L, 50L, 2, "No onions", tenantId, VALID_TOKEN);

            assertNotNull(result);
            assertEquals(2, result.getQuantity());
            assertEquals("No onions", result.getSpecialInstructions());
            assertEquals(BigDecimal.valueOf(12.50), result.getUnitPrice());

            // Check total recalculation: 2 * 12.50 = 25.00
            assertEquals(BigDecimal.valueOf(25.00), mockOrder.getTotalAmount());
            verify(orderRepository).save(mockOrder);
        }

        @Test
        @DisplayName("addOrderItemForCustomer - Cross tenant menu item throws AccessDeniedException")
        void addOrderItemForCustomer_CrossTenantMenuItem_ThrowsException() {
            Restaurant otherRestaurant = new Restaurant();
            otherRestaurant.setId(2L);
            mockMenuItem.setRestaurant(otherRestaurant);

            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));
            when(menuItemRepository.findById(50L)).thenReturn(Optional.of(mockMenuItem));

            assertThrows(AccessDeniedException.class,
                    () -> orderItemService.addOrderItemForCustomer(100L, 50L, 2, "Extra cheese", tenantId, VALID_TOKEN));
            verify(orderItemRepository, never()).save(any());
        }

        @Test
        @DisplayName("addOrderItemForCustomer - Throws InvalidInputException on unmodifiable status")
        void addOrderItemForCustomer_UnmodifiableStatus_ThrowsException() {
            mockOrder.setOrderStatus(OrderStatus.IN_PREPARATION);

            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));

            assertThrows(InvalidInputException.class,
                    () -> orderItemService.addOrderItemForCustomer(100L, 50L, 1, null, tenantId, VALID_TOKEN));
            verify(orderItemRepository, never()).save(any());
        }

        @Test
        @DisplayName("addOrderItemForCustomer - Wrong token throws ResourceNotFoundException")
        void addOrderItemForCustomer_WrongToken_ThrowsNotFound() {
            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));

            assertThrows(ResourceNotFoundException.class,
                    () -> orderItemService.addOrderItemForCustomer(100L, 50L, 1, null, tenantId, "wrong-token"));
            verify(orderItemRepository, never()).save(any());
        }

        @Test
        @DisplayName("addOrderItemForCustomer - Missing token throws ResourceNotFoundException")
        void addOrderItemForCustomer_NoToken_ThrowsNotFound() {
            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));

            assertThrows(ResourceNotFoundException.class,
                    () -> orderItemService.addOrderItemForCustomer(100L, 50L, 1, null, tenantId, null));
            verify(orderItemRepository, never()).save(any());
        }

        @Test
        @DisplayName("updateOrderItemForCustomer - Valid token updates item and recalculates total")
        void updateOrderItemForCustomer_ValidToken_Success() {
            when(orderItemRepository.findByIdAndOrder_Restaurant_Id(10L, tenantId))
                    .thenReturn(Optional.of(mockOrderItem));
            when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));
            when(orderItemRepository.findByOrderId(100L)).thenReturn(List.of(mockOrderItem));

            OrderItem updated = orderItemService.updateOrderItemForCustomer(10L, 3, "Extra hot", tenantId, VALID_TOKEN);

            assertEquals(3, updated.getQuantity());
            assertEquals("Extra hot", updated.getSpecialInstructions());
            // 3 * 12.50 = 37.50
            assertEquals(BigDecimal.valueOf(37.50), mockOrder.getTotalAmount());
        }

        @Test
        @DisplayName("updateOrderItemForCustomer - Wrong token throws ResourceNotFoundException")
        void updateOrderItemForCustomer_WrongToken_ThrowsNotFound() {
            when(orderItemRepository.findByIdAndOrder_Restaurant_Id(10L, tenantId))
                    .thenReturn(Optional.of(mockOrderItem));

            assertThrows(ResourceNotFoundException.class,
                    () -> orderItemService.updateOrderItemForCustomer(10L, 3, null, tenantId, "wrong-token"));
            verify(orderItemRepository, never()).save(any());
        }

        @Test
        @DisplayName("deleteOrderItemForCustomer - Success & Recalculates Total")
        void deleteOrderItemForCustomer_Success() {
            when(orderItemRepository.findByIdAndOrder_Restaurant_Id(10L, tenantId))
                    .thenReturn(Optional.of(mockOrderItem));
            when(orderItemRepository.findByOrderId(100L)).thenReturn(Collections.emptyList());

            orderItemService.deleteOrderItemForCustomer(10L, tenantId, VALID_TOKEN);

            verify(orderItemRepository).delete(mockOrderItem);
            assertEquals(BigDecimal.ZERO, mockOrder.getTotalAmount());
            verify(orderRepository).save(mockOrder);
        }

        @Test
        @DisplayName("deleteOrderItemForCustomer - Wrong token throws ResourceNotFoundException")
        void deleteOrderItemForCustomer_WrongToken_ThrowsNotFound() {
            when(orderItemRepository.findByIdAndOrder_Restaurant_Id(10L, tenantId))
                    .thenReturn(Optional.of(mockOrderItem));

            assertThrows(ResourceNotFoundException.class,
                    () -> orderItemService.deleteOrderItemForCustomer(10L, tenantId, "wrong-token"));
            verify(orderItemRepository, never()).delete(any());
        }

        @Test
        @DisplayName("getOrderItemsByOrderIdForCustomer - Valid token returns items")
        void getOrderItemsByOrderIdForCustomer_ValidToken_Success() {
            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));
            when(orderItemRepository.findByOrderId(100L)).thenReturn(List.of(mockOrderItem));

            List<OrderItem> items = orderItemService.getOrderItemsByOrderIdForCustomer(100L, tenantId, VALID_TOKEN);

            assertEquals(1, items.size());
        }

        @Test
        @DisplayName("getOrderItemsByOrderIdForCustomer - Wrong token throws ResourceNotFoundException")
        void getOrderItemsByOrderIdForCustomer_WrongToken_ThrowsNotFound() {
            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));

            assertThrows(ResourceNotFoundException.class,
                    () -> orderItemService.getOrderItemsByOrderIdForCustomer(100L, tenantId, "wrong-token"));
            verify(orderItemRepository, never()).findByOrderId(any());
        }

        @Test
        @DisplayName("getOrderItemByIdForCustomer - Valid token returns item")
        void getOrderItemByIdForCustomer_ValidToken_Success() {
            when(orderItemRepository.findByIdAndOrder_Restaurant_Id(10L, tenantId))
                    .thenReturn(Optional.of(mockOrderItem));

            OrderItem item = orderItemService.getOrderItemByIdForCustomer(10L, tenantId, VALID_TOKEN);

            assertEquals(10L, item.getId());
        }

        @Test
        @DisplayName("getOrderItemByIdForCustomer - Wrong token throws ResourceNotFoundException")
        void getOrderItemByIdForCustomer_WrongToken_ThrowsNotFound() {
            when(orderItemRepository.findByIdAndOrder_Restaurant_Id(10L, tenantId))
                    .thenReturn(Optional.of(mockOrderItem));

            assertThrows(ResourceNotFoundException.class,
                    () -> orderItemService.getOrderItemByIdForCustomer(10L, tenantId, "wrong-token"));
        }

        @Test
        @DisplayName("Logged-in owner can access their order without a token")
        void loggedInOwner_NoToken_Success() {
            User owner = new User();
            owner.setId(6L);
            owner.setEmail("owner@example.com");
            mockOrder.setUser(owner);

            mockAuthenticatedUser(owner);
            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));
            when(orderItemRepository.findByOrderId(100L)).thenReturn(List.of(mockOrderItem));

            List<OrderItem> items = orderItemService.getOrderItemsByOrderIdForCustomer(100L, tenantId, null);

            assertEquals(1, items.size());
        }

        @Test
        @DisplayName("Different logged-in customer cannot access another customer's order")
        void otherLoggedInCustomer_NoToken_ThrowsNotFound() {
            User owner = new User();
            owner.setId(6L);
            owner.setEmail("owner@example.com");
            mockOrder.setUser(owner);

            User other = new User();
            other.setId(9L);
            other.setEmail("other@example.com");

            mockAuthenticatedUser(other);
            when(orderRepository.findById(100L)).thenReturn(Optional.of(mockOrder));

            assertThrows(ResourceNotFoundException.class,
                    () -> orderItemService.getOrderItemsByOrderIdForCustomer(100L, tenantId, null));
            verify(orderItemRepository, never()).findByOrderId(any());
        }
    }

    // ==========================================
    // 2. STORE / STAFF FLOW TESTS
    // ==========================================

    @Nested
    @DisplayName("Staff Contextual Flow Tests")
    class StaffFlowTests {

        @Test
        @DisplayName("getOrderItemsByOrderIdForStaff - Success using Security Context Tenant")
        void getOrderItemsByOrderIdForStaff_Success() {
            mockAuthenticatedUser(mockStaffUser);
            when(orderRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.of(mockOrder));
            when(orderItemRepository.findByOrderId(100L)).thenReturn(List.of(mockOrderItem));

            List<OrderItem> items = orderItemService.getOrderItemsByOrderIdForStaff(100L);

            assertEquals(1, items.size());
            verify(orderItemRepository).findByOrderId(100L);
        }

        @Test
        @DisplayName("getOrderItemsByMenuItemIdForStaff - Success")
        void getOrderItemsByMenuItemIdForStaff_Success() {
            mockAuthenticatedUser(mockStaffUser);
            when(menuItemRepository.findByIdAndRestaurantId(50L, tenantId)).thenReturn(Optional.of(mockMenuItem));
            when(orderItemRepository.findByMenuItemId(50L)).thenReturn(List.of(mockOrderItem));

            List<OrderItem> items = orderItemService.getOrderItemsByMenuItemIdForStaff(50L);

            assertEquals(1, items.size());
            verify(orderItemRepository).findByMenuItemId(50L);
        }

        @Test
        @DisplayName("getOrderItemsByMenuItemIdForStaff - Cross Tenant Throws ResourceNotFoundException")
        void getOrderItemsByMenuItemIdForStaff_CrossTenant_ThrowsException() {
            mockAuthenticatedUser(mockStaffUser);
            when(menuItemRepository.findByIdAndRestaurantId(50L, tenantId)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> orderItemService.getOrderItemsByMenuItemIdForStaff(50L));
            verify(orderItemRepository, never()).findByMenuItemId(any());
        }

        @Test
        @DisplayName("addOrderItemForStaff - Success")
        void addOrderItemForStaff_Success() {
            mockAuthenticatedUser(mockStaffUser);
            when(orderRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.of(mockOrder));
            when(menuItemRepository.findByIdAndRestaurantId(50L, tenantId)).thenReturn(Optional.of(mockMenuItem));
            when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

            OrderItem result = orderItemService.addOrderItemForStaff(100L, 50L, 2, "Extra crispy");

            assertNotNull(result);
            assertEquals(2, result.getQuantity());
            assertEquals("Extra crispy", result.getSpecialInstructions());
            assertEquals(BigDecimal.valueOf(12.50), result.getUnitPrice());
            assertEquals(BigDecimal.valueOf(25.00), result.getSubtotal());
            verify(orderItemRepository).save(any(OrderItem.class));
        }
    }

    // ==========================================
    // 3. ADMIN / MAINTENANCE FLOW TESTS
    // ==========================================

    @Nested
    @DisplayName("Admin Override Flow Tests")
    class AdminFlowTests {

        @Test
        @DisplayName("forceUpdateOrderItemForAdmin - Bypasses status validation")
        void forceUpdateOrderItemForAdmin_BypassesStatusCheck() {
            // Order is in a status that regular users cannot modify
            mockOrder.setOrderStatus(OrderStatus.COMPLETED);

            when(orderItemRepository.findById(10L)).thenReturn(Optional.of(mockOrderItem));
            when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

            OrderItem mockItem2 = new OrderItem();
            mockItem2.setUnitPrice(BigDecimal.valueOf(12.50));
            mockItem2.setQuantity(5);
            when(orderItemRepository.findByOrderId(100L)).thenReturn(List.of(mockItem2));

            OrderItem updated = orderItemService.forceUpdateOrderItemForAdmin(10L, 5, "Admin adjustment");

            assertEquals(5, updated.getQuantity());
            assertEquals("Admin adjustment", updated.getSpecialInstructions());
            assertEquals(BigDecimal.valueOf(62.50), mockOrder.getTotalAmount());
            verify(orderItemRepository).save(mockOrderItem);
        }

        @Test
        @DisplayName("forceDeleteOrderItemForAdmin - Bypasses status validation and recalculates total")
        void forceDeleteOrderItemForAdmin_Success() {
            mockOrder.setOrderStatus(OrderStatus.CANCELLED);

            when(orderItemRepository.findById(10L)).thenReturn(Optional.of(mockOrderItem));
            when(orderItemRepository.findByOrderId(100L)).thenReturn(Collections.emptyList());

            orderItemService.forceDeleteOrderItemForAdmin(10L);

            verify(orderItemRepository).delete(mockOrderItem);
            assertEquals(BigDecimal.ZERO, mockOrder.getTotalAmount());
            verify(orderRepository).save(mockOrder);
        }

        @Test
        @DisplayName("forceUpdateOrderItemForAdmin - Throws InvalidInputException on zero quantity")
        void forceUpdateOrderItemForAdmin_ZeroQuantity_ThrowsException() {
            assertThrows(InvalidInputException.class,
                    () -> orderItemService.forceUpdateOrderItemForAdmin(10L, 0, "Invalid"));
            verify(orderItemRepository, never()).save(any());
        }
    }
}