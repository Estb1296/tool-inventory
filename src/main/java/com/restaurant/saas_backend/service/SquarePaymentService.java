package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.dto.OrderRequestDTO;
import com.restaurant.saas_backend.model.Order;
import com.squareup.square.SquareClient;
import com.squareup.square.core.Environment;
import com.squareup.square.types.CreatePaymentRequest;
import com.squareup.square.types.CreatePaymentResponse;
import com.squareup.square.types.Payment;
import com.squareup.square.types.Money;
import com.squareup.square.types.Currency;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;
import java.util.Optional;
import java.util.UUID;

@Service
public class SquarePaymentService {

    @Value("${square.access.token}")
    private String squareAccessToken;

    @Value("${square.environment:sandbox}")
    private String squareEnvironment;

    public Optional<String> processPayment(Order order, String sourceId, String locationId) throws Exception {
        Environment env = "production".equalsIgnoreCase(squareEnvironment)
                ? Environment.PRODUCTION
                : Environment.SANDBOX;

        SquareClient squareClient = SquareClient.builder()
                .environment(env)
                .token(squareAccessToken)
                .build();

        // Charge the server's total, in cents
        long amountInCents = order.getTotalAmount()
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

        Money amountMoney = Money.builder()
                .amount(amountInCents)
                .currency(Currency.USD)
                .build();

        // One key per order: a retried request can't charge the same order twice
        CreatePaymentRequest createPaymentRequest = CreatePaymentRequest.builder()
                .sourceId(sourceId)
                .idempotencyKey("order-" + order.getId())
                .amountMoney(amountMoney)
                .locationId(locationId)
                .autocomplete(true)
                .build();

        CreatePaymentResponse response = squareClient.payments().create(createPaymentRequest);

        Payment payment = response.getPayment()
                .filter(p -> p.getId() != null && p.getId().isPresent())
                .orElseThrow(() -> new RuntimeException("Square payment failed or returned an invalid payment record."));

        return payment.getId();
    }
}