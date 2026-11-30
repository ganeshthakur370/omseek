package com.omseek.job;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface jobapplicationrepository extends JpaRepository<jobapplication, UUID> {
    Optional<jobapplication> findByJobIdAndCandidateId(UUID jobId, UUID candidateId);

    Optional<jobapplication> findByResumeFileId(UUID resumeFileId);

    Page<jobapplication> findByCandidateId(UUID candidateId, Pageable pageable);

    Page<jobapplication> findByJobId(UUID jobId, Pageable pageable);

    List<jobapplication> findByJobIdAndStatusIn(UUID jobId, List<String> statuses);

    @Query("SELECT a FROM jobapplication a WHERE a.candidateId = :candidateId AND a.status = 'APPLIED'")
    List<jobapplication> findActiveByCandidateId(@Param("candidateId") UUID candidateId);

    long countByCandidateId(UUID candidateId);

    long countByJobId(UUID jobId);
}