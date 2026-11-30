package com.omseek.post;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

@Repository
public interface postsaverepository extends JpaRepository<postsave, UUID> {
    Optional<postsave> findByPostIdAndUserId(UUID postId, UUID userId);

    List<postsave> findByUserId(UUID userId);

    long countByPostId(UUID postId);

    boolean existsByPostIdAndUserId(UUID postId, UUID userId);
}