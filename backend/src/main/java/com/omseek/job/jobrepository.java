package com.omseek.job;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface jobrepository extends JpaRepository<job, UUID> {
    Page<job> findByCompanyIdAndDeletedAtIsNull(UUID companyId, Pageable pageable);

    Page<job> findByPostedByAndDeletedAtIsNull(UUID postedBy, Pageable pageable);

    @Query("SELECT j FROM job j WHERE j.deletedAt IS NULL AND j.active = true AND j.companyId IN (SELECT c.id FROM company c WHERE c.status = 'VERIFIED')")
    Page<job> findActiveVerifiedJobs(Pageable pageable);

    @Query("SELECT COUNT(j) FROM job j WHERE j.deletedAt IS NULL AND j.active = true AND j.companyId IN (SELECT c.id FROM company c WHERE c.status = 'VERIFIED')")
    long countActiveVerifiedJobs();

    @Query("SELECT j FROM job j WHERE j.deletedAt IS NULL AND j.active = true AND j.companyId IN (SELECT c.id FROM company c WHERE c.status = 'VERIFIED') AND (LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(j.description) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<job> searchJobs(@Param("query") String query, Pageable pageable);

    @Query("SELECT j FROM job j WHERE j.deletedAt IS NULL AND j.active = true AND j.companyId IN (SELECT c.id FROM company c WHERE c.status = 'VERIFIED') AND j.location LIKE LOWER(CONCAT('%', :location, '%'))")
    Page<job> findByLocation(@Param("location") String location, Pageable pageable);

    @Query("SELECT j FROM job j WHERE j.deletedAt IS NULL AND j.active = true AND j.companyId IN (SELECT c.id FROM company c WHERE c.status = 'VERIFIED') AND j.workMode = :workMode")
    Page<job> findByWorkMode(@Param("workMode") String workMode, Pageable pageable);

    @Query("SELECT j FROM job j WHERE j.deletedAt IS NULL AND j.active = true AND j.companyId IN (SELECT c.id FROM company c WHERE c.status = 'VERIFIED') AND j.employmentType = :employmentType")
    Page<job> findByEmploymentType(@Param("employmentType") String employmentType, Pageable pageable);

    Optional<job> findByIdAndDeletedAtIsNull(UUID id);

    long countByCompanyIdAndDeletedAtIsNull(UUID companyId);
}