package com.omseek.post;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface postreportrepository extends JpaRepository<postreport, UUID> {
    List<postreport> findByStatus(String status);

    Page<postreport> findAll(Pageable pageable);

    Page<postreport> findByStatus(String status, Pageable pageable);
}