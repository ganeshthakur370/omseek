package com.omseek.candidate;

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
import java.util.UUID;

@RestController
@RequestMapping("/candidate")
public class candidatecontroller {

    private final candidateservice candidateService;

    public candidatecontroller(candidateservice candidateService) {
        this.candidateService = candidateService;
    }

    @GetMapping("/profile")
    public ResponseEntity<apiresponse<candidateservice.candidatedto>> getMyProfile(@AuthenticationPrincipal UUID userId) {
        var response = candidateService.getProfile(userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PostMapping("/profile")
    public ResponseEntity<apiresponse<candidateservice.candidatedto>> createOrUpdateProfile(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody createdto request,
            HttpServletRequest httpRequest) {
        var response = candidateService.createOrUpdateProfile(userId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @GetMapping("/public/{userId}")
    public ResponseEntity<apiresponse<candidateservice.candidatedto>> getPublicProfile(@PathVariable UUID userId) {
        var response = candidateService.getPublicProfile(userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    public record createdto(
            String headline,
            String about,
            String location,
            String skills,
            String experience,
            String education,
            String portfolioUrl,
            String githubUrl,
            String linkedinUrl,
            String resumeUrl
    ) {}
}
