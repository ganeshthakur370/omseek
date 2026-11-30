package com.omseek.analytics;

import com.omseek.auth.accountrepository;
import com.omseek.company.companyrepository;
import com.omseek.job.jobrepository;
import com.omseek.job.job;
import com.omseek.job.jobapplication;
import com.omseek.job.jobapplicationrepository;
import com.omseek.post.postrepository;
import com.omseek.post.postlikerepository;
import com.omseek.post.postcommentrepository;
import com.omseek.post.postrepostrepository;
import com.omseek.common.apiresponse;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class analyticsservice {

    private final accountrepository accountRepository;
    private final companyrepository companyRepository;
    private final jobrepository jobRepository;
    private final jobapplicationrepository applicationRepository;
    private final postrepository postRepository;
    private final postlikerepository likeRepository;
    private final postcommentrepository commentRepository;
    private final postrepostrepository repostRepository;

    public analyticsservice(accountrepository accountRepository,
                            companyrepository companyRepository,
                            jobrepository jobRepository,
                            jobapplicationrepository applicationRepository,
                            postrepository postRepository,
                            postlikerepository likeRepository,
                            postcommentrepository commentRepository,
                            postrepostrepository repostRepository) {
        this.accountRepository = accountRepository;
        this.companyRepository = companyRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.repostRepository = repostRepository;
    }

    public apiresponse<candidatedashboardresponse> getCandidateDashboard(UUID userId) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("User not found");
        }

        var account = accountOpt.get();

        var applications = applicationRepository.findByCandidateId(userId, org.springframework.data.domain.PageRequest.of(0, 1000)).getContent();
        var activeApplications = applications.stream()
                .filter(a -> List.of("APPLIED", "UNDER_REVIEW", "SHORTLISTED", "INTERVIEW").contains(a.getStatus()))
                .count();

        var savedJobsCount = 0L;                                    
        var profileViews = 0L;                                         
        var connectionRequests = 0L;                                     
        var suggestedConnections = 0L;                               

        var recentPosts = postRepository.findByAuthorIdAndDeletedFalse(userId, org.springframework.data.domain.PageRequest.of(0, 5));
        var recentPostResponses = recentPosts.getContent().stream()
                .map(p -> new recentpostresponse(
                        p.getId(),
                        p.getContent().substring(0, Math.min(100, p.getContent().length())),
                        p.getCreatedAt()
                ))
                .collect(Collectors.toList());

        var response = new candidatedashboardresponse(
                account.getFullName(),
                account.getHeadline(),
                calculateProfileCompletion(account),
                activeApplications,
                savedJobsCount,
                profileViews,
                connectionRequests,
                suggestedConnections,
                recentPostResponses
        );

        return apiresponse.ok(response);
    }

    public apiresponse<recruiterdashboardresponse> getRecruiterDashboard(UUID userId, UUID companyId) {
        var jobs = jobRepository.findByCompanyIdAndDeletedAtIsNull(companyId, org.springframework.data.domain.PageRequest.of(0, 100));
        var jobIds = jobs.getContent().stream().map(job::getId).collect(Collectors.toList());

        long totalApplications = 0;
        long activeApplications = 0;
        long shortlisted = 0;
        long interviews = 0;

        for (UUID jobId : jobIds) {
            totalApplications += applicationRepository.countByJobId(jobId);
            var jobApplications = applicationRepository.findByJobId(jobId, org.springframework.data.domain.PageRequest.of(0, 1000));
            for (var app : jobApplications) {
                switch (app.getStatus()) {
                    case "APPLIED", "UNDER_REVIEW" -> activeApplications++;
                    case "SHORTLISTED" -> shortlisted++;
                    case "INTERVIEW" -> interviews++;
                }
            }
        }

        var response = new recruiterdashboardresponse(
                jobs.getTotalElements(),
                totalApplications,
                activeApplications,
                shortlisted,
                interviews,
                0L,                  
                0L                  
        );

        return apiresponse.ok(response);
    }

    public apiresponse<companydashboardresponse> getCompanyDashboard(UUID userId, UUID companyId) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        var company = companyOpt.get();

        var jobs = jobRepository.findByCompanyIdAndDeletedAtIsNull(companyId, org.springframework.data.domain.PageRequest.of(0, 100));
        var jobIds = jobs.getContent().stream().map(job::getId).collect(Collectors.toList());

        long totalApplications = 0;
        for (UUID jobId : jobIds) {
            totalApplications += applicationRepository.countByJobId(jobId);
        }

        var followers = 0L;                                 
        var posts = postRepository.findByCompanyIdAndDeletedFalse(companyId, org.springframework.data.domain.PageRequest.of(0, 100));
        var postCount = posts.getTotalElements();

        var response = new companydashboardresponse(
                company.getName(),
                company.getStatus(),
                jobIds.size(),
                totalApplications,
                followers,
                postCount,
                0L                   
        );

        return apiresponse.ok(response);
    }

    public apiresponse<admindashboardresponse> getAdminDashboard() {
        long totalUsers = accountRepository.count();
        long candidates = 0;                               
        long recruiters = 0;
        long companies = 0;
        long pendingVerifications = companyRepository.countByStatus("PENDING");
        long verifiedCompanies = companyRepository.countByStatus("VERIFIED");
        long activeJobs = jobRepository.countActiveVerifiedJobs();
        long totalApplications = 0;                             
        long reportedPosts = 0;                                
        long reportedUsers = 0;                                

        var response = new admindashboardresponse(
                totalUsers,
                candidates,
                recruiters,
                companies,
                pendingVerifications,
                verifiedCompanies,
                activeJobs,
                totalApplications,
                reportedPosts,
                reportedUsers,
                Map.of("dailyActiveUsers", 0L, "weeklyActiveUsers", 0L, "monthlyActiveUsers", 0L)
        );

        return apiresponse.ok(response);
    }

    public apiresponse<profilesviewanalyticsresponse> getProfileViewAnalytics(UUID userId, String period) {
                                                                
        return apiresponse.ok(new profilesviewanalyticsresponse(
                Map.of("totalViews", 0L, "uniqueVisitors", 0L, "viewsBySource", Map.of()),
                List.of()
        ));
    }

    public apiresponse<postanalyticsresponse> getPostAnalytics(UUID postId, UUID userId) {
                                                                       
        return apiresponse.ok(new postanalyticsresponse(
                0L, 0L, 0L, 0L, 0.0
        ));
    }

    public apiresponse<jobanalyticsresponse> getJobAnalytics(UUID jobId, UUID userId) {
        var jobOpt = jobRepository.findById(jobId);
        if (jobOpt.isEmpty()) {
            return apiresponse.error("Job not found");
        }

        var applications = applicationRepository.findByJobId(jobId, org.springframework.data.domain.PageRequest.of(0, 1000));
        var byStatus = applications.getContent().stream()
                .collect(Collectors.groupingBy(jobapplication::getStatus, Collectors.counting()));

        return apiresponse.ok(new jobanalyticsresponse(
                applications.getTotalElements(),
                byStatus.getOrDefault("APPLIED", 0L),
                byStatus.getOrDefault("UNDER_REVIEW", 0L),
                byStatus.getOrDefault("SHORTLISTED", 0L),
                byStatus.getOrDefault("INTERVIEW", 0L),
                byStatus.getOrDefault("SELECTED", 0L),
                byStatus.getOrDefault("REJECTED", 0L),
                byStatus.getOrDefault("WITHDRAWN", 0L)
        ));
    }

    private int calculateProfileCompletion(com.omseek.auth.account account) {
        int score = 0;
        if (account.getFullName() != null && !account.getFullName().isBlank()) score += 10;
        if (account.getHeadline() != null && !account.getHeadline().isBlank()) score += 10;
        if (account.getAbout() != null && !account.getAbout().isBlank()) score += 15;
        if (account.getLocation() != null && !account.getLocation().isBlank()) score += 10;
        if (account.getProfilePictureId() != null) score += 15;
        if (account.getCoverImageId() != null) score += 5;
                                  
        return Math.min(100, score);
    }

    public record candidatedashboardresponse(
            String fullName,
            String headline,
            int profileCompletion,
            long activeApplications,
            long savedJobs,
            long profileViews,
            long connectionRequests,
            long suggestedConnections,
            List<recentpostresponse> recentPosts
    ) {}

    public record recentpostresponse(
            UUID id,
            String contentPreview,
            Instant createdAt
    ) {}

    public record recruiterdashboardresponse(
            long activeJobs,
            long totalApplications,
            long activeApplications,
            long shortlisted,
            long interviews,
            long selected,
            long rejected
    ) {}

    public record companydashboardresponse(
            String companyName,
            String status,
            long activeJobs,
            long totalApplications,
            long followers,
            long posts,
            double engagementRate
    ) {}

    public record admindashboardresponse(
            long totalUsers,
            long candidates,
            long recruiters,
            long companies,
            long pendingVerifications,
            long verifiedCompanies,
            long activeJobs,
            long totalApplications,
            long reportedPosts,
            long reportedUsers,
            Map<String, Long> platformActivity
    ) {}

    public record profilesviewanalyticsresponse(
            Map<String, Object> summary,
            List<Map<String, Object>> timeline
    ) {}

    public record postanalyticsresponse(
            long views,
            long likes,
            long comments,
            long reposts,
            double engagementRate
    ) {}

    public record jobanalyticsresponse(
            long totalApplications,
            long applied,
            long underReview,
            long shortlisted,
            long interview,
            long selected,
            long rejected,
            long withdrawn
    ) {}
}