package com.omseek.post;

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
public interface postrepository extends JpaRepository<post, UUID> {

    Page<post> findByAuthorIdAndDeletedFalse(UUID authorId, Pageable pageable);

    Page<post> findByCompanyIdAndDeletedFalse(UUID companyId, Pageable pageable);

    @Query("""
        SELECT p
        FROM post p
        WHERE p.deleted = false
        AND p.visibility = 'PUBLIC'
        AND p.companyId = :companyId
        ORDER BY p.createdAt DESC
        """)
    Page<post> findPublicCompanyPosts(@Param("companyId") UUID companyId, Pageable pageable);

    @Query("""
        SELECT p
        FROM post p
        WHERE p.deleted = false
        AND p.visibility = 'PUBLIC'
        ORDER BY p.createdAt DESC
        """)
    Page<post> findPublicPosts(Pageable pageable);

    @Query("""
        SELECT p
        FROM post p
        WHERE p.deleted = false
        AND p.authorId IN :authorIds
        AND p.visibility IN ('PUBLIC', 'CONNECTIONS')
        ORDER BY p.createdAt DESC
        """)
    Page<post> findFeedPosts(
        @Param("authorIds") List<UUID> authorIds,
        Pageable pageable
    );

    @Query(
        value = """
            SELECT p.*
            FROM posts p
            WHERE p.is_deleted = false
            AND (
                to_tsvector(
                    'english',
                    COALESCE(p.content, '')
                ) @@ plainto_tsquery('english', :query)
                OR similarity(
                    COALESCE(p.content, ''),
                    :query
                ) > 0.3
            )
            """,
        countQuery = """
            SELECT COUNT(*)
            FROM posts p
            WHERE p.is_deleted = false
            AND (
                to_tsvector(
                    'english',
                    COALESCE(p.content, '')
                ) @@ plainto_tsquery('english', :query)
                OR similarity(
                    COALESCE(p.content, ''),
                    :query
                ) > 0.3
            )
            """,
        nativeQuery = true
    )
    Page<post> searchPosts(
        @Param("query") String query,
        Pageable pageable
    );

    @Query("""
        SELECT h
        FROM hashtag h
        WHERE h.tag LIKE CONCAT('%', :query, '%')
        ORDER BY h.usageCount DESC
        """)
    List<hashtag> findHashtags(@Param("query") String query);

    Optional<post> findByIdAndDeletedFalse(UUID id);

    long countByAuthorIdAndDeletedFalse(UUID authorId);

    @Query("""
        SELECT COUNT(p)
        FROM post p
        WHERE p.deleted = false
        AND p.visibility = 'PUBLIC'
        """)
    long countPublicPosts();
}