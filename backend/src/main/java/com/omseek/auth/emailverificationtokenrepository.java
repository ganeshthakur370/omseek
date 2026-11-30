package com.omseek.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface emailverificationtokenrepository extends JpaRepository<emailverificationtoken, UUID> {
    Optional<emailverificationtoken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("UPDATE emailverificationtoken t SET t.used = true WHERE t.id = :id")
    void markUsed(@Param("id") UUID id);

    void deleteByUserIdAndUsedTrue(UUID userId);
}