package com.omseek.application;

import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.UUID;

@RestController
@RequestMapping("/applications")
public class applicationcontroller {

    private final applicationservice applicationService;

    public applicationcontroller(applicationservice applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping
    public ResponseEntity<apiresponse<java.util.List<applicationresponse>>> listApplications(@AuthenticationPrincipal UUID userId,
                                                                                              @RequestParam(required = false) String status) {
        var response = applicationService.listApplications(userId, status);
        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<apiresponse<applicationdto>> applyToJob(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody applicationservice.createapplicationdto request,
            HttpServletRequest httpRequest) {
        apiresponse<applicationdto> response = applicationService.applyToJob(userId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @GetMapping("/{applicationId}")
    public ResponseEntity<apiresponse<applicationdto>> getApplication(@PathVariable UUID applicationId,
                                                                       @AuthenticationPrincipal UUID userId) {
        var response = applicationService.getApplication(applicationId, userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PutMapping("/{applicationId}/status")
    public ResponseEntity<apiresponse<applicationdto>> updateStatus(@PathVariable UUID applicationId,
                                                                     @Valid @RequestBody updatestatusdto request,
                                                                     @AuthenticationPrincipal UUID userId,
                                                                     HttpServletRequest httpRequest) {
        apiresponse<applicationdto> response = applicationService.updateStatus(applicationId, request.status(), userId);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

}

record applicationresponse(
        UUID id,
        UUID jobId,
        UUID candidateId,
        String status,
        String appliedAt
) {}

record applicationdto(
        UUID id,
        UUID jobId,
        UUID candidateId,
        String coverLetter,
        String resumeUrl,
        String status,
        String appliedAt
) {}

record createapplicationdto(
        UUID jobId,
        String coverLetter,
        String resumeUrl
) {}

record updatestatusdto(
        String status
) {}
