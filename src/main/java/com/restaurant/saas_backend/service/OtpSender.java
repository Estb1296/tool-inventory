package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.model.MfaChallenge;
import com.restaurant.saas_backend.model.User;

public interface OtpSender {
    boolean supports(MfaChallenge.Channel channel);
    void sendOtp(User user, MfaChallenge.Channel channel, String rawCode, int ttlMinutes);
}