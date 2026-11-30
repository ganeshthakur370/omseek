package com.omseek.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface userrolerepository extends JpaRepository<userrole, UUID> {
    List<userrole> findByUserId(UUID userId);

    @Query("SELECT r.role FROM userrole r WHERE r.userId = :userId")
    List<String> findRolesByUserId(@Param("userId") UUID userId);

    boolean existsByUserIdAndRole(UUID userId, String role);

    void deleteByUserId(UUID userId);

    Optional<userrole> findByRole(String role);
}