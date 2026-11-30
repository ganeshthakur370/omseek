package com.omseek.admin;

import com.omseek.common.apiresponse;
import com.omseek.analytics.analyticsservice;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.UUID;

@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/admin")
public class admincontroller {

    private final adminservice adminService;
    private final analyticsservice analyticsService;

    public admincontroller(adminservice adminService, analyticsservice analyticsService) {
        this.adminService = adminService;
        this.analyticsService = analyticsService;
    }

    @GetMapping("/stats")
    public ResponseEntity<apiresponse<analyticsservice.admindashboardresponse>> getStats() {
        return ResponseEntity.ok(analyticsService.getAdminDashboard());
    }

    @GetMapping("/users")
    public ResponseEntity<apiresponse<adminservice.userlistresponse>> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status) {
        var response = adminService.listUsers(page, Math.min(size, 50), role, status);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<apiresponse<adminservice.usersummary>> getUser(
            @PathVariable UUID userId) {
        var response = adminService.getUser(userId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/users/{userId}/suspend")
    public ResponseEntity<apiresponse<Void>> suspendUser(
            @PathVariable UUID userId,
            @RequestParam String reason,
            @AuthenticationPrincipal UUID adminId,
            HttpServletRequest httpRequest) {
        var response = adminService.suspendUser(userId, reason, adminId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/users/{userId}/unsuspend")
    public ResponseEntity<apiresponse<Void>> unsuspendUser(
            @PathVariable UUID userId,
            @AuthenticationPrincipal UUID adminId,
            HttpServletRequest httpRequest) {
        var response = adminService.unsuspendUser(userId, adminId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/users/{userId}/block")
    public ResponseEntity<apiresponse<Void>> blockUser(
            @PathVariable UUID userId,
            @AuthenticationPrincipal UUID adminId,
            HttpServletRequest httpRequest) {
        var response = adminService.blockUser(userId, adminId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/users/{userId}/unblock")
    public ResponseEntity<apiresponse<Void>> unblockUser(
            @PathVariable UUID userId,
            @AuthenticationPrincipal UUID adminId,
            HttpServletRequest httpRequest) {
        var response = adminService.unblockUser(userId, adminId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/posts/reports")
    public ResponseEntity<apiresponse<adminservice.postlistresponse>> listReportedPosts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        var response = adminService.listReportedPosts(page, Math.min(size, 50), status);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/posts/reports/{reportId}/review")
    public ResponseEntity<apiresponse<Void>> reviewPostReport(
            @PathVariable UUID reportId,
            @RequestParam String action,
            @AuthenticationPrincipal UUID adminId,
            HttpServletRequest httpRequest) {
        var response = adminService.reviewPostReport(reportId, action, adminId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/companies")
    public ResponseEntity<apiresponse<adminservice.companylistresponse>> listCompaniesForReview(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        var response = adminService.listCompaniesForReview(page, Math.min(size, 50), status);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/companies/{companyId}/review")
    public ResponseEntity<apiresponse<adminservice.companyreviewresponse>> reviewCompany(
            @PathVariable UUID companyId,
            @RequestBody adminservice.companyreviewrequest request,
            @AuthenticationPrincipal UUID adminId,
            HttpServletRequest httpRequest) {
        var response = adminService.reviewCompany(companyId, request, adminId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }
}