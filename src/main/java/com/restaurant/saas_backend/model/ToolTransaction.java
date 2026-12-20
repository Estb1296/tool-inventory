package com.restaurant.saas_backend.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tool_transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ToolTransaction {

    public enum Action {
        CHECK_OUT,
        CHECK_IN,
        TRANSFER,
        WRONG_SHELF_ATTEMPT,
        MARK_MAINTENANCE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, updatable = false)
    @Setter(AccessLevel.NONE)
    private UUID eventId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tool_id", nullable = false, updatable = false)
    private Tool tool;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false, updatable = false)
    private User actorUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "holder_user_id", updatable = false)
    private User holderUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", updatable = false)
    private Job job;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scanned_location_id", updatable = false)
    private StorageLocation scannedLocation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "expected_location_id", updatable = false)
    private StorageLocation expectedLocation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 32)
    private Action action;

    @Column(name = "wrong_shelf", nullable = false, updatable = false)
    private boolean wrongShelf;

    @Column(length = 500, updatable = false)
    private String notes;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private Instant occurredAt;

    @PrePersist
    void onCreate() {
        if (eventId == null) {
            eventId = UUID.randomUUID();
        }
        if (occurredAt == null) {
            occurredAt = Instant.now();
        }
    }
}