package com.omseek.post;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface hashtagrepository extends JpaRepository<hashtag, UUID> {
    Optional<hashtag> findByTag(String tag);

    List<hashtag> findTop20ByOrderByUsageCountDesc();
}