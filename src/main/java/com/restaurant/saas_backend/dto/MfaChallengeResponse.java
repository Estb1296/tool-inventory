package com.restaurant.saas_backend.dto;

import com.restaurant.saas_backend.model.MfaChallenge;

public record MfaChallengeResponse(
        boolean mfaRequired,
        String challengeId,
        MfaChallenge.Channel channel,
        String maskedDestination,
        long expiresInSeconds
) {
    public static MfaChallengeResponse from(MfaChallenge challenge, String maskedDestination) {
        long remaining = Math.max(0, challenge.getExpiresAt().getEpochSecond() - java.time.Instant.now().getEpochSecond());
        return new MfaChallengeResponse(true, challenge.getChallengeId(), challenge.getChannel(), maskedDestination, remaining);
    }
}
