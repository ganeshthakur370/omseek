package com.omseek.profile;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface profilesectionrepository extends JpaRepository<profilesection, UUID> {
    List<profilesection> findByUserIdOrderByDisplayOrderAsc(UUID userId);

    List<profilesection> findByUserIdAndSectionType(UUID userId, String sectionType);

    @Query("SELECT p FROM profilesection p WHERE p.userId = :userId AND p.visibility = 'PUBLIC' ORDER BY p.displayOrder")
    List<profilesection> findPublicByUserId(@Param("userId") UUID userId);

    @Query("SELECT p FROM profilesection p WHERE p.userId = :userId AND p.visibility IN ('PUBLIC', 'CONNECTIONS') ORDER BY p.displayOrder")
    List<profilesection> findForConnections(@Param("userId") UUID userId);

    long countByUserId(UUID userId);
}