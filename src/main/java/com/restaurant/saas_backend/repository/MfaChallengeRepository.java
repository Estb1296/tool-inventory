package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.MfaChallenge;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.Optional;

public interface MfaChallengeRepository extends JpaRepository<MfaChallenge, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<MfaChallenge> findByChallengeId(String challengeId);

    // Optional cleanup/housekeeping queries for expired or old challenges
    long deleteByExpiresAtBefore(Instant cutoff);

    long deleteByUser_IdAndConsumedTrue(Long userId);
}
