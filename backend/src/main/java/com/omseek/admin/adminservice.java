package com.omseek.admin;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.auth.userrole;
import com.omseek.auth.userrolerepository;
import com.omseek.company.company;
import com.omseek.company.companyrepository;
import com.omseek.job.jobrepository;
import com.omseek.post.post;
import com.omseek.post.postrepository;
import com.omseek.post.postreport;
import com.omseek.post.postreportrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class adminservice {

    private final accountrepository accountRepository;
    private final userrolerepository userRoleRepository;
    private final companyrepository companyRepository;
    private final jobrepository jobRepository;
    private final postrepository postRepository;
    private final postreportrepository reportRepository;
    private final auditservice auditService;

    public adminservice(accountrepository accountRepository,
                        userrolerepository userRoleRepository,
                        companyrepository companyRepository,
                        jobrepository jobRepository,
                        postrepository postRepository,
                        postreportrepository reportRepository,
                        auditservice auditService) {
        this.accountRepository = accountRepository;
        this.userRoleRepository = userRoleRepository;
        this.companyRepository = companyRepository;
        this.jobRepository = jobRepository;
        this.postRepository = postRepository;
        this.reportRepository = reportRepository;
        this.auditService = auditService;
    }

    public apiresponse<userlistresponse> listUsers(int page, int size, String role, String status) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("createdAt").descending());

        Page<account> users;
        if (role != null && !role.isBlank()) {
            var roleUsers = userRoleRepository.findByRole(role);
                Set<UUID> userIds = roleUsers.stream()
                    .map(roleUser -> ((userrole) roleUser).getUserId())
                    .collect(Collectors.toSet());
            users = accountRepository.findByIdInAndDeletedAtIsNull(userIds, pageable);
        } else if (status != null && !status.isBlank()) {
            List<account> statusUsers = accountRepository.findByStatus(status);
            int start = (int) Math.min(pageable.getOffset(), statusUsers.size());
            int end = Math.min(start + pageable.getPageSize(), statusUsers.size());
            users = new PageImpl<>(statusUsers.subList(start, end), pageable, statusUsers.size());
        } else {
            users = accountRepository.findAllByDeletedAtIsNull(pageable);
        }

        var responses = users.getContent().stream()
                .map(this::toUserSummary)
                .collect(Collectors.toList());

        return apiresponse.ok(new userlistresponse(responses, users.getNumber(), users.getSize(), users.getTotalElements(), users.getTotalPages()));
    }

    public apiresponse<usersummary> getUser(UUID userId) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("User not found");
        }

        var account = accountOpt.get();
        var roles = userRoleRepository.findRolesByUserId(account.getId());

        return apiresponse.ok(new usersummary(
                account.getId(),
                account.getEmail(),
                account.getFullName(),
                account.getHeadline(),
                account.getLocation(),
                roles,
                account.isEmailVerified(),
                account.isBlocked(),
                account.isSuspended(),
                account.getSuspensionReason(),
                account.getCreatedAt(),
                account.getLastLoginAt()
        ));
    }

    @Transactional
    public apiresponse<Void> suspendUser(UUID userId, String reason, UUID adminId, HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("User not found");
        }

        var account = accountOpt.get();
        Map<String, Object> oldValues = Map.of("blocked", account.isBlocked(), "suspended", account.isSuspended());

        account.setBlocked(true);
        account.setSuspended(true);
        account.setSuspensionReason(reason);
        accountRepository.save(account);

        auditService.log(adminId, "SUSPEND_USER", "account", userId,
                oldValues, Map.of("blocked", true, "suspended", true, "suspensionReason", reason), httpRequest);

        return apiresponse.ok(null, "User suspended");
    }

    @Transactional
    public apiresponse<Void> unsuspendUser(UUID userId, UUID adminId, HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("User not found");
        }

        var account = accountOpt.get();
        Map<String, Object> oldValues = Map.of("blocked", account.isBlocked(), "suspended", account.isSuspended());

        account.setBlocked(false);
        account.setSuspended(false);
        account.setSuspensionReason(null);
        accountRepository.save(account);

        auditService.log(adminId, "UNSUSPEND_USER", "account", userId,
                oldValues, Map.of("blocked", false, "suspended", false), httpRequest);

        return apiresponse.ok(null, "User unsuspended");
    }

    @Transactional
    public apiresponse<Void> blockUser(UUID userId, UUID adminId, HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("User not found");
        }

        var account = accountOpt.get();
        Map<String, Object> oldValues = Map.of("blocked", account.isBlocked());

        account.setBlocked(true);
        accountRepository.save(account);

        auditService.log(adminId, "BLOCK_USER_ADMIN", "account", userId,
                oldValues, Map.<String, Object>of("blocked", true), httpRequest);

        return apiresponse.ok(null, "User blocked");
    }

    @Transactional
    public apiresponse<Void> unblockUser(UUID userId, UUID adminId, HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("User not found");
        }

        var account = accountOpt.get();
        Map<String, Object> oldValues = Map.of("blocked", account.isBlocked());

        account.setBlocked(false);
        accountRepository.save(account);

        auditService.log(adminId, "UNBLOCK_USER_ADMIN", "account", userId,
                oldValues, Map.<String, Object>of("blocked", false), httpRequest);

        return apiresponse.ok(null, "User unblocked");
    }

    public apiresponse<postlistresponse> listReportedPosts(int page, int size, String status) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("createdAt").descending());

        Page<postreport> reports;
        if (status != null && !status.isBlank()) {
            reports = reportRepository.findByStatus(status, pageable);
        } else {
            reports = reportRepository.findAll(pageable);
        }

        var responses = reports.getContent().stream()
                .map(this::toReportSummary)
                .collect(Collectors.toList());

        return apiresponse.ok(new postlistresponse(responses, reports.getNumber(), reports.getSize(), reports.getTotalElements(), reports.getTotalPages()));
    }

    @Transactional
    public apiresponse<Void> reviewPostReport(UUID reportId, String action, UUID adminId, HttpServletRequest httpRequest) {
        var reportOpt = reportRepository.findById(reportId);
        if (reportOpt.isEmpty()) {
            return apiresponse.error("Report not found");
        }

        var report = reportOpt.get();
        var oldStatus = report.getStatus();

        if ("DISMISS".equals(action)) {
            report.setStatus("DISMISSED");
        } else if ("ACTION_TAKEN".equals(action)) {
            report.setStatus("ACTION_TAKEN");
            var postOpt = postRepository.findById(report.getPostId());
            if (postOpt.isPresent()) {
                var post = postOpt.get();
                post.setDeleted(true);
                postRepository.save(post);
            }
        } else {
            return apiresponse.error("Invalid action");
        }

        report.setReviewedBy(adminId);
        report.setReviewedAt(java.time.Instant.now());
        reportRepository.save(report);

        auditService.log(adminId, "REVIEW_POST_REPORT", "post_report", reportId,
                Map.of("status", oldStatus), Map.of("status", report.getStatus()), httpRequest);

        return apiresponse.ok(null, "Report " + action.toLowerCase().replace("_", " "));
    }

    public apiresponse<companylistresponse> listCompaniesForReview(int page, int size, String status) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("createdAt").descending());

        Page<company> companies;
        if (status != null && !status.isBlank()) {
            List<company> statusCompanies = companyRepository.findByStatus(status);
            int start = (int) Math.min(pageable.getOffset(), statusCompanies.size());
            int end = Math.min(start + pageable.getPageSize(), statusCompanies.size());
            companies = new PageImpl<>(statusCompanies.subList(start, end), pageable, statusCompanies.size());
        } else {
            companies = companyRepository.findAllByDeletedAtIsNull(pageable);
        }

        var responses = companies.getContent().stream()
                .map(this::toCompanySummary)
                .collect(Collectors.toList());

        return apiresponse.ok(new companylistresponse(responses, companies.getNumber(), companies.getSize(), companies.getTotalElements(), companies.getTotalPages()));
    }

    @Transactional
    public apiresponse<companyreviewresponse> reviewCompany(UUID companyId, companyreviewrequest request, UUID adminId, HttpServletRequest httpRequest) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        var company = companyOpt.get();
        var oldStatus = company.getStatus();

        switch (request.action()) {
            case "APPROVE" -> company.setStatus("VERIFIED");
            case "REJECT" -> {
                company.setStatus("REJECTED");
                company.setRejectionReason(request.reason());
            }
            case "REQUEST_INFO" -> company.setStatus("INFO_REQUESTED");
            case "SUSPEND" -> company.setStatus("SUSPENDED");
            default -> { return apiresponse.error("Invalid action"); }
        }

        companyRepository.save(company);

        auditService.log(adminId, "REVIEW_COMPANY_ADMIN", "company", companyId,
                Map.of("status", oldStatus), Map.of("status", company.getStatus()), httpRequest);

        return apiresponse.ok(new companyreviewresponse(
                company.getId(),
                company.getName(),
                company.getStatus(),
                company.getRejectionReason()
        ), "Company " + request.action().toLowerCase() + "d");
    }

    private usersummary toUserSummary(account account) {
        var roles = userRoleRepository.findRolesByUserId(account.getId());
        return new usersummary(
                account.getId(),
                account.getEmail(),
                account.getFullName(),
                account.getHeadline(),
                account.getLocation(),
                roles,
                account.isEmailVerified(),
                account.isBlocked(),
                account.isSuspended(),
                account.getSuspensionReason(),
                account.getCreatedAt(),
                account.getLastLoginAt()
        );
    }

    private postreportsummary toReportSummary(postreport report) {
        var postOpt = postRepository.findById(report.getPostId());
        var reporterOpt = accountRepository.findById(report.getReportedBy());

        return new postreportsummary(
                report.getId(),
                report.getPostId(),
                postOpt.map(post::getContent).orElse(null),
                report.getReportedBy(),
                reporterOpt.map(account::getFullName).orElse(null),
                report.getReason(),
                report.getStatus(),
                report.getCreatedAt()
        );
    }

    private companyreviewsummary toCompanySummary(company company) {
        return new companyreviewsummary(
                company.getId(),
                company.getName(),
                company.getOfficialEmail(),
                company.getStatus(),
                company.getRejectionReason(),
                company.isEmailDomainMismatch(),
                company.getCreatedAt()
        );
    }

    public record userlistresponse(
            List<usersummary> users,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record usersummary(
            UUID id,
            String email,
            String fullName,
            String headline,
            String location,
            List<String> roles,
            boolean emailVerified,
            boolean blocked,
            boolean suspended,
            String suspensionReason,
            java.time.Instant createdAt,
            java.time.Instant lastLoginAt
    ) {}

    public record postlistresponse(
            List<postreportsummary> reports,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record postreportsummary(
            UUID id,
            UUID postId,
            String postContent,
            UUID reportedBy,
            String reporterName,
            String reason,
            String status,
            java.time.Instant createdAt
    ) {}

    public record companylistresponse(
            List<companyreviewsummary> companies,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record companyreviewsummary(
            UUID id,
            String name,
            String officialEmail,
            String status,
            String rejectionReason,
            boolean emailDomainMismatch,
            java.time.Instant createdAt
    ) {}

    public record companyreviewrequest(
            String action,
            String reason
    ) {}

    public record companyreviewresponse(
            UUID id,
            String name,
            String status,
            String rejectionReason
    ) {}
}