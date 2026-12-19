package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.*;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.OrderItemRepository;
import com.restaurant.saas_backend.repository.OrderRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class OrderItemService {

    private final OrderItemRepository orderItemRepository;
    private final OrderRepository orderRepository;
    private final MenuItemRepository menuItemRepository;
    private final UserRepository userRepository;

    public OrderItemService(OrderItemRepository orderItemRepository,
                            OrderRepository orderRepository,
                            MenuItemRepository menuItemRepository,
                            UserRepository userRepository) {
        this.orderItemRepository = orderItemRepository;
        this.orderRepository = orderRepository;
        this.menuItemRepository = menuItemRepository;
        this.userRepository = userRepository;
    }

    // ==========================================
    // AUTHENTICATION & TENANT SECURITY HELPERS
    // ==========================================

    private User getCurrentAuthenticatedUser() {
        String currentEmail = SecurityUtils.getCurrentUsername()
                .orElseThrow(() -> new IllegalStateException("No authenticated user found in security context"));

        return userRepository.findByEmail(currentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentEmail));
    }

    // Returns null for guests instead of throwing, so guest checkout flows still work
    private User getCurrentUserOrNull() {
        try {
            return getCurrentAuthenticatedUser();
        } catch (RuntimeException e) {
            return null;
        }
    }

    public Long getCurrentUserRestaurantId() {
        User currentUser = getCurrentAuthenticatedUser();
        if (currentUser.getRestaurant() == null) {
            throw new IllegalStateException("Authenticated user is not assigned to any restaurant tenant.");
        }
        return currentUser.getRestaurant().getId();
    }

    // Customer access: the logged-in owner, or a guest presenting the order's access token.
    // Returns 404 on failure so a caller can't tell a real order from a missing one.
    private void assertCustomerCanAccess(Order order, String orderToken) {
        if (!OrderAccess.canAccess(order, getCurrentUserOrNull(), orderToken)) {
            throw new ResourceNotFoundException("Order not found with id: " + order.getId());
        }
    }

    private void validateOrderModifiable(Order order) {
        if (order == null || order.getOrderStatus() == null) {
            return;
        }

        OrderStatus status = order.getOrderStatus();

        if (status == OrderStatus.IN_PREPARATION ||
                status == OrderStatus.READY ||
                status == OrderStatus.DELIVERED ||
                status == OrderStatus.COMPLETED ||
                status == OrderStatus.CANCELLED) {
            throw new InvalidInputException("Cannot modify line items for an order in status: " + status);
        }
    }

    private void recalculateOrderTotal(Order order) {
        List<OrderItem> items = orderItemRepository.findByOrderId(order.getId());
        BigDecimal newTotal = items.stream()
                .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        order.setTotalAmount(newTotal);
        orderRepository.save(order);
    }

    // ==========================================
    // 1. PUBLIC / CUSTOMER FLOWS (guest or logged-in owner)
    // ==========================================

    @Transactional(readOnly = true)
    public List<OrderItem> getOrderItemsByOrderIdForCustomer(Long orderId, Long tenantId, String orderToken) {
        validatePositiveId(orderId, "Order ID");
        Order order = findOrderAndValidateTenant(orderId, tenantId);
        assertCustomerCanAccess(order, orderToken);
        return orderItemRepository.findByOrderId(order.getId());
    }

    @Transactional(readOnly = true)
    public OrderItem getOrderItemByIdForCustomer(Long id, Long tenantId, String orderToken) {
        OrderItem item = loadItemInTenant(id, tenantId);
        assertCustomerCanAccess(item.getOrder(), orderToken);
        return item;
    }

    public OrderItem addOrderItemForCustomer(Long orderId, Long menuItemId, Integer quantity, String instructions, Long tenantId, String orderToken) {
        return addOrderItemInternal(orderId, menuItemId, quantity, instructions, tenantId, orderToken);
    }

    public OrderItem updateOrderItemForCustomer(Long id, Integer quantity, String instructions, Long tenantId, String orderToken) {
        validateQuantity(quantity);
        OrderItem existingItem = getOrderItemByIdForCustomer(id, tenantId, orderToken);
        return updateOrderItemInternal(existingItem, quantity, instructions);
    }

    public void deleteOrderItemForCustomer(Long id, Long tenantId, String orderToken) {
        OrderItem existingItem = getOrderItemByIdForCustomer(id, tenantId, orderToken);
        deleteOrderItemInternal(existingItem);
    }

    // ==========================================
    // 2. STORE / STAFF FLOWS
    // ==========================================

    @Transactional(readOnly = true)
    public List<OrderItem> getOrderItemsByOrderIdForStaff(Long orderId) {
        validatePositiveId(orderId, "Order ID");
        Long currentTenantId = getCurrentUserRestaurantId();

        // 1. Fetch Order scoped to current staff tenant
        Order order = orderRepository.findByIdAndRestaurantId(orderId, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        // 2. Fetch OrderItems for the validated order
        return orderItemRepository.findByOrderId(order.getId());
    }

    @Transactional(readOnly = true)
    public OrderItem getOrderItemByIdForStaff(Long id) {
        Long staffTenantId = getCurrentUserRestaurantId();
        return loadItemInTenant(id, staffTenantId);
    }

    @Transactional(readOnly = true)
    public List<OrderItem> getOrderItemsByMenuItemIdForStaff(Long menuItemId) {
        validatePositiveId(menuItemId, "Menu Item ID");
        Long currentTenantId = getCurrentUserRestaurantId();

        // 1. Enforce tenant isolation on the MenuItem itself
        MenuItem menuItem = menuItemRepository.findByIdAndRestaurantId(menuItemId, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu Item not found with id: " + menuItemId));

        // 2. Return order items associated with this tenant's menu item
        return orderItemRepository.findByMenuItemId(menuItem.getId());
    }

    @Transactional
    public OrderItem addOrderItemForStaff(Long orderId, Long menuItemId, Integer quantity, String specialInstructions) {
        Long currentTenantId = getCurrentUserRestaurantId();

        // 1. Fetch Order scoped to current tenant
        Order order = orderRepository.findByIdAndRestaurantId(orderId, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        // 2. Fetch MenuItem scoped to current tenant (returns 404 instead of 403)
        MenuItem menuItem = menuItemRepository.findByIdAndRestaurantId(menuItemId, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("MenuItem not found with id: " + menuItemId));

        // 3. Create and attach OrderItem
        OrderItem orderItem = new OrderItem();
        orderItem.setOrder(order);
        orderItem.setMenuItem(menuItem);
        orderItem.setQuantity(quantity);
        orderItem.setUnitPrice(menuItem.getPrice());
        orderItem.setSubtotal(menuItem.getPrice().multiply(BigDecimal.valueOf(quantity)));
        orderItem.setSpecialInstructions(specialInstructions);

        return orderItemRepository.save(orderItem);
    }

    public OrderItem updateOrderItemForStaff(Long id, Integer quantity, String instructions) {
        Long staffTenantId = getCurrentUserRestaurantId();
        validateQuantity(quantity);
        OrderItem existingItem = loadItemInTenant(id, staffTenantId);
        return updateOrderItemInternal(existingItem, quantity, instructions);
    }

    public void deleteOrderItemForStaff(Long id) {
        Long staffTenantId = getCurrentUserRestaurantId();
        OrderItem existingItem = loadItemInTenant(id, staffTenantId);
        deleteOrderItemInternal(existingItem);
    }

    // ==========================================
    // 3. PLATFORM ADMIN / MAINTENANCE FLOWS
    // ==========================================

    @Transactional(readOnly = true)
    public List<OrderItem> getOrderItemsByOrderIdForAdmin(Long orderId, Long tenantId) {
        validatePositiveId(orderId, "Order ID");
        Order order = findOrderAndValidateTenant(orderId, tenantId);
        return orderItemRepository.findByOrderId(order.getId());
    }

    public OrderItem forceUpdateOrderItemForAdmin(Long id, Integer quantity, String instructions) {
        validatePositiveId(id, "OrderItem ID");
        validateQuantity(quantity);

        OrderItem item = orderItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("OrderItem not found with id: " + id));

        // Admin bypasses validateOrderModifiable check
        item.setQuantity(quantity);
        if (instructions != null) {
            item.setSpecialInstructions(instructions);
        }

        OrderItem saved = orderItemRepository.save(item);
        recalculateOrderTotal(item.getOrder());
        return saved;
    }

    public void forceDeleteOrderItemForAdmin(Long id) {
        validatePositiveId(id, "OrderItem ID");
        OrderItem item = orderItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("OrderItem not found with id: " + id));

        Order parentOrder = item.getOrder();
        orderItemRepository.delete(item);
        recalculateOrderTotal(parentOrder);
    }

    // ==========================================
    // SHARED PRIVATE EXECUTION ENGINE
    // ==========================================

    private OrderItem addOrderItemInternal(Long orderId, Long menuItemId, Integer quantity, String instructions, Long tenantId, String orderToken) {
        validateQuantity(quantity);
        Order parentOrder = findOrderAndValidateTenant(orderId, tenantId);
        assertCustomerCanAccess(parentOrder, orderToken);

        validateOrderModifiable(parentOrder);

        MenuItem menuItem = menuItemRepository.findById(menuItemId)
                .orElseThrow(() -> new ResourceNotFoundException("MenuItem not found with id: " + menuItemId));

        if (!menuItem.getRestaurant().getId().equals(tenantId)) {
            throw new AccessDeniedException("Menu item does not belong to the restaurant tenant: " + tenantId);
        }

        OrderItem newItem = new OrderItem();
        newItem.setOrder(parentOrder);
        newItem.setMenuItem(menuItem);
        newItem.setQuantity(quantity);
        newItem.setSpecialInstructions(instructions);
        newItem.setUnitPrice(menuItem.getPrice());

        OrderItem saved = orderItemRepository.save(newItem);
        recalculateOrderTotal(parentOrder);
        return saved;
    }

    // Takes an already-loaded and already-authorized item
    private OrderItem updateOrderItemInternal(OrderItem existingItem, Integer quantity, String instructions) {
        Order parentOrder = existingItem.getOrder();

        validateOrderModifiable(parentOrder);

        existingItem.setQuantity(quantity);
        if (instructions != null) {
            existingItem.setSpecialInstructions(instructions);
        }

        OrderItem updated = orderItemRepository.save(existingItem);
        recalculateOrderTotal(parentOrder);
        return updated;
    }

    // Takes an already-loaded and already-authorized item
    private void deleteOrderItemInternal(OrderItem existingItem) {
        Order parentOrder = existingItem.getOrder();

        validateOrderModifiable(parentOrder);

        orderItemRepository.delete(existingItem);
        recalculateOrderTotal(parentOrder);
    }

    // Tenant-scoped lookup with no customer access check. Used by staff.
    private OrderItem loadItemInTenant(Long id, Long tenantId) {
        validatePositiveId(id, "OrderItem ID");
        return orderItemRepository.findByIdAndOrder_Restaurant_Id(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("OrderItem not found with id: " + id));
    }

    private Order findOrderAndValidateTenant(Long orderId, Long tenantId) {
        validatePositiveId(orderId, "Order ID");
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        if (!order.getRestaurant().getId().equals(tenantId)) {
            throw new AccessDeniedException("Order does not belong to the requested restaurant tenant.");
        }
        return order;
    }

    private void validatePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new InvalidInputException(fieldName + " must be a positive number");
        }
    }

    private void validateQuantity(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new InvalidInputException("Quantity must be greater than zero");
        }
    }
}