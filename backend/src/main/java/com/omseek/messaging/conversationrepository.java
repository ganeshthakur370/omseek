package com.omseek.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface conversationrepository extends JpaRepository<conversation, UUID> {
    @Query("SELECT c FROM conversation c WHERE EXISTS (SELECT p.id FROM conversationparticipant p WHERE p.conversationId = c.id AND p.userId = :userId AND p.leftAt IS NULL) ORDER BY c.updatedAt DESC")
    List<conversation> findByParticipantId(@Param("userId") UUID userId);

    @Query("SELECT c FROM conversation c WHERE c.id = :id AND EXISTS (SELECT p.id FROM conversationparticipant p WHERE p.conversationId = c.id AND p.userId = :userId AND p.leftAt IS NULL)")
    Optional<conversation> findByIdAndParticipantsUserId(@Param("id") UUID id, @Param("userId") UUID userId);
}