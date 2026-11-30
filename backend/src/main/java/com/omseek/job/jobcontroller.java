package com.omseek.job;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("")
public class jobcontroller {

    private final jobservice jobService;

    public jobcontroller(jobservice jobService) {
        this.jobService = jobService;
    }

    @GetMapping("/public/jobs")
    public ResponseEntity<apiresponse<jobservice.joblistresponse>> searchJobs(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String workMode,
            @RequestParam(required = false) String employmentType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        var request = new jobservice.jobsearchrequest(q, location, workMode, employmentType, page, Math.min(size, 50));
        var response = jobService.searchJobs(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/public/jobs/{jobId}")
    public ResponseEntity<apiresponse<jobservice.jobresponse>> getJob(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal UUID userId) {
        var response = jobService.getJob(jobId, userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PostMapping("/user/jobs")
    public ResponseEntity<apiresponse<jobservice.jobresponse>> createJob(
            @Valid @RequestBody jobservice.jobcreaterequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = jobService.createJob(request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PatchMapping("/user/jobs/{jobId}")
    public ResponseEntity<apiresponse<jobservice.jobresponse>> updateJob(
            @PathVariable UUID jobId,
            @Valid @RequestBody jobservice.jobupdaterequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = jobService.updateJob(jobId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/user/jobs/{jobId}")
    public ResponseEntity<apiresponse<Void>> deleteJob(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = jobService.deleteJob(jobId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/user/jobs/me")
    public ResponseEntity<apiresponse<jobservice.joblistresponse>> getMyJobs(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = jobService.getMyJobs(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/user/companies/{companyId}/jobs")
    public ResponseEntity<apiresponse<jobservice.joblistresponse>> getCompanyJobs(
            @PathVariable UUID companyId,
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = jobService.getCompanyJobs(companyId, userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/user/jobs/{jobId}/apply")
    public ResponseEntity<apiresponse<jobservice.applicationresponse>> applyToJob(
            @PathVariable UUID jobId,
            @Valid @RequestBody jobservice.applicationrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = jobService.applyToJob(jobId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @GetMapping("/user/applications")
    public ResponseEntity<apiresponse<jobservice.applicationlistresponse>> getMyApplications(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = jobService.getMyApplications(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/user/jobs/{jobId}/applications")
    public ResponseEntity<apiresponse<jobservice.applicationlistresponse>> getJobApplications(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = jobService.getJobApplications(jobId, userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/user/applications/{applicationId}/status")
    public ResponseEntity<apiresponse<jobservice.applicationresponse>> updateApplicationStatus(
            @PathVariable UUID applicationId,
            @Valid @RequestBody jobservice.applicationstatusrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = jobService.updateApplicationStatus(applicationId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/user/applications/{applicationId}/withdraw")
    public ResponseEntity<apiresponse<Void>> withdrawApplication(
            @PathVariable UUID applicationId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = jobService.withdrawApplication(applicationId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/user/applications/{applicationId}/interviews")
    public ResponseEntity<apiresponse<jobservice.interviewresponse>> scheduleInterview(
            @PathVariable UUID applicationId,
            @Valid @RequestBody jobservice.interviewrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = jobService.scheduleInterview(applicationId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @GetMapping("/user/applications/{applicationId}/interviews")
    public ResponseEntity<apiresponse<List<jobservice.interviewresponse>>> getInterviews(
            @PathVariable UUID applicationId,
            @AuthenticationPrincipal UUID userId) {
        var response = jobService.getInterviews(applicationId, userId);
        return ResponseEntity.ok(response);
    }
}