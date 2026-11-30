package com.omseek.job;

import com.omseek.auth.accountrepository;
import com.omseek.auth.userrolerepository;
import com.omseek.common.auditservice;
import com.omseek.company.company;
import com.omseek.company.companyrepository;
import com.omseek.company.companymemberrepository;
import com.omseek.media.mediafilerepository;
import com.omseek.notification.notificationservice;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.Mockito.when;

class jobservicetest {

    @Mock private jobrepository jobRepository;
    @Mock private jobapplicationrepository applicationRepository;
    @Mock private applicationstatushistoryrepository historyRepository;
    @Mock private interviewrepository interviewRepository;
    @Mock private companyrepository companyRepository;
    @Mock private companymemberrepository memberRepository;
    @Mock private accountrepository accountRepository;
    @Mock private userrolerepository userRoleRepository;
    @Mock private mediafilerepository mediaFileRepository;
    @Mock private auditservice auditService;
    @Mock private notificationservice notificationService;
    @Mock private HttpServletRequest request;

    private jobservice jobService;
    private final UUID userId = UUID.randomUUID();
    private final UUID companyId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");

        jobService = new jobservice(jobRepository, applicationRepository, historyRepository,
                interviewRepository, companyRepository, memberRepository, accountRepository,
                userRoleRepository, mediaFileRepository, auditService, notificationService);
    }

    @Test
    void createJob_unverifiedCompany_returnsError() {
        var company = new company();
        company.setId(companyId);
        company.setStatus("PENDING");

        var membership = new com.omseek.company.companymember();
        membership.setCompanyId(companyId);
        membership.setUserId(userId);
        membership.setMemberRole("ADMIN");
        membership.setStatus("ACTIVE");

        when(memberRepository.findActiveByUserId(userId)).thenReturn(List.of(membership));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        var request = new jobservice.jobcreaterequest(
                "Java Developer", "Description", "New York", 100000L, 150000L,
                "INR", 3, 5, "FULL_TIME", "REMOTE", null);

        var response = jobService.createJob(request, userId, this.request);

        assertFalse(response.success());
        assertEquals("Company must be verified to post jobs", response.message());
    }

    @Test
    void applyToJob_duplicateApplication_returnsError() {
        var job = new job();
        job.setId(UUID.randomUUID());
        job.setCompanyId(companyId);
        job.setActive(true);

        var company = new company();
        company.setId(companyId);
        company.setStatus("VERIFIED");

        when(jobRepository.findByIdAndDeletedAtIsNull(job.getId())).thenReturn(Optional.of(job));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(userRoleRepository.existsByUserIdAndRole(userId, "CANDIDATE")).thenReturn(true);
        when(applicationRepository.findByJobIdAndCandidateId(job.getId(), userId))
                .thenReturn(Optional.of(new jobapplication()));

        var request = new jobservice.applicationrequest(UUID.randomUUID(), "Cover letter");

        var response = jobService.applyToJob(job.getId(), request, userId, this.request);

        assertFalse(response.success());
        assertEquals("You have already applied to this job", response.message());
    }

    @Test
    void applyToJob_expiredJob_returnsError() {
        var job = new job();
        job.setId(UUID.randomUUID());
        job.setCompanyId(companyId);
        job.setActive(true);
        job.setExpiresAt(Instant.now().minusSeconds(3600));

        var company = new company();
        company.setId(companyId);
        company.setStatus("VERIFIED");

        when(jobRepository.findByIdAndDeletedAtIsNull(job.getId())).thenReturn(Optional.of(job));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(userRoleRepository.existsByUserIdAndRole(userId, "CANDIDATE")).thenReturn(true);

        var request = new jobservice.applicationrequest(UUID.randomUUID(), "Cover letter");

        var response = jobService.applyToJob(job.getId(), request, userId, this.request);

        assertFalse(response.success());
        assertEquals("Job has expired", response.message());
    }

    @Test
    void updateApplicationStatus_invalidTransition_returnsError() {
        var application = new jobapplication();
        application.setId(UUID.randomUUID());
        application.setJobId(UUID.randomUUID());
        application.setStatus("SELECTED");

        var job = new job();
        job.setId(application.getJobId());
        job.setPostedBy(userId);

        when(applicationRepository.findById(application.getId())).thenReturn(Optional.of(application));
        when(jobRepository.findByIdAndDeletedAtIsNull(application.getJobId())).thenReturn(Optional.of(job));

        var request = new jobservice.applicationstatusrequest("REJECTED", "Not a fit");

        var response = jobService.updateApplicationStatus(application.getId(), request, userId, this.request);

        assertFalse(response.success());
        assertTrue(response.message().contains("Invalid status transition"));
    }

    @Test
    void withdrawApplication_notOwner_returnsError() {
        var application = new jobapplication();
        application.setId(UUID.randomUUID());
        application.setCandidateId(UUID.randomUUID());
        application.setStatus("APPLIED");

        when(applicationRepository.findById(application.getId())).thenReturn(Optional.of(application));

        var response = jobService.withdrawApplication(application.getId(), userId, this.request);

        assertFalse(response.success());
        assertEquals("You can only withdraw your own application", response.message());
    }

    @Test
    void withdrawApplication_invalidStatus_returnsError() {
        var application = new jobapplication();
        application.setId(UUID.randomUUID());
        application.setCandidateId(userId);
        application.setStatus("SELECTED");

        when(applicationRepository.findById(application.getId())).thenReturn(Optional.of(application));

        var response = jobService.withdrawApplication(application.getId(), userId, this.request);

        assertFalse(response.success());
        assertEquals("Cannot withdraw application at this stage", response.message());
    }
}