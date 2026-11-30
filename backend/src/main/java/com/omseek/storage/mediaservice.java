package com.omseek.storage;

import com.omseek.common.apiresponse;
import com.omseek.media.mediafile;
import com.omseek.media.mediafilerepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class mediaservice {
    private final mediafilerepository mediaFileRepository;
    private final com.omseek.media.mediaservice localMediaService;

    public mediaservice(mediafilerepository mediaFileRepository, com.omseek.media.mediaservice localMediaService) {
        this.mediaFileRepository = mediaFileRepository;
        this.localMediaService = localMediaService;
    }

    public apiresponse<mediafilerecord> registerMediaFile(UUID uploadedBy, String originalFilename,
                                                          String storedFilename, String filePath,
                                                          Long fileSize, String mimeType, String fileCategory) {
        return apiresponse.error("Manual media registration is disabled. Upload files through /user/files.");
    }

    public apiresponse<List<mediafilerecord>> getMyMediaFiles(UUID userId) {
        var files = mediaFileRepository.findByUploadedBy(userId);
        return apiresponse.ok(files.stream().filter(file -> file.getDeletedAt() == null)
                .map(this::toRecord).collect(Collectors.toList()));
    }

    public apiresponse<mediafilerecord> getMediaFile(UUID fileId, UUID userId) {
        var access = localMediaService.getFile(fileId, userId, null);
        if (!access.success()) return apiresponse.error(access.message());
        var file = mediaFileRepository.findById(fileId).orElse(null);
        if (file == null) return apiresponse.error("Media file not found");
        return apiresponse.ok(toRecord(file));
    }

    @Transactional
    public apiresponse<Void> markProcessed(UUID fileId, UUID userId) {
        var file = mediaFileRepository.findById(fileId).orElse(null);
        if (file == null || file.getDeletedAt() != null) return apiresponse.error("Media file not found");
        if (userId == null || !userId.equals(file.getUploadedBy())) return apiresponse.error("Access denied");
        file.setProcessed(true);
        mediaFileRepository.save(file);
        return apiresponse.ok(null, "Marked processed");
    }

    private mediafilerecord toRecord(mediafile file) {
        return new mediafilerecord(file.getId(), file.getOriginalFilename(), file.getStoredFilename(),
                file.getFilePath(), file.getFileSize(), file.getMimeType(), file.getFileCategory(),
                file.getWidth(), file.getHeight(), file.getDurationSeconds(), file.getUploadedBy(),
                file.getRelatedEntityType(), file.getRelatedEntityId(), file.isProcessed(), file.getThumbPath(),
                file.getCreatedAt(), file.getUpdatedAt());
    }

    public record mediafilerecord(UUID id, String originalFilename, String storedFilename, String filePath,
                                  Long fileSize, String mimeType, String fileCategory, Integer width,
                                  Integer height, Integer durationSeconds, UUID uploadedBy,
                                  String relatedEntityType, UUID relatedEntityId, boolean processed,
                                  String thumbPath, java.time.Instant createdAt, java.time.Instant updatedAt) { }
}
