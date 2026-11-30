package com.omseek.post;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface postmentionrepository extends JpaRepository<postmention, UUID> {
    List<postmention> findByPostId(UUID postId);

    @Modifying
    @Query("DELETE FROM postmention m WHERE m.postId = :postId")
    void deleteByPostId(@Param("postId") UUID postId);
}