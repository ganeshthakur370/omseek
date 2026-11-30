package com.omseek.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface conversationparticipantrepository extends JpaRepository<conversationparticipant, UUID> {
    List<conversationparticipant> findByConversationId(UUID conversationId);

    Optional<conversationparticipant> findByConversationIdAndUserId(UUID conversationId, UUID userId);

    List<conversationparticipant> findByUserId(UUID userId);

    @Query("SELECT p FROM conversationparticipant p WHERE p.conversationId = :conversationId AND p.leftAt IS NULL")
    List<conversationparticipant> findActiveByConversationId(@Param("conversationId") UUID conversationId);
}