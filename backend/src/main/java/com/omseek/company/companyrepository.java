package com.omseek.company;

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
public interface companyrepository extends JpaRepository<company, UUID> {

    Optional<company> findByOfficialEmail(String email);

    List<company> findByStatus(String status);

    @Query("""
        SELECT c
        FROM company c
        WHERE c.deletedAt IS NULL
        AND c.status = 'VERIFIED'
        """)
    List<company> findVerifiedCompanies();

    @Query("""
        SELECT c
        FROM company c
        WHERE c.deletedAt IS NULL
        AND LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%'))
        """)
    List<company> searchByName(@Param("query") String query);

    @Query("""
        SELECT c
        FROM company c
        WHERE c.deletedAt IS NULL
        AND c.status = 'VERIFIED'
        AND LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%'))
        """)
    List<company> searchVerifiedByName(@Param("query") String query);

    @Query(
        value = """
            SELECT c.*
            FROM companies c
            WHERE c.deleted_at IS NULL
            AND (
                to_tsvector(
                    'english',
                    COALESCE(c.name, '') || ' ' ||
                    COALESCE(c.industry, '') || ' ' ||
                    COALESCE(c.description, '')
                ) @@ plainto_tsquery('english', :query)
                OR similarity(
                    COALESCE(c.name, ''),
                    :query
                ) > 0.3
            )
            """,
        countQuery = """
            SELECT COUNT(*)
            FROM companies c
            WHERE c.deleted_at IS NULL
            AND (
                to_tsvector(
                    'english',
                    COALESCE(c.name, '') || ' ' ||
                    COALESCE(c.industry, '') || ' ' ||
                    COALESCE(c.description, '')
                ) @@ plainto_tsquery('english', :query)
                OR similarity(
                    COALESCE(c.name, ''),
                    :query
                ) > 0.3
            )
            """,
        nativeQuery = true
    )
    Page<company> searchCompanies(
        @Param("query") String query,
        Pageable pageable
    );

    Page<company> findAllByDeletedAtIsNull(Pageable pageable);

    long countByStatus(String status);
}