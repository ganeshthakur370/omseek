package com.omseek.block;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface blockrepository extends JpaRepository<block, UUID> {
    List<block> findByBlockerId(UUID blockerId);

    List<block> findByBlockedId(UUID blockedId);

    boolean existsByBlockerIdAndBlockedId(UUID blockerId, UUID blockedId);

    Optional<block> findByBlockerIdAndBlockedId(UUID blockerId, UUID blockedId);
}