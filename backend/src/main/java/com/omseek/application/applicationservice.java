package com.omseek.application;

import com.omseek.job.jobapplication;
import com.omseek.job.jobapplicationrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class applicationservice {

    private final jobapplicationrepository applicationRepository;
    private final auditservice auditService;

    public applicationservice(jobapplicationrepository applicationRepository,
                              auditservice auditService) {
        this.applicationRepository = applicationRepository;
        this.auditService = auditService;
    }

    public apiresponse<List<applicationresponse>> listApplications(UUID userId, String status) {
        if (userId == null) return apiresponse.error("Authentication required");
        List<jobapplication> applications = applicationRepository.findByCandidateId(
                userId, org.springframework.data.domain.PageRequest.of(0, 100)).getContent();
        var items = applications.stream()
                .filter(a -> status == null || status.isBlank() || status.equalsIgnoreCase(a.getStatus()))
                .map(a -> new applicationresponse(
                        a.getId(), a.getJobId(), a.getCandidateId(), a.getStatus(),
                        a.getAppliedAt() != null ? a.getAppliedAt().toString() : null
                )).collect(Collectors.toList());
        return apiresponse.ok(items);
    }

    public record createapplicationdto(UUID jobId, String coverLetter, String resumeUrl) {}

    public record updatestatusdto(String status) {}

    @Transactional
    public apiresponse<applicationdto> applyToJob1(UUID userId, createapplicationdto request,
                                                   HttpServletRequest httpRequest) {
        var application = new jobapplication();
        application.setJobId(request.jobId());
        application.setCandidateId(userId);
        application.setCoverLetter(request.coverLetter());
        if (request.resumeUrl() != null && !request.resumeUrl().isBlank()) {
            try {
                application.setResumeFileId(UUID.fromString(request.resumeUrl().trim()));
            } catch (IllegalArgumentException exception) {
                return apiresponse.error("Resume reference must be a valid file ID");
            }
        }
        application.setStatus("APPLIED");
        application.setAppliedAt(Instant.now());

        applicationRepository.save(application);

        auditService.log(userId, "APPLY_TO_JOB", "application", application.getId(),
                null, Map.of("jobId", request.jobId().toString()), httpRequest);

        return apiresponse.ok(toDto(application), "Application submitted");
    }

    public apiresponse<applicationdto> getApplication(UUID applicationId, UUID userId) {
        var opt = applicationRepository.findById(applicationId);
        if (opt.isEmpty() || userId == null || !opt.get().getCandidateId().equals(userId)) {
            return apiresponse.error("Application not found");
        }
        return apiresponse.ok(toDto(opt.get()));
    }

    private applicationdto toDto(jobapplication a) {
        return new applicationdto(
                a.getId(), a.getJobId(), a.getCandidateId(), a.getCoverLetter(),
                a.getResumeFileId() == null ? null : a.getResumeFileId().toString(), a.getStatus(),
                a.getAppliedAt() != null ? a.getAppliedAt().toString() : null
        );
    }

    public apiresponse<applicationdto> applyToJob(UUID userId, createapplicationdto request, HttpServletRequest httpRequest) {
        return applyToJob1(userId, request, httpRequest);
    }

    @Transactional
    public apiresponse<applicationdto> updateStatus(UUID applicationId, String status, UUID userId) {
        var opt = applicationRepository.findById(applicationId);
        if (opt.isEmpty()) {
            return apiresponse.error("Application not found");
        }
        var application = opt.get();
        if (!application.getCandidateId().equals(userId)) {
            return apiresponse.error("You do not have permission to update this application");
        }
        if (status == null || status.isBlank()) {
            return apiresponse.error("Application status is required");
        }
        application.setStatus(status.trim().toUpperCase());
        applicationRepository.save(application);
        return apiresponse.ok(toDto(application), "Application status updated");
    }
}
