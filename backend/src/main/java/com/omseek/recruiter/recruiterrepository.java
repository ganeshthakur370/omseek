package com.omseek.recruiter;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface recruiterrepository extends JpaRepository<recruiter, UUID> {
    Optional<recruiter> findByUserId(UUID userId);
}
