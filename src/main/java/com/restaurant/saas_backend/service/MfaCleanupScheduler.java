package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.repository.MfaChallengeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Component
public class MfaCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(MfaCleanupScheduler.class);
    private static final Duration EXPIRED_RETENTION = Duration.ofHours(1);

    private final MfaChallengeRepository repository;

    public MfaCleanupScheduler(MfaChallengeRepository repository) {
        this.repository = repository;
    }

    @Scheduled(fixedDelayString = "${security.mfa.cleanup-interval-ms:900000}")
    @Transactional
    public void purgeExpiredChallenges() {
        Instant cutoff = Instant.now().minus(EXPIRED_RETENTION);
        long deleted = repository.deleteByExpiresAtBefore(cutoff);
        if (deleted > 0) {
            log.info("Purged {} expired MFA challenges older than {}", deleted, cutoff);
        }
    }
}