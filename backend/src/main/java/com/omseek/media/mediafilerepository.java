package com.omseek.media;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface mediafilerepository extends JpaRepository<mediafile, UUID> {
    Optional<mediafile> findByStoredFilename(String storedFilename);

    List<mediafile> findByUploadedBy(UUID uploadedBy);

    List<mediafile> findByRelatedEntityTypeAndRelatedEntityId(String type, UUID id);

    List<mediafile> findByFileCategoryAndDeletedAtIsNull(String category);

    @Query("SELECT m FROM mediafile m WHERE m.deletedAt IS NULL AND m.fileCategory = 'PUBLIC'")
    List<mediafile> findPublicFiles();

    @Query("SELECT m FROM mediafile m WHERE m.deletedAt IS NOT NULL AND m.deletedAt < :cutoff")
    List<mediafile> findDeletedBefore(@Param("cutoff") java.time.Instant cutoff);

    @Query("SELECT m FROM mediafile m WHERE m.deletedAt IS NULL AND m.processed = false")
    List<mediafile> findUnprocessed();

    long countByUploadedBy(UUID uploadedBy);
}