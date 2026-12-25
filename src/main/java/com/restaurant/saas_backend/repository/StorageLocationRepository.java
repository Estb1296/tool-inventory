package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.StorageLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface StorageLocationRepository extends JpaRepository<StorageLocation, Long> {
    Optional<StorageLocation> findByQrToken(UUID qrToken);
    boolean existsByCode(String code);
}

