package com.omseek.post;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface postrepostrepository extends JpaRepository<postrepost, UUID> {
    Optional<postrepost> findByPostIdAndUserId(UUID postId, UUID userId);

    Optional<postrepost> findTopByPostIdOrderByCreatedAtDesc(UUID postId);

    long countByPostId(UUID postId);

    boolean existsByPostIdAndUserId(UUID postId, UUID userId);
}