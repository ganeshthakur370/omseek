package com.omseek.storage;

import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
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

@RestController
@RequestMapping("/storage")
public class storagecontroller {

    private final storageservice storageService;

    public storagecontroller(storageservice storageService) {
        this.storageService = storageService;
    }

    @PostMapping("/upload")
    public ResponseEntity<apiresponse<storageservice.uploadresponse>> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String folder,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = storageService.uploadFile(file, folder, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : (response.message() != null && response.message().contains("not configured") ? 503 : 400)).body(response);
    }

    @GetMapping("/{fileId}")
    public ResponseEntity<apiresponse<storageservice.fileresponse>> getFile(@PathVariable UUID fileId,
                                                              @AuthenticationPrincipal UUID userId) {
        var response = storageService.getFile(fileId, userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @DeleteMapping("/{fileId}")
    public ResponseEntity<apiresponse<Void>> deleteFile(@PathVariable UUID fileId,
                                                         @AuthenticationPrincipal UUID userId,
                                                         HttpServletRequest httpRequest) {
        var response = storageService.deleteFile(fileId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

}
