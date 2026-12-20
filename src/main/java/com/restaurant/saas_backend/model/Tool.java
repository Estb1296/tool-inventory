package com.restaurant.saas_backend.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tools")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tool {

    public enum Status {
        AVAILABLE,
        CHECKED_OUT,
        MAINTENANCE,
        RETIRED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(name = "asset_tag", nullable = false, unique = true, length = 64)
    private String assetTag;

    @Column(name = "qr_token", nullable = false, unique = true, updatable = false)
    @Setter(AccessLevel.NONE)
    private UUID qrToken;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 64)
    private String category;

    @Column(name = "serial_number", length = 120)
    private String serialNumber;

    @Column(name = "epicor_part_num", length = 64)
    private String epicorPartNum;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "home_location_id", nullable = false)
    private StorageLocation homeLocation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_location_id")
    private StorageLocation currentLocation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_holder_id")
    private User currentHolder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_job_id")
    private Job currentJob;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    @Builder.Default
    private Status status = Status.AVAILABLE;

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    @Setter(AccessLevel.NONE)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (qrToken == null) {
            qrToken = UUID.randomUUID();
        }
        if (currentLocation == null) {
            currentLocation = homeLocation;
        }
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}