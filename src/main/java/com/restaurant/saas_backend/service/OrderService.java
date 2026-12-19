package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.dto.OrderRequestDTO;
import com.restaurant.saas_backend.dto.PosOrderRequest;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.*;
import com.restaurant.saas_backend.repository.*;
import com.restaurant.saas_backend.security.SecurityUtils;
import com.stripe.exception.StripeException;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final MenuItemRepository menuItemRepository;
    private final MenuItemSizeRepository menuItemSizeRepository;
    @Value("${app.tax-rate:0.0825}")
    private BigDecimal taxRate;
    @Getter
    private final RestaurantRepository restaurantRepository;
    @Getter
    private final RestaurantService restaurantService;
    private final StripePaymentService stripePaymentService;// Injected properly via Spring

    public OrderService(OrderRepository orderRepository,
                        UserRepository userRepository,
                        MenuItemRepository menuItemRepository, MenuItemSizeRepository menuItemSizeRepository,
                        RestaurantRepository restaurantRepository,
                        RestaurantService restaurantService,
                        StripePaymentService stripePaymentService) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.menuItemRepository = menuItemRepository;
        this.menuItemSizeRepository = menuItemSizeRepository;
        this.restaurantRepository = restaurantRepository;
        this.restaurantService = restaurantService;
        this.stripePaymentService = stripePaymentService;
    }

    private User getCurrentAuthenticatedUser() {
        String currentEmail = SecurityUtils.getCurrentUsername()
                .orElseThrow(() -> new IllegalStateException("No authenticated user found"));

        return userRepository.findByEmail(currentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentEmail));
    }

    public Long getCurrentUserRestaurantId() {
        User currentUser = getCurrentAuthenticatedUser();
        if (currentUser.getRestaurant() == null) {
            throw new IllegalStateException("Authenticated user is not assigned to any restaurant tenant.");
        }
        return currentUser.getRestaurant().getId();
    }

    private void validateTenantAccess(Long requestedRestaurantId) {
        Long authenticatedRestaurantId = getCurrentUserRestaurantId();
        if (!authenticatedRestaurantId.equals(requestedRestaurantId)) {
            throw new AccessDeniedException("Unauthorized access to restaurant id: " + requestedRestaurantId);
        }
    }

    private void validatePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new InvalidInputException(fieldName + " must be a positive number");
        }
    }

    // ==========================================
    // CUSTOMER METHODS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Order> getOrdersForCurrentUser() {
        User currentUser = getCurrentAuthenticatedUser();
        List<Order> orders = orderRepository.findByUserId(currentUser.getId());
        if (orders.isEmpty()) {
            throw new ResourceNotFoundException("No orders found for user id: " + currentUser.getId());
        }
        return orders;
    }

    @Transactional(readOnly = true)
    public Order getLatestOrderForCurrentUser() {
        User currentUser = getCurrentAuthenticatedUser();
        return orderRepository.findFirstByUserIdOrderByCreatedAtDesc(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No orders found for user id: " + currentUser.getId()));
    }

    public Order createOrderForCurrentUser(Long restaurantId, Order orderRequest) {
        validatePositiveId(restaurantId, "Restaurant ID");
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found with id: " + restaurantId));

        User currentUser = getCurrentAuthenticatedUser();
        orderRequest.setRestaurant(restaurant);
        orderRequest.setUser(currentUser);
        orderRequest.setOrderStatus(OrderStatus.PENDING);

        if (orderRequest.getPaymentStatus() == null) {
            orderRequest.setPaymentStatus(PaymentStatus.PENDING);
        }

        return orderRepository.save(orderRequest);
    }

    public void cancelCustomerOrder(Long orderId) {
        Order order = getCustomerOrderById(orderId);
        if (order.getOrderStatus() != OrderStatus.PENDING) {
            throw new InvalidInputException("Cannot cancel an order that is already in preparation or completed.");
        }
        order.setOrderStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);
    }

    // ==========================================
    // STAFF METHODS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Order> getOrdersForCurrentRestaurant() {
        Long restaurantId = getCurrentUserRestaurantId();
        return getOrdersByRestaurant(restaurantId);
    }

    @Transactional(readOnly = true)
    public List<Order> getOrdersForCurrentRestaurantByStatus(OrderStatus status) {
        Long restaurantId = getCurrentUserRestaurantId();
        return getOrderByRestaurantIdAndStatus(restaurantId, status);
    }

    @Transactional(readOnly = true)
    public List<Order> getOrderByRestaurantIdAndUserId(Long userId, Long restaurantId) {
        validatePositiveId(userId, "User ID");
        validatePositiveId(restaurantId, "Restaurant ID");
        validateTenantAccess(restaurantId);

        List<Order> orders = orderRepository.findByRestaurantIdAndUserId(restaurantId, userId);
        if (orders.isEmpty()) {
            throw new ResourceNotFoundException("No orders found for user id " + userId + " at restaurant id " + restaurantId);
        }
        return orders;
    }

    @Transactional(readOnly = true)
    public List<Order> getOrderByRestaurantIdAndStatus(Long restaurantId, OrderStatus status) {
        validatePositiveId(restaurantId, "Restaurant ID");
        if (status == null) {
            throw new InvalidInputException("Order status cannot be null");
        }
        validateTenantAccess(restaurantId);

        List<Order> orders = orderRepository.findByRestaurantIdAndOrderStatus(restaurantId, status);
        if (orders.isEmpty()) {
            throw new ResourceNotFoundException("No orders found with status '" + status + "' for restaurant id " + restaurantId);
        }
        return orders;
    }

    @Transactional(readOnly = true)
    public List<Order> getOrdersByRestaurant(Long restaurantId) {
        validatePositiveId(restaurantId, "Restaurant ID");
        validateTenantAccess(restaurantId);

        List<Order> orders = orderRepository.findByRestaurantId(restaurantId);
        if (orders.isEmpty()) {
            throw new ResourceNotFoundException("No orders found for restaurant id: " + restaurantId);
        }
        return orders;
    }

    @Transactional(readOnly = true)
    public List<Order> getOrdersByCreationAtRestaurant(Long restaurantId) {
        validatePositiveId(restaurantId, "Restaurant ID");
        validateTenantAccess(restaurantId);

        List<Order> orders = orderRepository.findByRestaurantIdOrderByCreatedAtDesc(restaurantId);
        if (orders.isEmpty()) {
            throw new ResourceNotFoundException("No orders found for restaurant id: " + restaurantId);
        }
        return orders;
    }

    public Order updateOrderStatusForCurrentRestaurant(Long orderId, OrderStatus newStatus) {
        if (newStatus == null) {
            throw new InvalidInputException("Order status cannot be null");
        }
        Order order = getStaffOrderById(orderId);
        order.setOrderStatus(newStatus);
        return orderRepository.save(order);
    }

    public void deleteOrderForCurrentRestaurant(Long orderId) {
        Order order = getStaffOrderById(orderId);
        orderRepository.delete(order);
    }

    // ==========================================
    // POS / COUNTER CHECKOUT
    // ==========================================

    public Order createPosOrder(PosOrderRequest request) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new InvalidInputException("Order must contain at least one item.");
        }

        User staffUser = getCurrentAuthenticatedUser();
        if (staffUser.getRestaurant() == null) {
            throw new IllegalStateException("Staff user is not assigned to any restaurant tenant.");
        }
        Restaurant restaurant = staffUser.getRestaurant();

        Order order = new Order();
        order.setRestaurant(restaurant);
        order.setStaffMember(staffUser);
        order.setUser(null);
        order.setOrderType(request.getOrderType() != null ? request.getOrderType() : OrderType.WALK_IN);
        order.setPaymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : PaymentMethod.CASH);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setOrderStatus(OrderStatus.RECEIVED);
        order.setTableNumber(request.getTableNumber());

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();

        for (PosOrderRequest.OrderItemRequest itemReq : request.getItems()) {
            MenuItem menuItem = menuItemRepository.findById(itemReq.getMenuItemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Menu item not found: " + itemReq.getMenuItemId()));

            if (!menuItem.getRestaurant().getId().equals(restaurant.getId())) {
                throw new InvalidInputException("Menu item id " + menuItem.getId() + " does not belong to this restaurant.");
            }

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setMenuItem(menuItem);
            orderItem.setQuantity(itemReq.getQuantity());
            orderItem.setUnitPrice(menuItem.getPrice());

            BigDecimal lineTotal = menuItem.getPrice().multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            orderItem.setSubtotal(lineTotal);

            totalAmount = totalAmount.add(lineTotal);
            orderItems.add(orderItem);
        }

        BigDecimal tax = totalAmount.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        order.setTotalAmount(totalAmount.add(tax));
        order.setItems(orderItems);

        return orderRepository.save(order);
    }

    // ==========================================
    // ADMIN / SYSTEM-WIDE METHODS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Order> getOrdersForTenantForAdmin(Long tenantId) {
        validatePositiveId(tenantId, "Tenant ID");
        return orderRepository.findByRestaurantId(tenantId);
    }

    public Order forceUpdateOrderStatusForAdmin(Long orderId, OrderStatus status) {
        validatePositiveId(orderId, "Order ID");
        if (status == null) {
            throw new InvalidInputException("Status cannot be null");
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        order.setOrderStatus(status);
        return orderRepository.save(order);
    }

    public void forceDeleteOrderForAdmin(Long orderId) {
        validatePositiveId(orderId, "Order ID");
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        orderRepository.delete(order);
    }

    // ==========================================
    // CUSTOMER METHODS (Double Layered Scoping)
    // ==========================================

    @Transactional(readOnly = true)
    public Order getCustomerOrderById(Long orderId) {
        validatePositiveId(orderId, "Order ID");
        User currentUser = getCurrentAuthenticatedUser();

        Order order = orderRepository.findByIdAndUserId(orderId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        if (!order.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Unauthorized access to order id: " + orderId);
        }

        return order;
    }

    // ==========================================
    // ONLINE CHECKOUT WITH STRIPE
    // ==========================================

    public Map<String, Object> createOnlineOrderWithPayment(Long restaurantId, PosOrderRequest request) throws StripeException {
        validatePositiveId(restaurantId, "Restaurant ID");
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found with id: " + restaurantId));

        // Optional user lookup (won't crash if unauthenticated)
        User currentUser = null;
        try {
            currentUser = getCurrentAuthenticatedUser();
        } catch (Exception e) {
            // Guest user checking out without an account
        }

        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new InvalidInputException("Order must contain at least one item.");
        }

        // STEP 4: Guests must give a name, since there's no account to look them up by
        String customerName = request.getCustomerName() != null ? request.getCustomerName().trim() : null;
        if (currentUser == null && (customerName == null || customerName.isEmpty())) {
            throw new InvalidInputException("Customer name is required for guest checkout.");
        }

        Order order = new Order();
        order.setRestaurant(restaurant);
        order.setUser(currentUser); // Can be null for guests!
        order.setCustomerName(customerName); // STEP 4
        order.setAccessToken(java.util.UUID.randomUUID().toString()); // STEP 4: proves ownership for guests
        order.setOrderType(request.getOrderType() != null ? request.getOrderType() : OrderType.ONLINE_PICKUP);
        order.setPaymentMethod(PaymentMethod.STRIPE);
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.setOrderStatus(OrderStatus.PENDING);
        order.setTableNumber(request.getTableNumber());

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();

        for (PosOrderRequest.OrderItemRequest itemReq : request.getItems()) {
            MenuItem menuItem = menuItemRepository.findById(itemReq.getMenuItemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Menu item not found: " + itemReq.getMenuItemId()));

            if (!menuItem.getRestaurant().getId().equals(restaurant.getId())) {
                throw new InvalidInputException("Menu item id " + menuItem.getId() + " does not belong to this restaurant.");
            }

            BigDecimal unitPrice = unitPriceFor(menuItem, itemReq);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setMenuItem(menuItem);
            orderItem.setQuantity(itemReq.getQuantity());
            orderItem.setUnitPrice(unitPrice);
            orderItem.setHeatLevel(normalizeHeat(itemReq.getHeatLevel()));

            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            orderItem.setSubtotal(lineTotal);

            totalAmount = totalAmount.add(lineTotal);
            orderItems.add(orderItem);
        }

        // Tax is added on the server so the charge matches what the customer sees
        BigDecimal tax = totalAmount.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal grandTotal = totalAmount.add(tax);

        order.setTotalAmount(grandTotal);
        order.setItems(orderItems);

        Order savedOrder = orderRepository.save(order);

        OrderRequestDTO stripeDto = new OrderRequestDTO();
        stripeDto.setOrderId(savedOrder.getId());
        stripeDto.setRestaurantId(restaurantId);
        stripeDto.setTotalAmount(grandTotal.doubleValue());

        String clientSecret = stripePaymentService.createPaymentIntent(stripeDto);

        Map<String, Object> response = new HashMap<>();
        response.put("clientSecret", clientSecret);
        response.put("orderId", savedOrder.getId());
        response.put("accessToken", savedOrder.getAccessToken());
        response.put("totalAmount", grandTotal);
        return response;
    }

    // ==========================================
    // STAFF METHODS (Double Layered Scoping)
    // ==========================================

    @Transactional(readOnly = true)
    public Order getStaffOrderById(Long orderId) {
        validatePositiveId(orderId, "Order ID");

        Long currentTenantId = getCurrentUserRestaurantId();

        Order order = orderRepository.findByIdAndRestaurantId(orderId, currentTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        if (!order.getRestaurant().getId().equals(currentTenantId)) {
            throw new ResourceNotFoundException("Order not found with id: " + orderId);
        }

        return order;
    }
    @Transactional(readOnly = true)
    public Order getOrderForPayment(Long orderId, String presentedToken) {
        User currentUser = null;
        try {
            currentUser = getCurrentAuthenticatedUser();
        } catch (Exception e) {
            // guest
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        if (!OrderAccess.canAccess(order, currentUser, presentedToken)) {
            throw new ResourceNotFoundException("Order not found with id: " + orderId);
        }
        if (order.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new InvalidInputException("This order has already been paid.");
        }
        return order;
    }

    @Transactional
    public void markOrderPaid(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        order.setPaymentStatus(PaymentStatus.PAID);
        orderRepository.save(order);
    }
    private static final java.util.Set<String> HEAT_LEVELS =
            java.util.Set.of("no-heat", "mild", "medium", "hot", "extra-hot", "rr-reaper");

    private BigDecimal unitPriceFor(MenuItem menuItem, PosOrderRequest.OrderItemRequest itemReq) {
        BigDecimal price = menuItem.getPrice();

        String size = itemReq.getDrinkSize();
        if (size != null && !size.isBlank()) {
            MenuItemSize chosen = menuItemSizeRepository
                    .findByMenuItemIdAndLabel(menuItem.getId(), size)
                    .orElseThrow(() -> new InvalidInputException(
                            "Size '" + size + "' is not available for menu item " + menuItem.getId() + "."));
            price = chosen.getPrice();
        }

        String heat = normalizeHeat(itemReq.getHeatLevel());
        if (heat != null && !"no-heat".equals(heat)) {
            price = price.add(menuItem.getHeatUpcharge());
        }

        return price.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private String normalizeHeat(String heat) {
        if (heat == null || heat.isBlank()) return null;
        if (!HEAT_LEVELS.contains(heat)) {
            throw new InvalidInputException("Unknown heat level: " + heat);
        }
        return heat;
    }
}