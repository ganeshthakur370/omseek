package com.omseek.analytics;

import com.omseek.common.apiresponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.UUID;

@RestController
@RequestMapping("/user")
public class analyticscontroller {

    private final analyticsservice analyticsService;

    public analyticscontroller(analyticsservice analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/dashboard/candidate")
    public ResponseEntity<apiresponse<analyticsservice.candidatedashboardresponse>> getCandidateDashboard(
            @AuthenticationPrincipal UUID userId) {
        var response = analyticsService.getCandidateDashboard(userId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/dashboard/recruiter")
    public ResponseEntity<apiresponse<analyticsservice.recruiterdashboardresponse>> getRecruiterDashboard(
            @AuthenticationPrincipal UUID userId,
            @RequestParam UUID companyId) {
        var response = analyticsService.getRecruiterDashboard(userId, companyId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/dashboard/company")
    public ResponseEntity<apiresponse<analyticsservice.companydashboardresponse>> getCompanyDashboard(
            @AuthenticationPrincipal UUID userId,
            @RequestParam UUID companyId) {
        var response = analyticsService.getCompanyDashboard(userId, companyId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/analytics/profile/views")
    public ResponseEntity<apiresponse<analyticsservice.profilesviewanalyticsresponse>> getProfileViews(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "30d") String period) {
        var response = analyticsService.getProfileViewAnalytics(userId, period);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/analytics/posts/{postId}")
    public ResponseEntity<apiresponse<analyticsservice.postanalyticsresponse>> getPostAnalytics(
            @PathVariable UUID postId,
            @AuthenticationPrincipal UUID userId) {
        var response = analyticsService.getPostAnalytics(postId, userId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/analytics/jobs/{jobId}")
    public ResponseEntity<apiresponse<analyticsservice.jobanalyticsresponse>> getJobAnalytics(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal UUID userId) {
        var response = analyticsService.getJobAnalytics(jobId, userId);
        return ResponseEntity.ok(response);
    }
}