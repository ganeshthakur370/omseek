package com.omseek.ai;

import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.UUID;

@RestController
@RequestMapping("/user")
public class aicontroller {

    private final aiservice aiService;

    public aicontroller(aiservice aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/ai/improve-headline")
    public ResponseEntity<apiresponse<aiservice.airesponse>> improveHeadline(
            @RequestBody aiservice.improveheadlinerequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = aiService.improveHeadline(request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 503).body(response);
    }

    @PostMapping("/ai/improve-about")
    public ResponseEntity<apiresponse<aiservice.airesponse>> improveAbout(
            @RequestBody aiservice.improveaboutrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = aiService.improveAbout(request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 503).body(response);
    }

    @PostMapping("/ai/suggest-jobs")
    public ResponseEntity<apiresponse<aiservice.airesponse>> suggestJobs(
            @RequestBody aiservice.suggestjobsrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = aiService.suggestJobs(request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 503).body(response);
    }

    @PostMapping("/ai/resume-feedback")
    public ResponseEntity<apiresponse<aiservice.airesponse>> resumeFeedback(
            @RequestBody aiservice.resumefeedbackrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = aiService.resumeFeedback(request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 503).body(response);
    }

    @PostMapping("/ai/draft-cover-letter")
    public ResponseEntity<apiresponse<aiservice.airesponse>> draftCoverLetter(
            @RequestBody aiservice.draftcoverletterrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = aiService.draftCoverLetter(request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 503).body(response);
    }
}