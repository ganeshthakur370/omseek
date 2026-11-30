package com.omseek.job;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface applicationstatushistoryrepository extends JpaRepository<applicationstatushistory, UUID> {
    List<applicationstatushistory> findByApplicationIdOrderByCreatedAtAsc(UUID applicationId);
}