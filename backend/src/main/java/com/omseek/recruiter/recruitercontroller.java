package com.omseek.recruiter;

import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.UUID;

@RestController
@RequestMapping("/recruiter")
public class recruitercontroller {

    private final recruiterservice recruiterService;

    public recruitercontroller(recruiterservice recruiterService) {
        this.recruiterService = recruiterService;
    }

    @GetMapping("/profile")
    public ResponseEntity<apiresponse<recruiterdto>> getMyProfile(@AuthenticationPrincipal UUID userId) {
        var response = recruiterService.getProfile(userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PostMapping("/profile")
    public ResponseEntity<apiresponse<recruiterdto>> createOrUpdateProfile(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody createdto request,
            HttpServletRequest httpRequest) {
        var response = recruiterService.createOrUpdateProfile(userId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PatchMapping("/profile/verification")
    public ResponseEntity<apiresponse<recruiterdto>> setVerification(
            @AuthenticationPrincipal UUID userId,
            @RequestParam UUID recruiterUserId,
            @RequestParam boolean verified,
            HttpServletRequest httpRequest) {
        var response = recruiterService.setVerification(userId, recruiterUserId, verified, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 403).body(response);
    }

    @GetMapping("/public/{userId}")
    public ResponseEntity<apiresponse<recruiterdto>> getPublicProfile(@PathVariable UUID userId) {
        var response = recruiterService.getPublicProfile(userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    public record recruiterdto(
            UUID id,
            UUID userId,
            UUID companyId,
            String designation,
            String department,
            String skills,
            String experience,
            String portfolioUrl,
            String linkedinUrl,
            boolean verified,
            String createdAt
    ) {}

    public record createdto(
            UUID companyId,
            String designation,
            String department,
            String skills,
            String experience,
            String portfolioUrl,
            String linkedinUrl
    ) {}
}
