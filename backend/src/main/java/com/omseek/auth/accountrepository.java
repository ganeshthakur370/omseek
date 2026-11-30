package com.omseek.auth;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface accountrepository extends JpaRepository<account, UUID> {

    Optional<account> findByEmail(String email);

    Optional<account> findByProfileSlug(String profileSlug);

    boolean existsByEmail(String email);

    boolean existsByProfileSlug(String profileSlug);

    @Query("""
        SELECT a
        FROM account a
        WHERE a.deletedAt IS NULL
        AND a.email = :email
        """)
    Optional<account> findActiveByEmail(@Param("email") String email);

    @Query("""
        SELECT a
        FROM account a
        WHERE a.deletedAt IS NULL
        AND a.profileSlug = :slug
        """)
    Optional<account> findActiveByProfileSlug(@Param("slug") String slug);

    List<account> findByDeletedAtIsNull();

    @Query("""
        SELECT a
        FROM account a
        WHERE a.deletedAt IS NULL
        AND a.id IN :ids
        """)
    Page<account> findByIdInAndDeletedAtIsNull(
        @Param("ids") Set<UUID> ids,
        Pageable pageable
    );

    Page<account> findAllByDeletedAtIsNull(Pageable pageable);

    List<account> findByStatus(String status);

    @Query(
        value = """
            SELECT u.*
            FROM users u
            WHERE u.deleted_at IS NULL
            AND (
                to_tsvector(
                    'english',
                    COALESCE(u.full_name, '') || ' ' ||
                    COALESCE(u.headline, '') || ' ' ||
                    COALESCE(u.about, '')
                ) @@ plainto_tsquery('english', :query)
                OR similarity(
                    COALESCE(u.full_name, ''),
                    :query
                ) > 0.3
            )
            """,
        countQuery = """
            SELECT COUNT(*)
            FROM users u
            WHERE u.deleted_at IS NULL
            AND (
                to_tsvector(
                    'english',
                    COALESCE(u.full_name, '') || ' ' ||
                    COALESCE(u.headline, '') || ' ' ||
                    COALESCE(u.about, '')
                ) @@ plainto_tsquery('english', :query)
                OR similarity(
                    COALESCE(u.full_name, ''),
                    :query
                ) > 0.3
            )
            """,
        nativeQuery = true
    )
    Page<account> searchUsers(
        @Param("query") String query,
        Pageable pageable
    );
}