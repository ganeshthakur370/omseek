package com.omseek.job;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.auth.userrolerepository;
import com.omseek.company.company;
import com.omseek.company.companyrepository;
import com.omseek.company.companymemberrepository;
import com.omseek.common.apiresponse;
import com.omseek.notification.notificationservice;
import com.omseek.common.auditservice;
import com.omseek.media.mediafilerepository;
import com.omseek.media.mediafile;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class jobservice {

    private final jobrepository jobRepository;
    private final jobapplicationrepository applicationRepository;
    private final applicationstatushistoryrepository historyRepository;
    private final interviewrepository interviewRepository;
    private final companyrepository companyRepository;
    private final companymemberrepository memberRepository;
    private final accountrepository accountRepository;
    private final userrolerepository userRoleRepository;
    private final mediafilerepository mediaFileRepository;
    private final auditservice auditService;
    private final notificationservice notificationService;

    public jobservice(jobrepository jobRepository,
                      jobapplicationrepository applicationRepository,
                      applicationstatushistoryrepository historyRepository,
                      interviewrepository interviewRepository,
                      companyrepository companyRepository,
                      companymemberrepository memberRepository,
                      accountrepository accountRepository,
                      userrolerepository userRoleRepository,
                      mediafilerepository mediaFileRepository,
                      auditservice auditService,
                      notificationservice notificationService) {
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.interviewRepository = interviewRepository;
        this.companyRepository = companyRepository;
        this.memberRepository = memberRepository;
        this.accountRepository = accountRepository;
        this.userRoleRepository = userRoleRepository;
        this.mediaFileRepository = mediaFileRepository;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public apiresponse<joblistresponse> searchJobs(jobsearchrequest request) {
        Pageable pageable = PageRequest.of(request.page(), request.size(), Sort.by("createdAt").descending());

        Page<job> jobs;
        if (request.query() != null && !request.query().isBlank()) {
            jobs = jobRepository.searchJobs(request.query(), pageable);
        } else {
            jobs = jobRepository.findActiveVerifiedJobs(pageable);
        }

        if (request.location() != null && !request.location().isBlank()) {
            jobs = jobRepository.findByLocation(request.location(), pageable);
        }

        if (request.workMode() != null && !request.workMode().isBlank()) {
            jobs = jobRepository.findByWorkMode(request.workMode(), pageable);
        }

        if (request.employmentType() != null && !request.employmentType().isBlank()) {
            jobs = jobRepository.findByEmploymentType(request.employmentType(), pageable);
        }

        var responses = jobs.getContent().stream().map(this::toJobSummaryResponse).collect(Collectors.toList());

        return apiresponse.ok(new joblistresponse(
                responses,
                jobs.getNumber(),
                jobs.getSize(),
                jobs.getTotalElements(),
                jobs.getTotalPages()
        ));
    }

    public apiresponse<jobresponse> getJob(UUID jobId, UUID userId) {
        var jobOpt = jobRepository.findByIdAndDeletedAtIsNull(jobId);
        if (jobOpt.isEmpty()) {
            return apiresponse.error("Job not found");
        }

        var job = jobOpt.get();
        var companyOpt = companyRepository.findById(job.getCompanyId());

        boolean canViewDetails = true;
        if (!"VERIFIED".equals(companyOpt.map(company::getStatus).orElse("")) && !job.getPostedBy().equals(userId)) {
            canViewDetails = false;
        }

        var response = toJobResponse(job, companyOpt.orElse(null), canViewDetails);
        return apiresponse.ok(response);
    }

    @Transactional
    public apiresponse<jobresponse> createJob(jobcreaterequest request, UUID userId, HttpServletRequest httpRequest) {
        var companyOpt = getCompanyForUser(userId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("You must be a verified company admin to post jobs");
        }

        var company = companyOpt.get();
        if (!"VERIFIED".equals(company.getStatus())) {
            return apiresponse.error("Company must be verified to post jobs");
        }

        var activeMembership = memberRepository.findActiveByUserId(userId).stream()
                .filter(m -> m.getCompanyId().equals(company.getId()) && "ADMIN".equals(m.getMemberRole()))
                .findFirst();

        if (activeMembership.isEmpty()) {
            return apiresponse.error("Only company admins can post jobs");
        }

        var job = new job();
        job.setCompanyId(company.getId());
        job.setPostedBy(userId);
        job.setTitle(request.title().trim());
        job.setDescription(request.description().trim());
        job.setLocation(request.location());
        job.setSalaryMin(request.salaryMin());
        job.setSalaryMax(request.salaryMax());
        job.setCurrency(request.currency() != null ? request.currency() : "INR");
        job.setExperienceMinYears(request.experienceMinYears());
        job.setExperienceMaxYears(request.experienceMaxYears());
        job.setEmploymentType(request.employmentType());
        job.setWorkMode(request.workMode());
        job.setActive(true);
        job.setExpiresAt(request.expiresAt());

        jobRepository.save(job);

        auditService.log(userId, "CREATE_JOB", "job", job.getId(),
                null, Map.of("title", request.title(), "companyId", company.getId()), httpRequest);

        return apiresponse.ok(toJobResponse(job, company, true), "Job created");
    }

    @Transactional
    public apiresponse<jobresponse> updateJob(UUID jobId, jobupdaterequest request, UUID userId, HttpServletRequest httpRequest) {
        var jobOpt = jobRepository.findByIdAndDeletedAtIsNull(jobId);
        if (jobOpt.isEmpty()) {
            return apiresponse.error("Job not found");
        }

        var job = jobOpt.get();

        if (!job.getPostedBy().equals(userId) && !isCompanyAdmin(userId, job.getCompanyId())) {
            return apiresponse.error("Only the job poster or company admin can update this job");
        }

        Map<String, Object> oldValues = Map.of(
                "title", job.getTitle(),
                "description", job.getDescription(),
                "isActive", job.isActive()
        );

        if (request.title() != null) job.setTitle(request.title().trim());
        if (request.description() != null) job.setDescription(request.description().trim());
        if (request.location() != null) job.setLocation(request.location());
        if (request.salaryMin() != null) job.setSalaryMin(request.salaryMin());
        if (request.salaryMax() != null) job.setSalaryMax(request.salaryMax());
        if (request.experienceMinYears() != null) job.setExperienceMinYears(request.experienceMinYears());
        if (request.experienceMaxYears() != null) job.setExperienceMaxYears(request.experienceMaxYears());
        if (request.employmentType() != null) job.setEmploymentType(request.employmentType());
        if (request.workMode() != null) job.setWorkMode(request.workMode());
        if (request.isActive() != null) job.setActive(request.isActive());
        if (request.expiresAt() != null) job.setExpiresAt(request.expiresAt());

        jobRepository.save(job);

        Map<String, Object> newValues = new LinkedHashMap<>();

            newValues.put("title", job.getTitle());
            newValues.put("description", job.getDescription());
            newValues.put("isActive", job.isActive());
        auditService.log(userId, "UPDATE_JOB", "job", jobId, oldValues, newValues, httpRequest);

        var companyOpt = companyRepository.findById(job.getCompanyId());
        return apiresponse.ok(toJobResponse(job, companyOpt.orElse(null), true), "Job updated");
    }

    @Transactional
    public apiresponse<Void> deleteJob(UUID jobId, UUID userId, HttpServletRequest httpRequest) {
        var jobOpt = jobRepository.findByIdAndDeletedAtIsNull(jobId);
        if (jobOpt.isEmpty()) {
            return apiresponse.error("Job not found");
        }

        var job = jobOpt.get();

        if (!job.getPostedBy().equals(userId) && !isCompanyAdmin(userId, job.getCompanyId())) {
            return apiresponse.error("Only the job poster or company admin can delete this job");
        }

        job.setDeletedAt(Instant.now());
        job.setActive(false);
        jobRepository.save(job);

        auditService.log(userId, "DELETE_JOB", "job", jobId,
                Map.of("isActive", true), Map.of("isActive", false), httpRequest);

        return apiresponse.ok(null, "Job deleted");
    }

    public apiresponse<joblistresponse> getMyJobs(UUID userId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        var jobs = jobRepository.findByPostedByAndDeletedAtIsNull(userId, pageable);
        var responses = jobs.getContent().stream().map(this::toJobSummaryResponse).collect(Collectors.toList());
        return apiresponse.ok(new joblistresponse(responses, jobs.getNumber(), jobs.getSize(), jobs.getTotalElements(), jobs.getTotalPages()));
    }

    public apiresponse<joblistresponse> getCompanyJobs(UUID companyId, UUID userId, int page, int size) {
        if (!isCompanyAdmin(userId, companyId)) {
            return apiresponse.error("Only company admins can view company jobs");
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        var jobs = jobRepository.findByCompanyIdAndDeletedAtIsNull(companyId, pageable);
        var responses = jobs.getContent().stream().map(this::toJobSummaryResponse).collect(Collectors.toList());
        return apiresponse.ok(new joblistresponse(responses, jobs.getNumber(), jobs.getSize(), jobs.getTotalElements(), jobs.getTotalPages()));
    }

    @Transactional
    public apiresponse<applicationresponse> applyToJob(UUID jobId, applicationrequest request, UUID userId, HttpServletRequest httpRequest) {
        var jobOpt = jobRepository.findByIdAndDeletedAtIsNull(jobId);
        if (jobOpt.isEmpty()) {
            return apiresponse.error("Job not found");
        }

        var job = jobOpt.get();
        if (!job.isActive()) {
            return apiresponse.error("Job is not active");
        }

        if (job.getExpiresAt() != null && job.getExpiresAt().isBefore(Instant.now())) {
            return apiresponse.error("Job has expired");
        }

        var companyOpt = companyRepository.findById(job.getCompanyId());
        if (companyOpt.isEmpty() || !"VERIFIED".equals(companyOpt.get().getStatus())) {
            return apiresponse.error("Company not verified");
        }

        if (!userRoleRepository.existsByUserIdAndRole(userId, "CANDIDATE")) {
            return apiresponse.error("Only candidates can apply to jobs");
        }

        var existing = applicationRepository.findByJobIdAndCandidateId(jobId, userId);
        if (existing.isPresent()) {
            return apiresponse.error("You have already applied to this job");
        }

        mediafile resumeFile = null;
        if (request.resumeFileId() != null) {
            resumeFile = mediaFileRepository.findById(request.resumeFileId()).orElse(null);
            if (resumeFile == null || resumeFile.getUploadedBy() == null
                    || !resumeFile.getUploadedBy().equals(userId)
                    || !"PRIVATE".equals(resumeFile.getFileCategory())) {
                return apiresponse.error("Resume file not found or not owned by you");
            }
        }

        var application = new jobapplication();
        application.setJobId(jobId);
        application.setCandidateId(userId);
        application.setResumeFileId(request.resumeFileId());
        application.setCoverLetter(request.coverLetter());
        application.setApplicantName(request.applicantName() != null && !request.applicantName().isBlank()
                ? request.applicantName().trim()
                : accountRepository.findById(userId).map(account::getFullName).orElse("Applicant"));
        application.setLinkedinUrl(request.linkedinUrl());
        application.setGithubUrl(request.githubUrl());
        application.setStatus("APPLIED");
        applicationRepository.save(application);
        if (resumeFile != null) {
            resumeFile.setRelatedEntityType("RESUME");
            resumeFile.setRelatedEntityId(application.getId());
            mediaFileRepository.save(resumeFile);
        }

        var history = new applicationstatushistory();
        history.setApplicationId(application.getId());
        history.setOldStatus(null);
        history.setNewStatus("APPLIED");
        history.setChangedBy(userId);
        history.setNotes("Application submitted");
        historyRepository.save(history);

        auditService.log(userId, "APPLY_JOB", "job_application", application.getId(),
                null, Map.of("jobId", jobId), httpRequest);

        notificationService.createNotification(job.getPostedBy(), "NEW_APPLICATION",
                "New application for " + job.getTitle(),
                "A candidate has applied to your job posting.",
                application.getId(), "job_application");

        return apiresponse.ok(toApplicationResponse(application, job), "Application submitted");
    }

    public apiresponse<applicationlistresponse> getMyApplications(UUID userId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("appliedAt").descending());
        var applications = applicationRepository.findByCandidateId(userId, pageable);
        var responses = applications.getContent().stream()
                .map(app -> toApplicationResponse(app, jobRepository.findById(app.getJobId()).orElse(null)))
                .collect(Collectors.toList());
        return apiresponse.ok(new applicationlistresponse(responses, applications.getNumber(), applications.getSize(), applications.getTotalElements(), applications.getTotalPages()));
    }

    public apiresponse<applicationlistresponse> getJobApplications(UUID jobId, UUID userId, int page, int size) {
        var jobOpt = jobRepository.findByIdAndDeletedAtIsNull(jobId);
        if (jobOpt.isEmpty()) {
            return apiresponse.error("Job not found");
        }

        var job = jobOpt.get();
        if (!job.getPostedBy().equals(userId) && !isCompanyAdmin(userId, job.getCompanyId())) {
            return apiresponse.error("Only the job poster or company admin can view applications");
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by("appliedAt").descending());
        var applications = applicationRepository.findByJobId(jobId, pageable);
        var responses = applications.getContent().stream()
                .map(app -> toApplicationResponse(app, job))
                .collect(Collectors.toList());
        return apiresponse.ok(new applicationlistresponse(responses, applications.getNumber(), applications.getSize(), applications.getTotalElements(), applications.getTotalPages()));
    }

    @Transactional
    public apiresponse<applicationresponse> updateApplicationStatus(UUID applicationId, applicationstatusrequest request, UUID userId, HttpServletRequest httpRequest) {
        var applicationOpt = applicationRepository.findById(applicationId);
        if (applicationOpt.isEmpty()) {
            return apiresponse.error("Application not found");
        }

        var application = applicationOpt.get();
        var jobOpt = jobRepository.findByIdAndDeletedAtIsNull(application.getJobId());
        if (jobOpt.isEmpty()) {
            return apiresponse.error("Job not found");
        }

        var job = jobOpt.get();
        if (!job.getPostedBy().equals(userId) && !isCompanyAdmin(userId, job.getCompanyId())) {
            return apiresponse.error("Only the job poster or company admin can update application status");
        }

        var validTransitions = Map.of(
                "APPLIED", List.of("UNDER_REVIEW", "REJECTED", "WITHDRAWN"),
                "UNDER_REVIEW", List.of("SHORTLISTED", "REJECTED"),
                "SHORTLISTED", List.of("INTERVIEW", "REJECTED"),
                "INTERVIEW", List.of("SELECTED", "REJECTED"),
                "SELECTED", List.of(),
                "REJECTED", List.of(),
                "WITHDRAWN", List.of()
        );

        var allowed = validTransitions.getOrDefault(application.getStatus(), List.of());
        if (!allowed.contains(request.status())) {
            return apiresponse.error("Invalid status transition from " + application.getStatus() + " to " + request.status());
        }

        var oldStatus = application.getStatus();
        application.setStatus(request.status());
        applicationRepository.save(application);

        var history = new applicationstatushistory();
        history.setApplicationId(applicationId);
        history.setOldStatus(oldStatus);
        history.setNewStatus(request.status());
        history.setChangedBy(userId);
        history.setNotes(request.notes());
        historyRepository.save(history);

        auditService.log(userId, "UPDATE_APPLICATION_STATUS", "job_application", applicationId,
                Map.of("status", oldStatus), Map.of("status", request.status()), httpRequest);

        var candidate = accountRepository.findById(application.getCandidateId()).orElse(null);
        if (candidate != null) {
            notificationService.createNotification(candidate.getId(), "APPLICATION_STATUS_CHANGE",
                    "Application status updated",
                    "Your application for " + job.getTitle() + " is now " + request.status().toLowerCase().replace("_", " ") + ".",
                    applicationId, "job_application");
        }

        return apiresponse.ok(toApplicationResponse(application, job), "Application status updated");
    }

    @Transactional
    public apiresponse<Void> withdrawApplication(UUID applicationId, UUID userId, HttpServletRequest httpRequest) {
        var applicationOpt = applicationRepository.findById(applicationId);
        if (applicationOpt.isEmpty()) {
            return apiresponse.error("Application not found");
        }

        var application = applicationOpt.get();
        if (!application.getCandidateId().equals(userId)) {
            return apiresponse.error("You can only withdraw your own application");
        }

        if (!"APPLIED".equals(application.getStatus()) && !"UNDER_REVIEW".equals(application.getStatus())) {
            return apiresponse.error("Cannot withdraw application at this stage");
        }

        var oldStatus = application.getStatus();
        application.setStatus("WITHDRAWN");
        applicationRepository.save(application);

        var history = new applicationstatushistory();
        history.setApplicationId(applicationId);
        history.setOldStatus(oldStatus);
        history.setNewStatus("WITHDRAWN");
        history.setChangedBy(userId);
        history.setNotes("Withdrawn by candidate");
        historyRepository.save(history);

        auditService.log(userId, "WITHDRAW_APPLICATION", "job_application", applicationId,
                Map.of("status", oldStatus), Map.of("status", "WITHDRAWN"), httpRequest);

        return apiresponse.ok(null, "Application withdrawn");
    }

    @Transactional
    public apiresponse<interviewresponse> scheduleInterview(UUID applicationId, interviewrequest request, UUID userId, HttpServletRequest httpRequest) {
        var applicationOpt = applicationRepository.findById(applicationId);
        if (applicationOpt.isEmpty()) {
            return apiresponse.error("Application not found");
        }

        var application = applicationOpt.get();
        var jobOpt = jobRepository.findByIdAndDeletedAtIsNull(application.getJobId());
        if (jobOpt.isEmpty()) {
            return apiresponse.error("Job not found");
        }

        var job = jobOpt.get();
        if (!job.getPostedBy().equals(userId) && !isCompanyAdmin(userId, job.getCompanyId())) {
            return apiresponse.error("Only the job poster or company admin can schedule interviews");
        }

        if (!"SHORTLISTED".equals(application.getStatus()) && !"INTERVIEW".equals(application.getStatus())) {
            return apiresponse.error("Application must be shortlisted to schedule interview");
        }

        var interviewerOpt = accountRepository.findById(request.interviewerId());
        if (interviewerOpt.isEmpty()) {
            return apiresponse.error("Interviewer not found");
        }

        var interview = new interview();
        interview.setApplicationId(applicationId);
        interview.setInterviewerId(request.interviewerId());
        interview.setScheduledAt(request.scheduledAt());
        interview.setDurationMinutes(request.durationMinutes() != null ? request.durationMinutes() : 60);
        interview.setMode(request.mode());
        interview.setMeetingLink(request.meetingLink());
        interview.setMeetingPlace(request.meetingPlace());
        interview.setStatus("SCHEDULED");
        interview.setNotes(request.notes());
        interviewRepository.save(interview);

        if (!"INTERVIEW".equals(application.getStatus())) {
            application.setStatus("INTERVIEW");
            applicationRepository.save(application);

            var history = new applicationstatushistory();
            history.setApplicationId(applicationId);
            history.setOldStatus("SHORTLISTED");
            history.setNewStatus("INTERVIEW");
            history.setChangedBy(userId);
            history.setNotes("Interview scheduled");
            historyRepository.save(history);
        }

        auditService.log(userId, "SCHEDULE_INTERVIEW", "interview", interview.getId(),
                null, Map.of("applicationId", applicationId), httpRequest);

        var candidate = accountRepository.findById(application.getCandidateId()).orElse(null);
        if (candidate != null) {
            notificationService.createNotification(candidate.getId(), "INTERVIEW_SCHEDULED",
                    "Interview scheduled",
                    "An interview has been scheduled for " + job.getTitle() + " on " + request.scheduledAt().toString(),
                    interview.getId(), "interview");
        }

        return apiresponse.ok(toInterviewResponse(interview), "Interview scheduled");
    }

    public apiresponse<List<interviewresponse>> getInterviews(UUID applicationId, UUID userId) {
        var applicationOpt = applicationRepository.findById(applicationId);
        if (applicationOpt.isEmpty()) {
            return apiresponse.error("Application not found");
        }

        var application = applicationOpt.get();
        var jobOpt = jobRepository.findByIdAndDeletedAtIsNull(application.getJobId());
        if (jobOpt.isEmpty()) {
            return apiresponse.error("Job not found");
        }

        var job = jobOpt.get();
        if (!application.getCandidateId().equals(userId) && !job.getPostedBy().equals(userId) && !isCompanyAdmin(userId, job.getCompanyId())) {
            return apiresponse.error("Access denied");
        }

        var interviews = interviewRepository.findByApplicationId(applicationId);
        return apiresponse.ok(interviews.stream().map(this::toInterviewResponse).collect(Collectors.toList()));
    }

    private boolean isCompanyAdmin(UUID userId, UUID companyId) {
        return memberRepository.findByCompanyIdAndUserId(companyId, userId)
                .map(m -> "ADMIN".equals(m.getMemberRole()) && "ACTIVE".equals(m.getStatus()))
                .orElse(false);
    }

    private Optional<company> getCompanyForUser(UUID userId) {
        for (var member : memberRepository.findActiveByUserId(userId)) {
            if (!"ADMIN".equals(member.getMemberRole())) {
                continue;
            }
            var companyOption = companyRepository.findById(member.getCompanyId());
            if (companyOption.isPresent()) {
                return companyOption;
            }
        }
        return Optional.empty();
    }

    private jobresponse toJobResponse(job job, company company, boolean includeDetails) {
        return new jobresponse(
                job.getId(),
                job.getCompanyId(),
                company != null ? company.getName() : null,
                company != null ? company.getLogoId() : null,
                job.getTitle(),
                includeDetails ? job.getDescription() : null,
                job.getLocation(),
                job.getSalaryMin(),
                job.getSalaryMax(),
                job.getCurrency(),
                job.getExperienceMinYears(),
                job.getExperienceMaxYears(),
                job.getEmploymentType(),
                job.getWorkMode(),
                job.isActive(),
                job.getExpiresAt(),
                job.getCreatedAt(),
                job.getUpdatedAt()
        );
    }

    private jobsummaryresponse toJobSummaryResponse(job job) {
        var companyOpt = companyRepository.findById(job.getCompanyId());
        return new jobsummaryresponse(
                job.getId(),
                job.getCompanyId(),
                companyOpt.map(company::getName).orElse(null),
                companyOpt.map(company::getLogoId).orElse(null),
                job.getTitle(),
                job.getLocation(),
                job.getSalaryMin(),
                job.getSalaryMax(),
                job.getCurrency(),
                job.getEmploymentType(),
                job.getWorkMode(),
                job.getCreatedAt()
        );
    }

    private applicationresponse toApplicationResponse(jobapplication application, job job) {
        var candidateOpt = accountRepository.findById(application.getCandidateId());
        return new applicationresponse(
                application.getId(),
                application.getJobId(),
                job != null ? job.getTitle() : null,
                application.getCandidateId(),
                application.getApplicantName() != null ? application.getApplicantName() : candidateOpt.map(account::getFullName).orElse(null),
                candidateOpt.map(account::getEmail).orElse(null),
                candidateOpt.map(account::getProfilePictureId).orElse(null),
                application.getResumeFileId(),
                application.getCoverLetter(),
                application.getApplicantName() != null ? application.getApplicantName() : candidateOpt.map(account::getFullName).orElse(null),
                application.getLinkedinUrl(),
                application.getGithubUrl(),
                application.getStatus(),
                application.getAppliedAt(),
                application.getUpdatedAt()
        );
    }

    private interviewresponse toInterviewResponse(interview interview) {
        var interviewerOpt = accountRepository.findById(interview.getInterviewerId());
        return new interviewresponse(
                interview.getId(),
                interview.getApplicationId(),
                interview.getInterviewerId(),
                interviewerOpt.map(account::getFullName).orElse(null),
                interview.getScheduledAt(),
                interview.getDurationMinutes(),
                interview.getMode(),
                interview.getMeetingLink(),
                interview.getMeetingPlace(),
                interview.getStatus(),
                interview.getNotes(),
                interview.getCreatedAt()
        );
    }

    public record jobsearchrequest(
            String query,
            String location,
            String workMode,
            String employmentType,
            int page,
            int size
    ) {}

    public record jobcreaterequest(
            String title,
            String description,
            String location,
            Long salaryMin,
            Long salaryMax,
            String currency,
            Integer experienceMinYears,
            Integer experienceMaxYears,
            String employmentType,
            String workMode,
            Instant expiresAt
    ) {}

    public record jobupdaterequest(
            String title,
            String description,
            String location,
            Long salaryMin,
            Long salaryMax,
            Integer experienceMinYears,
            Integer experienceMaxYears,
            String employmentType,
            String workMode,
            Boolean isActive,
            Instant expiresAt
    ) {}

    public record jobresponse(
            UUID id,
            UUID companyId,
            String companyName,
            UUID companyLogoId,
            String title,
            String description,
            String location,
            Long salaryMin,
            Long salaryMax,
            String currency,
            Integer experienceMinYears,
            Integer experienceMaxYears,
            String employmentType,
            String workMode,
            boolean isActive,
            Instant expiresAt,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record jobsummaryresponse(
            UUID id,
            UUID companyId,
            String companyName,
            UUID companyLogoId,
            String title,
            String location,
            Long salaryMin,
            Long salaryMax,
            String currency,
            String employmentType,
            String workMode,
            Instant createdAt
    ) {}

    public record joblistresponse(
            List<jobsummaryresponse> jobs,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record applicationrequest(
            UUID resumeFileId,
            String coverLetter,
            String applicantName,
            String linkedinUrl,
            String githubUrl
    ) {
        public applicationrequest(UUID resumeFileId, String coverLetter) {
            this(resumeFileId, coverLetter, null, null, null);
        }
    }

    public record applicationstatusrequest(
            String status,
            String notes
    ) {}

    public record applicationresponse(
            UUID id,
            UUID jobId,
            String jobTitle,
            UUID candidateId,
            String candidateName,
            String candidateEmail,
            UUID candidateProfilePictureId,
            UUID resumeFileId,
            String coverLetter,
            String applicantName,
            String linkedinUrl,
            String githubUrl,
            String status,
            Instant appliedAt,
            Instant updatedAt
    ) {}

    public record applicationlistresponse(
            List<applicationresponse> applications,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record interviewrequest(
            UUID interviewerId,
            Instant scheduledAt,
            Integer durationMinutes,
            String mode,
            String meetingLink,
            String meetingPlace,
            String notes
    ) {}

    public record interviewresponse(
            UUID id,
            UUID applicationId,
            UUID interviewerId,
            String interviewerName,
            Instant scheduledAt,
            Integer durationMinutes,
            String mode,
            String meetingLink,
            String meetingPlace,
            String status,
            String notes,
            Instant createdAt
    ) {}
}