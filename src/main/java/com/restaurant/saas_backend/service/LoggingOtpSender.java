package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.model.MfaChallenge;
import com.restaurant.saas_backend.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * DEV ONLY. Prints the code to the server console instead of sending it. Active by default
 * until a real email or SMS sender exists. Never use with real data.
 */
@Component
@ConditionalOnProperty(name = "app.mfa.sender", havingValue = "log", matchIfMissing = true)
public class LoggingOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingOtpSender.class);

    @Override
    public boolean supports(MfaChallenge.Channel channel) {
        return true;
    }

    @Override
    public void sendOtp(User user, MfaChallenge.Channel channel, String rawCode, int ttlMinutes) {
        log.info("[DEV ONLY] {} code for employee {}: {} (expires in {} min)",
                channel, user.getEmployeeNumber(), rawCode, ttlMinutes);
    }
}