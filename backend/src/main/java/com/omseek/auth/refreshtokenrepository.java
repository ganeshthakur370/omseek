package com.omseek.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface refreshtokenrepository extends JpaRepository<refreshtoken, UUID> {
    Optional<refreshtoken> findByTokenHash(String tokenHash);

    List<refreshtoken> findByUserIdAndRevokedFalse(UUID userId);

    List<refreshtoken> findByFamilyId(UUID familyId);

    @Modifying
    @Query("UPDATE refreshtoken r SET r.revoked = true WHERE r.familyId = :familyId AND r.revoked = false")
    void revokeFamily(@Param("familyId") UUID familyId);

    @Modifying
    @Query("UPDATE refreshtoken r SET r.revoked = true, r.replacedByTokenId = :newTokenId WHERE r.id = :tokenId")
    void revokeAndReplace(@Param("tokenId") UUID tokenId, @Param("newTokenId") UUID newTokenId);

    @Modifying
    @Query("UPDATE refreshtoken r SET r.revoked = true WHERE r.userId = :userId")
    void revokeAllForUser(@Param("userId") UUID userId);

    long countByUserIdAndRevokedFalse(UUID userId);
}