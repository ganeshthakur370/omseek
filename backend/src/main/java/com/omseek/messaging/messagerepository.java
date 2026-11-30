package com.omseek.messaging;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface messagerepository extends JpaRepository<message, UUID> {
    Page<message> findByConversationIdAndDeletedFalseOrderByCreatedAtDesc(UUID conversationId, Pageable pageable);

    List<message> findByConversationIdAndDeletedFalseAndCreatedAtAfter(UUID conversationId, java.time.Instant after);

    Optional<message> findByIdAndConversationId(UUID id, UUID conversationId);

    long countByConversationIdAndDeletedFalse(UUID conversationId);

    long countByConversationIdAndDeletedFalseAndCreatedAtAfter(UUID conversationId, java.time.Instant after);
}