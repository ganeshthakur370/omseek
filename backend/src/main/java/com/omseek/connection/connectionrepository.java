package com.omseek.connection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface connectionrepository extends JpaRepository<connection, UUID> {
    Optional<connection> findByRequesterIdAndAddresseeId(UUID requesterId, UUID addresseeId);

    Optional<connection> findByRequesterIdAndAddresseeIdAndStatus(UUID requesterId, UUID addresseeId, String status);

    List<connection> findByRequesterIdAndStatus(UUID requesterId, String status);

    List<connection> findByAddresseeIdAndStatus(UUID addresseeId, String status);

    @Query("SELECT c FROM connection c WHERE (c.requesterId = :userId OR c.addresseeId = :userId) AND c.status = :status")
    List<connection> findByRequesterIdOrAddresseeIdAndStatus(@Param("userId") UUID userId, @Param("status") String status);

    long countByRequesterIdAndStatus(UUID requesterId, String status);

    long countByAddresseeIdAndStatus(UUID addresseeId, String status);
}