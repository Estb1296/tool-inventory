package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.dto.OrderRequestDTO;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.param.PaymentIntentCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class StripePaymentService {

    @Value("${stripe.api.key}")
    private String stripeApiKey;

    public String createPaymentIntent(OrderRequestDTO orderDto) throws StripeException {
        // Initialize Stripe API key
        Stripe.apiKey = stripeApiKey;

        // 1. Security Check: Convert total amount to cents (Stripe requires integer amounts in cents)
        long amountInCents = Math.round(orderDto.getTotalAmount() * 100);

        // 2. Build Stripe Payment Intent Parameters
        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setCurrency("usd")
                .setAmount(amountInCents)
                .putMetadata("restaurantId", String.valueOf(orderDto.getRestaurantId()))
                .putMetadata("orderId", String.valueOf(orderDto.getOrderId()))
                .setAutomaticPaymentMethods(
                        PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                                .setEnabled(true)
                                .build()
                )
                .build();

        // 3. Create Intent with Stripe
        PaymentIntent paymentIntent = PaymentIntent.create(params);

        // 4. Return the client secret to the frontend so it can mount Stripe Elements
        return paymentIntent.getClientSecret();
    }
}