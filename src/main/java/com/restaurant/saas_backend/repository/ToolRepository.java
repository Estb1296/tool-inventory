package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.Tool;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ToolRepository extends JpaRepository<Tool, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Tool t WHERE t.qrToken = :qrToken")
    Optional<Tool> findByQrTokenForUpdate(@Param("qrToken") UUID qrToken);
    boolean existsByAssetTag(String assetTag);

    boolean existsByHomeLocationIdAndStatusNot(Long locationId, Tool.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Tool t WHERE t.id = :id")
    Optional<Tool> findByIdForUpdate(@Param("id") Long id);

    @Query("""
       SELECT t FROM Tool t JOIN FETCH t.homeLocation
       LEFT JOIN FETCH t.currentLocation LEFT JOIN FETCH t.currentHolder
       ORDER BY t.assetTag""")
    List<Tool> findAllWithDetails();

    @Query("""
       SELECT t FROM Tool t JOIN FETCH t.homeLocation
       LEFT JOIN FETCH t.currentLocation LEFT JOIN FETCH t.currentHolder
       WHERE t.status = :status ORDER BY t.assetTag""")
    List<Tool> findByStatusWithDetails(@Param("status") Tool.Status status);
}
