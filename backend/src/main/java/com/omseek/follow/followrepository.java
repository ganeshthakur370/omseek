package com.omseek.follow;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface followrepository extends JpaRepository<follow, UUID> {
    List<follow> findByFollowerId(UUID followerId);

    Optional<follow> findByFollowerIdAndFolloweeIdAndFolloweeType(UUID followerId, UUID followeeId, String followeeType);

    List<follow> findByFollowerIdAndFolloweeType(UUID followerId, String followeeType);

    List<follow> findByFolloweeIdAndFolloweeType(UUID followeeId, String followeeType);

    boolean existsByFollowerIdAndFolloweeIdAndFolloweeType(UUID followerId, UUID followeeId, String followeeType);

    @Query("SELECT f FROM follow f WHERE f.followerId = :followerId AND f.followeeId = :followeeId AND f.followeeType = 'USER'")
    Optional<follow> findUserFollow(@Param("followerId") UUID followerId, @Param("followeeId") UUID followeeId);

    long countByFollowerIdAndFolloweeType(UUID followerId, String followeeType);

    long countByFolloweeIdAndFolloweeType(UUID followeeId, String followeeType);
}