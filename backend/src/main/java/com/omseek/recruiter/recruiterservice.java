package com.omseek.recruiter;

import com.omseek.auth.accountrepository;
import com.omseek.auth.userrolerepository;
import com.omseek.company.companymemberrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class recruiterservice {

    private final recruiterrepository recruiterRepository;
    private final accountrepository accountRepository;
    private final auditservice auditService;
    private final userrolerepository userRoleRepository;
    private final companymemberrepository companyMemberRepository;

    public recruiterservice(recruiterrepository recruiterRepository,
                            accountrepository accountRepository,
                            auditservice auditService,
                            userrolerepository userRoleRepository,
                            companymemberrepository companyMemberRepository) {
        this.recruiterRepository = recruiterRepository;
        this.accountRepository = accountRepository;
        this.auditService = auditService;
        this.userRoleRepository = userRoleRepository;
        this.companyMemberRepository = companyMemberRepository;
    }

    public apiresponse<recruitercontroller.recruiterdto> getProfile(UUID userId) {
        var recruiterOpt = recruiterRepository.findByUserId(userId);
        if (recruiterOpt.isEmpty()) {
            return apiresponse.error("Recruiter profile not found");
        }
        return apiresponse.ok(toDto(recruiterOpt.get()));
    }

    @Transactional
    public apiresponse<recruitercontroller.recruiterdto> createOrUpdateProfile(UUID userId, recruitercontroller.createdto request,
                                                           HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Account not found");
        }

        var recruiterOpt = recruiterRepository.findByUserId(userId);
        var recruiter = recruiterOpt.orElseGet(() -> {
            var r = new recruiter();
            r.setUserId(userId);
            return r;
        });

        recruiter.setCompanyId(request.companyId());
        recruiter.setDesignation(request.designation());
        recruiter.setDepartment(request.department());
        recruiter.setSkills(request.skills());
        recruiter.setExperience(request.experience());
        recruiter.setPortfolioUrl(request.portfolioUrl());
        recruiter.setLinkedinUrl(request.linkedinUrl());

        recruiterRepository.save(recruiter);

        auditService.log(userId, "UPDATE_RECRUITER_PROFILE", "recruiter", recruiter.getId(),
                null, Map.of("updatedAt", Instant.now()), httpRequest);

        return apiresponse.ok(toDto(recruiter), "Recruiter profile saved");
    }

    @Transactional
    public apiresponse<recruitercontroller.recruiterdto> setVerification(UUID adminUserId, UUID recruiterUserId, boolean verified,
                                                                           HttpServletRequest httpRequest) {
        boolean isPlatformAdmin = userRoleRepository.existsByUserIdAndRole(adminUserId, "ADMIN");
        boolean isCompanyAdmin = companyMemberRepository.findActiveByUserId(adminUserId).stream()
                .anyMatch(member -> "ADMIN".equals(member.getMemberRole())
                        && member.getCompanyId().equals(recruiterRepository.findByUserId(recruiterUserId)
                                .map(recruiter::getCompanyId).orElse(null)));
        if (!isPlatformAdmin && !isCompanyAdmin) {
            return apiresponse.error("Only a platform or company admin can verify recruiters");
        }

        var recruiter = recruiterRepository.findByUserId(recruiterUserId).orElse(null);
        if (recruiter == null) return apiresponse.error("Recruiter profile not found");
        recruiter.setVerified(verified);
        recruiterRepository.save(recruiter);
        auditService.log(adminUserId, verified ? "VERIFY_RECRUITER" : "UNVERIFY_RECRUITER",
                "recruiter", recruiter.getId(), null, Map.of("verified", verified), httpRequest);
        return apiresponse.ok(toDto(recruiter), verified ? "Recruiter verified" : "Recruiter verification removed");
    }

    public apiresponse<recruitercontroller.recruiterdto> getPublicProfile(UUID userId) {
        var recruiterOpt = recruiterRepository.findByUserId(userId);
        if (recruiterOpt.isEmpty()) {
            return apiresponse.error("Recruiter profile not found");
        }
        return apiresponse.ok(toDto(recruiterOpt.get()));
    }

    private recruitercontroller.recruiterdto toDto(recruiter r) {
        return new recruitercontroller.recruiterdto(
                r.getId(), r.getUserId(), r.getCompanyId(), r.getDesignation(),
                r.getDepartment(), r.getSkills(), r.getExperience(), r.getPortfolioUrl(),
                r.getLinkedinUrl(), r.isVerified(), r.getCreatedAt() != null ? r.getCreatedAt().toString() : null
        );
    }

}
