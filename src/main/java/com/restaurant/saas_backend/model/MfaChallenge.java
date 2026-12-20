package com.restaurant.saas_backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "mfa_challenges", indexes = {
        @Index(name = "idx_mfa_user_expires", columnList = "user_id, expires_at")
})
public class MfaChallenge {

    public enum Channel {
        EMAIL,
        SMS
    }

    @Setter
    @Getter
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Getter
    @Column(nullable = false, unique = true, length = 64)
    private String challengeId;

    @Setter
    @Getter
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Setter
    @Getter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Channel channel;

    @Getter
    @Setter
    @Column(nullable = false, length = 128)
    private String codeHash;

    @Getter
    @Setter
    @Column(nullable = false)
    private Instant expiresAt;

    @Getter
    @Setter
    @Column(nullable = false)
    private Instant lastSentAt;

    @Getter
    @Setter
    @Column(nullable = false)
    private int attempts = 0;

    @Getter
    @Setter
    @Column(nullable = false)
    private int resendCount = 0;

    @Getter
    @Setter
    @Column(nullable = false)
    private boolean consumed = false;

}