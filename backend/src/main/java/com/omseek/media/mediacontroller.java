package com.omseek.media;

import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

@RestController("storageMediaController")
@RequestMapping("")
public class mediacontroller {

    private final mediaservice mediaService;

    public mediacontroller(mediaservice mediaService) {
        this.mediaService = mediaService;
    }

    @PostMapping(value = "/user/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<apiresponse<mediaservice.uploadresponse>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("category") String category,
            @RequestParam(value = "relatedEntityType", required = false) String relatedEntityType,
            @RequestParam(value = "relatedEntityId", required = false) UUID relatedEntityId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest request) {

        var response = mediaService.upload(file, category, relatedEntityType, relatedEntityId, userId, request);
        return ResponseEntity.status(response.success() ? 201 : errorStatus(response.message())).body(response);
    }

    @GetMapping("/user/files/{fileId}")
    public ResponseEntity<apiresponse<mediaservice.fileresponse>> getFile(
            @PathVariable UUID fileId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest request) {
        var response = mediaService.getFile(fileId, userId, request);
        return ResponseEntity.status(response.success() ? 200 : errorStatus(response.message())).body(response);
    }

    @PostMapping("/user/files/{fileId}/signed-url")
    public ResponseEntity<apiresponse<mediaservice.signedurlresponse>> createSignedUrl(
            @PathVariable UUID fileId,
            @RequestParam(value = "expiryMinutes", defaultValue = "10") int expiryMinutes,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest request) {
        var response = mediaService.createSignedUrl(fileId, userId, expiryMinutes, request);
        return ResponseEntity.status(response.success() ? 200 : errorStatus(response.message())).body(response);
    }

    @GetMapping("/files/download/{token}")
    public void downloadFile(
            @PathVariable String token,
            HttpServletRequest request,
            HttpServletResponse response) {
        var result = mediaService.downloadFile(token, request, response);
        if (!result.success() && !response.isCommitted()) response.setStatus(errorStatus(result.message()));
    }

    @DeleteMapping("/user/files/{fileId}")
    public ResponseEntity<apiresponse<Void>> deleteFile(
            @PathVariable UUID fileId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest request) {
        var result = mediaService.deleteFile(fileId, userId, request);
        return ResponseEntity.status(result.success() ? 200 : errorStatus(result.message())).body(result);
    }

    private int errorStatus(String message) {
        if (message == null) return 400;
        String normalized = message.toLowerCase(java.util.Locale.ROOT);
        if (normalized.contains("not configured")) return 503;
        if (normalized.contains("not found") || normalized.contains("unknown") || normalized.contains("expired")) return 404;
        if (normalized.contains("permission") || normalized.contains("not authorized") || normalized.contains("blocked")) return 403;
        if (normalized.contains("authentication")) return 401;
        if (normalized.contains("disk space") || normalized.contains("storage is full")) return 507;
        return 400;
    }
}
