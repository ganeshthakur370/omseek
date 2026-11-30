package com.omseek.account;

import com.omseek.common.apiresponse;
import com.omseek.auth.accountrepository;
import com.omseek.common.auditservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class accountservice {

    private final accountrepository accountRepository;
    private final auditservice auditService;

    public accountservice(accountrepository accountRepository, auditservice auditService) {
        this.accountRepository = accountRepository;
        this.auditService = auditService;
    }

    public apiresponse<accountdto> getAccount(UUID userId) {
        var acct = accountRepository.findById(userId);
        if (acct.isEmpty() || acct.get().getDeletedAt() != null) {
            return apiresponse.error("Account not found");
        }
        return apiresponse.ok(toDto(acct.get()));
    }

    @Transactional
    public apiresponse<accountdto> updateAccount(UUID userId, accountcontroller.updatedto request,
                                                  HttpServletRequest httpRequest) {
        var acctOpt = accountRepository.findById(userId);
        if (acctOpt.isEmpty() || acctOpt.get().getDeletedAt() != null) {
            return apiresponse.error("Account not found");
        }

        var acct = acctOpt.get();
        acct.setFullName(request.fullName());
        acct.setHeadline(request.headline());
        acct.setAbout(request.about());
        acct.setLocation(request.location());
        acct.setPhone(request.phone());
        acct.setWebsite(request.website());
        acct.setGithubUrl(request.githubUrl());
        acct.setPortfolioUrl(request.portfolioUrl());
        acct.setProfileSlug(request.profileSlug());

        accountRepository.save(acct);

        auditService.log(userId, "UPDATE_ACCOUNT", "account", userId,
                null, Map.of("updatedAt", Instant.now()), httpRequest);

        return apiresponse.ok(toDto(acct), "Account updated successfully");
    }

    @Transactional
    public apiresponse<Void> deleteAccount(UUID userId, HttpServletRequest httpRequest) {
        var acctOpt = accountRepository.findById(userId);
        if (acctOpt.isEmpty()) {
            return apiresponse.error("Account not found");
        }

        var acct = acctOpt.get();
        acct.setDeletedAt(Instant.now());
        accountRepository.save(acct);

        auditService.log(userId, "DELETE_ACCOUNT", "account", userId,
                null, null, httpRequest);

        return apiresponse.ok(null, "Account deleted successfully");
    }

    private accountdto toDto(com.omseek.auth.account acct) {
        return new accountdto(
                acct.getId(), acct.getEmail(), acct.getFullName(),
                acct.getHeadline(), acct.getAbout(), acct.getLocation(),
                acct.getPhone(), acct.getWebsite(), acct.getGithubUrl(),
                acct.getPortfolioUrl(), acct.getProfileSlug(),
                acct.isEmailVerified(), acct.getStatus(),
                acct.getCreatedAt() != null ? acct.getCreatedAt().toString() : null
        );
    }

    public record accountdto(
            UUID id,
            String email,
            String fullName,
            String headline,
            String about,
            String location,
            String phone,
            String website,
            String githubUrl,
            String portfolioUrl,
            String profileSlug,
            boolean emailVerified,
            String status,
            String createdAt
    ) {}
}
