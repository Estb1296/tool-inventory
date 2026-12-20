package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.ToolTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ToolTransactionRepository extends JpaRepository<ToolTransaction, Long> {
    boolean existsByEventId(UUID eventId);

    Optional<ToolTransaction> findByEventId(UUID eventId);
}