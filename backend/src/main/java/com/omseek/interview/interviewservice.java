package com.omseek.interview;

import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import com.omseek.company.companymemberrepository;
import com.omseek.job.interview;
import com.omseek.job.interviewrepository;
import com.omseek.job.jobapplication;
import com.omseek.job.jobapplicationrepository;
import com.omseek.job.jobrepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class interviewservice {

    private final interviewrepository interviewRepository;
    private final jobapplicationrepository applicationRepository;
    private final jobrepository jobRepository;
    private final companymemberrepository companyMemberRepository;
    private final auditservice auditService;

    public interviewservice(interviewrepository interviewRepository,
                            jobapplicationrepository applicationRepository,
                            jobrepository jobRepository,
                            companymemberrepository companyMemberRepository,
                            auditservice auditService) {
        this.interviewRepository = interviewRepository;
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.auditService = auditService;
    }

    public apiresponse<List<interviewcontroller.interviewresponse>> listInterviews(UUID userId, String status) {
        if (userId == null) {
            return apiresponse.error("Authentication required");
        }

        List<interviewcontroller.interviewresponse> items = interviewRepository
                .findByInterviewerIdOrCandidateId(userId).stream()
                .filter(item -> status == null || status.isBlank()
                        || status.equalsIgnoreCase(item.getStatus()))
                .map(this::toListResponse)
                .collect(Collectors.toList());
        return apiresponse.ok(items);
    }

    @Transactional
    public apiresponse<interviewcontroller.interviewdto> scheduleInterview(
            UUID userId,
            interviewcontroller.createscheduledinterviewdto request,
            HttpServletRequest httpRequest) {
        if (userId == null) {
            return apiresponse.error("Authentication required");
        }
        if (request == null || request.title() == null || request.title().isBlank()
                || request.scheduledAt() == null || request.scheduledAt().isBlank()) {
            return apiresponse.error("Interview title and scheduled time are required");
        }

        UUID interviewerId;
        UUID candidateId;
        UUID jobId;
        Instant scheduledAt;
        try {
            interviewerId = UUID.fromString(request.interviewerId());
            candidateId = UUID.fromString(request.candidateId());
            jobId = UUID.fromString(request.jobId());
            scheduledAt = Instant.parse(request.scheduledAt());
        } catch (RuntimeException exception) {
            return apiresponse.error("Invalid interview identifier or scheduled time");
        }

        if (!userId.equals(interviewerId)) {
            return apiresponse.error("You can only schedule an interview as yourself");
        }

        var job = jobRepository.findByIdAndDeletedAtIsNull(jobId).orElse(null);
        if (job == null) {
            return apiresponse.error("Job not found");
        }

        boolean isJobPoster = userId.equals(job.getPostedBy());
        boolean isCompanyAdmin = companyMemberRepository.findByCompanyIdAndUserId(job.getCompanyId(), userId)
                .map(member -> "ACTIVE".equals(member.getStatus())
                        && "ADMIN".equals(member.getMemberRole()))
                .orElse(false);
        if (!isJobPoster && !isCompanyAdmin) {
            return apiresponse.error("Only the job poster or company admin can schedule interviews");
        }

        jobapplication application = applicationRepository
                .findByJobIdAndCandidateId(jobId, candidateId).orElse(null);
        if (application == null) {
            return apiresponse.error("A job application for this candidate was not found");
        }
        if (!List.of("SHORTLISTED", "INTERVIEW").contains(application.getStatus())) {
            return apiresponse.error("Application must be shortlisted before scheduling an interview");
        }

        interview scheduledInterview = new interview();
        scheduledInterview.setApplicationId(application.getId());
        scheduledInterview.setInterviewerId(interviewerId);
        scheduledInterview.setScheduledAt(scheduledAt);
        scheduledInterview.setNotes(request.description());
        scheduledInterview.setStatus("SCHEDULED");
        interviewRepository.save(scheduledInterview);

        auditService.log(userId, "SCHEDULE_INTERVIEW", "interview", scheduledInterview.getId(),
                null, Map.of("title", request.title().trim(), "applicationId", application.getId()), httpRequest);

        return apiresponse.ok(toDto(scheduledInterview), "Interview scheduled");
    }

    public apiresponse<interviewcontroller.interviewdto> getInterview(UUID interviewId, UUID userId) {
        interview item = interviewRepository.findById(interviewId).orElse(null);
        if (item == null || !isParticipant(item, userId)) {
            return apiresponse.error("Interview not found");
        }
        return apiresponse.ok(toDto(item));
    }

    @Transactional
    public apiresponse<interviewcontroller.interviewdto> updateStatus(
            UUID interviewId,
            interviewcontroller.updatestatusdto request,
            UUID userId,
            HttpServletRequest httpRequest) {
        interview item = interviewRepository.findById(interviewId).orElse(null);
        if (item == null || !isParticipant(item, userId)) {
            return apiresponse.error("Interview not found");
        }
        if (request == null || request.status() == null || request.status().isBlank()) {
            return apiresponse.error("Interview status is required");
        }

        String newStatus = request.status().trim().toUpperCase(java.util.Locale.ROOT);
        if (!List.of("SCHEDULED", "COMPLETED", "CANCELLED", "RESCHEDULED").contains(newStatus)) {
            return apiresponse.error("Invalid interview status");
        }

        String oldStatus = item.getStatus();
        item.setStatus(newStatus);
        interviewRepository.save(item);
        auditService.log(userId, "UPDATE_INTERVIEW_STATUS", "interview", interviewId,
                Map.of("status", oldStatus), Map.of("status", newStatus), httpRequest);
        return apiresponse.ok(toDto(item), "Interview status updated");
    }

    private boolean isParticipant(interview item, UUID userId) {
        if (userId == null) {
            return false;
        }
        if (userId.equals(item.getInterviewerId())) {
            return true;
        }
        jobapplication application = applicationRepository.findById(item.getApplicationId()).orElse(null);
        return application != null && userId.equals(application.getCandidateId());
    }

    private interviewcontroller.interviewresponse toListResponse(interview item) {
        jobapplication application = applicationRepository.findById(item.getApplicationId()).orElse(null);
        UUID candidateId = application == null ? null : application.getCandidateId();
        return new interviewcontroller.interviewresponse(
                item.getId(),
                getJobTitle(application),
                item.getStatus(),
                item.getScheduledAt() == null ? null : item.getScheduledAt().toString(),
                item.getInterviewerId() == null ? null : item.getInterviewerId().toString(),
                candidateId == null ? null : candidateId.toString());
    }

    private interviewcontroller.interviewdto toDto(interview item) {
        jobapplication application = applicationRepository.findById(item.getApplicationId()).orElse(null);
        UUID candidateId = application == null ? null : application.getCandidateId();
        UUID jobId = application == null ? null : application.getJobId();
        return new interviewcontroller.interviewdto(
                item.getId(),
                getJobTitle(application),
                item.getNotes(),
                item.getStatus(),
                item.getScheduledAt() == null ? null : item.getScheduledAt().toString(),
                item.getInterviewerId() == null ? null : item.getInterviewerId().toString(),
                candidateId == null ? null : candidateId.toString(),
                jobId == null ? null : jobId.toString());
    }

    private String getJobTitle(jobapplication application) {
        if (application == null) {
            return null;
        }
        return jobRepository.findById(application.getJobId())
                .map(com.omseek.job.job::getTitle)
                .orElse(null);
    }
}
