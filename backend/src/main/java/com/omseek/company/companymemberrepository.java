package com.omseek.company;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface companymemberrepository extends JpaRepository<companymember, UUID> {
    List<companymember> findByCompanyId(UUID companyId);

    List<companymember> findByUserId(UUID userId);

    Optional<companymember> findByCompanyIdAndUserId(UUID companyId, UUID userId);

    @Query("SELECT m FROM companymember m WHERE m.companyId = :companyId AND m.status = 'ACTIVE'")
    List<companymember> findActiveByCompanyId(@Param("companyId") UUID companyId);

    @Query("SELECT m FROM companymember m WHERE m.companyId = :companyId AND m.status = 'PENDING'")
    List<companymember> findPendingByCompanyId(@Param("companyId") UUID companyId);

    @Query("SELECT m FROM companymember m WHERE m.userId = :userId AND m.status = 'ACTIVE'")
    List<companymember> findActiveByUserId(@Param("userId") UUID userId);

    boolean existsByCompanyIdAndUserId(UUID companyId, UUID userId);
}