package com.omseek.job;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface interviewrepository extends JpaRepository<interview, UUID> {
    List<interview> findByApplicationId(UUID applicationId);

    List<interview> findByInterviewerId(UUID interviewerId);

    @Query("SELECT i FROM interview i WHERE i.interviewerId = :userId OR i.applicationId IN " +
            "(SELECT a.id FROM jobapplication a WHERE a.candidateId = :userId)")
    List<interview> findByInterviewerIdOrCandidateId(@Param("userId") UUID userId);

    @Query("SELECT i FROM interview i WHERE i.interviewerId = :interviewerId AND i.status = 'SCHEDULED' AND i.scheduledAt > CURRENT_TIMESTAMP")
    List<interview> findUpcomingByInterviewer(@Param("interviewerId") UUID interviewerId);

    Optional<interview> findByIdAndApplicationId(UUID id, UUID applicationId);
}