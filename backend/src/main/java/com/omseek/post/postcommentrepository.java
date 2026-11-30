package com.omseek.post;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface postcommentrepository extends JpaRepository<postcomment, UUID> {
    Page<postcomment> findByPostIdAndParentCommentIdIsNullAndDeletedFalse(UUID postId, Pageable pageable);

    List<postcomment> findByParentCommentId(UUID parentCommentId);

    long countByPostIdAndDeletedFalse(UUID postId);
}