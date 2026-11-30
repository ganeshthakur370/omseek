package com.omseek.post;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface posthashtagrepository extends JpaRepository<posthashtag, PostHashtagId> {
    List<posthashtag> findByPostId(UUID postId);

    void deleteByPostId(UUID postId);
}