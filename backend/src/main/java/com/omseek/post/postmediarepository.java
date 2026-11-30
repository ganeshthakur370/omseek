package com.omseek.post;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface postmediarepository extends JpaRepository<postmedia, UUID> {
    List<postmedia> findByPostIdOrderByDisplayOrderAsc(UUID postId);
}