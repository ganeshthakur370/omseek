package com.omseek.interview;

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
@RequestMapping("/interviews")
public class interviewcontroller {

    private final interviewservice interviewService;

    public interviewcontroller(interviewservice interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping
    public ResponseEntity<apiresponse<java.util.List<interviewresponse>>> listInterviews(@AuthenticationPrincipal UUID userId,
                                                                          @RequestParam(required = false) String status) {
        var response = interviewService.listInterviews(userId, status);
        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<apiresponse<interviewdto>> scheduleInterview(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody createscheduledinterviewdto request,
            HttpServletRequest httpRequest) {
        var response = interviewService.scheduleInterview(userId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @GetMapping("/{interviewId}")
    public ResponseEntity<apiresponse<interviewdto>> getInterview(@PathVariable UUID interviewId,
                                                                   @AuthenticationPrincipal UUID userId) {
        var response = interviewService.getInterview(interviewId, userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PutMapping("/{interviewId}/status")
    public ResponseEntity<apiresponse<interviewdto>> updateStatus(@PathVariable UUID interviewId,
                                                                   @Valid @RequestBody updatestatusdto request,
                                                                   @AuthenticationPrincipal UUID userId,
                                                                   HttpServletRequest httpRequest) {
        var response = interviewService.updateStatus(interviewId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    public record interviewresponse(
            UUID id,
            String title,
            String status,
            String scheduledAt,
            String interviewerId,
            String candidateId
    ) {}

    public record interviewdto(
            UUID id,
            String title,
            String description,
            String status,
            String scheduledAt,
            String interviewerId,
            String candidateId,
            String jobId
    ) {}

    public record createscheduledinterviewdto(
            String title,
            String description,
            String scheduledAt,
            String interviewerId,
            String candidateId,
            String jobId
    ) {}

    public record updatestatusdto(
            String status
    ) {}
}
