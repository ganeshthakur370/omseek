package com.omseek.storage;

import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("")
public class mediacontroller {

    private final mediaservice mediaService;

    public mediacontroller(mediaservice mediaService) {
        this.mediaService = mediaService;
    }

    @PostMapping("/user/media/register")
    public ResponseEntity<apiresponse<mediaservice.mediafilerecord>> registerMediaFile(
            @Valid @RequestBody mediaservice.mediafilerecord request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = mediaService.registerMediaFile(
                userId, request.originalFilename(), request.storedFilename(), request.filePath(),
                request.fileSize(), request.mimeType(), request.fileCategory()
        );
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @GetMapping("/user/media/me")
    public ResponseEntity<apiresponse<List<mediaservice.mediafilerecord>>> getMyMediaFiles(
            @AuthenticationPrincipal UUID userId) {
        var response = mediaService.getMyMediaFiles(userId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/public/media/{fileId}")
    public ResponseEntity<apiresponse<mediaservice.mediafilerecord>> getMediaFile(
            @PathVariable UUID fileId,
            @AuthenticationPrincipal UUID userId) {
        var response = mediaService.getMediaFile(fileId, userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PostMapping("/user/media/{fileId}/process")
    public ResponseEntity<apiresponse<Void>> markProcessed(
            @PathVariable UUID fileId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = mediaService.markProcessed(fileId, userId);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }
}
