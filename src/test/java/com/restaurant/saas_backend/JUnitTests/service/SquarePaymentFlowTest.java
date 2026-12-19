package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.dto.PosOrderRequest;
import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.model.Order;
import com.restaurant.saas_backend.model.PaymentStatus;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.dto.OrderRequestDTO;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.OrderRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.service.OrderService;
import com.restaurant.saas_backend.service.StripePaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SquarePaymentFlowTest {

    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @Mock private MenuItemRepository menuItemRepository;
    @Mock private RestaurantRepository restaurantRepository;
    @Mock private StripePaymentService stripePaymentService;

    @InjectMocks
    private OrderService orderService;

    private Order order;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(orderService, "taxRate", new BigDecimal("0.0825"));

        order = new Order();
        ReflectionTestUtils.setField(order, "id", 46L);
        order.setAccessToken("valid-token");
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.setTotalAmount(new BigDecimal("16.24"));
    }

    // ---------- getOrderForPayment ----------

    @Test
    void guestWithCorrectTokenCanLoadPendingOrder() {
        when(orderRepository.findById(46L)).thenReturn(Optional.of(order));

        Order result = orderService.getOrderForPayment(46L, "valid-token");

        assertSame(order, result);
    }

    @Test
    void guestWithWrongTokenIsRejectedAsNotFound() {
        when(orderRepository.findById(46L)).thenReturn(Optional.of(order));

        assertThrows(RuntimeException.class,
                () -> orderService.getOrderForPayment(46L, "wrong-token"));
    }

    @Test
    void guestWithNoTokenIsRejectedAsNotFound() {
        when(orderRepository.findById(46L)).thenReturn(Optional.of(order));

        assertThrows(RuntimeException.class,
                () -> orderService.getOrderForPayment(46L, null));
    }

    @Test
    void missingOrderIsRejected() {
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> orderService.getOrderForPayment(99L, "valid-token"));
    }

    @Test
    void alreadyPaidOrderCannotBeChargedAgain() {
        order.setPaymentStatus(PaymentStatus.PAID);
        when(orderRepository.findById(46L)).thenReturn(Optional.of(order));

        assertThrows(RuntimeException.class,
                () -> orderService.getOrderForPayment(46L, "valid-token"));
    }

    // ---------- markOrderPaid ----------

    @Test
    void markOrderPaidSetsStatusAndSaves() {
        when(orderRepository.findById(46L)).thenReturn(Optional.of(order));

        orderService.markOrderPaid(46L);

        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        verify(orderRepository).save(order);
    }

    // ---------- tax on online checkout ----------

    @Test
    void onlineCheckoutAddsTaxToTotalAndSendsSameAmountToStripe() throws Exception {
        Restaurant restaurant = mock(Restaurant.class);
        when(restaurant.getId()).thenReturn(6L);
        when(restaurantRepository.findById(6L)).thenReturn(Optional.of(restaurant));

        MenuItem menuItem = mock(MenuItem.class);
        when(menuItem.getPrice()).thenReturn(new BigDecimal("10.00"));
        when(menuItem.getRestaurant()).thenReturn(restaurant);
        when(menuItemRepository.findById(1L)).thenReturn(Optional.of(menuItem));

        PosOrderRequest.OrderItemRequest item = mock(PosOrderRequest.OrderItemRequest.class);
        when(item.getMenuItemId()).thenReturn(1L);
        when(item.getQuantity()).thenReturn(1);

        PosOrderRequest request = mock(PosOrderRequest.class);
        when(request.getItems()).thenReturn(List.of(item));
        when(request.getCustomerName()).thenReturn("Jane Guest");

        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 47L);
            return saved;
        });
        when(stripePaymentService.createPaymentIntent(any(OrderRequestDTO.class))).thenReturn("secret_test");

        Map<String, Object> response = orderService.createOnlineOrderWithPayment(6L, request);

        // $10.00 + 8.25% tax = $10.83
        assertEquals(0, new BigDecimal("10.83").compareTo((BigDecimal) response.get("totalAmount")));

        ArgumentCaptor<OrderRequestDTO> captor = ArgumentCaptor.forClass(OrderRequestDTO.class);
        verify(stripePaymentService).createPaymentIntent(captor.capture());
        assertEquals(10.83, captor.getValue().getTotalAmount(), 0.001);
        assertEquals(47L, captor.getValue().getOrderId());
    }

    public UserRepository getUserRepository() {
        return userRepository;
    }

    public void setUserRepository(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
}
