package com.omseek.storage;

import com.omseek.auth.accountrepository;
import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

@Service
public class storageservice {
    private final accountrepository accountRepository;
    private final com.omseek.media.mediaservice mediaService;

    public storageservice(accountrepository accountRepository, com.omseek.media.mediaservice mediaService) {
        this.accountRepository = accountRepository;
        this.mediaService = mediaService;
    }

    public apiresponse<uploadresponse> uploadFile(MultipartFile file, String folder, UUID userId, HttpServletRequest request) {
        if (userId == null || !accountRepository.existsById(userId)) return apiresponse.error("Account not found");
        var result = mediaService.upload(file, "PRIVATE", "STORAGE", null, userId, request);
        if (!result.success() || result.data() == null) return apiresponse.error(result.message());
        var data = result.data();
        return apiresponse.ok(new uploadresponse(data.id(), data.originalFilename(), data.id().toString(),
                data.url(), data.fileSize(), data.mimeType(), folder == null ? "private" : folder), result.message());
    }

    public apiresponse<fileresponse> getFile(UUID fileId, UUID userId) {
        var result = mediaService.getFile(fileId, userId, null);
        if (!result.success() || result.data() == null) return apiresponse.error(result.message());
        var data = result.data();
        return apiresponse.ok(new fileresponse(data.id(), data.originalFilename(), data.url(),
                data.fileSize(), data.mimeType(), null));
    }

    public apiresponse<Void> deleteFile(UUID fileId, UUID userId, HttpServletRequest request) {
        return mediaService.deleteFile(fileId, userId, request);
    }

    public record uploadresponse(UUID id, String originalFilename, String storedFilename, String url,
                                 Long fileSize, String mimeType, String folder) { }

    public record fileresponse(UUID id, String originalFilename, String url, Long fileSize,
                               String mimeType, String uploadedAt) { }
}
