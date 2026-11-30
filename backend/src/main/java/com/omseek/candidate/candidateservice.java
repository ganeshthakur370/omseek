package com.omseek.candidate;

import com.omseek.auth.accountrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class candidateservice {

    private final candidaterepository candidateRepository;
    private final accountrepository accountRepository;
    private final auditservice auditService;

    public candidateservice(candidaterepository candidateRepository,
                            accountrepository accountRepository,
                            auditservice auditService) {
        this.candidateRepository = candidateRepository;
        this.accountRepository = accountRepository;
        this.auditService = auditService;
    }

    public apiresponse<candidatedto> getProfile(UUID userId) {
        var candidateOpt = candidateRepository.findByUserId(userId);
        if (candidateOpt.isEmpty()) {
            return apiresponse.error("Candidate profile not found");
        }
        return apiresponse.ok(toDto(candidateOpt.get()));
    }

    @Transactional
    public apiresponse<candidatedto> createOrUpdateProfile(UUID userId, candidatecontroller.createdto request,
                                                           HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Account not found");
        }

        var candidateOpt = candidateRepository.findByUserId(userId);
        var candidate = candidateOpt.orElseGet(() -> {
            var c = new candidate();
            c.setUserId(userId);
            return c;
        });

        candidate.setHeadline(request.headline());
        candidate.setAbout(request.about());
        candidate.setLocation(request.location());
        candidate.setSkills(request.skills());
        candidate.setExperience(request.experience());
        candidate.setEducation(request.education());
        candidate.setPortfolioUrl(request.portfolioUrl());
        candidate.setGithubUrl(request.githubUrl());
        candidate.setLinkedinUrl(request.linkedinUrl());
        candidate.setResumeUrl(request.resumeUrl());

        candidateRepository.save(candidate);

        auditService.log(userId, "UPDATE_CANDIDATE_PROFILE", "candidate", candidate.getId(),
                null, Map.of("updatedAt", Instant.now()), httpRequest);

        return apiresponse.ok(toDto(candidate), "Candidate profile saved");
    }

    public apiresponse<candidatedto> getPublicProfile(UUID userId) {
        var candidateOpt = candidateRepository.findByUserId(userId);
        if (candidateOpt.isEmpty()) {
            return apiresponse.error("Candidate profile not found");
        }
        return apiresponse.ok(toDto(candidateOpt.get()));
    }

    private candidatedto toDto(candidate c) {
        return new candidatedto(
                c.getId(), c.getUserId(), c.getHeadline(), c.getAbout(), c.getLocation(),
                c.getSkills(), c.getExperience(), c.getEducation(), c.getPortfolioUrl(),
                c.getGithubUrl(), c.getLinkedinUrl(), c.getResumeUrl(),
                c.getCreatedAt() != null ? c.getCreatedAt().toString() : null
        );
    }

    public record candidatedto(
            UUID id,
            UUID userId,
            String headline,
            String about,
            String location,
            String skills,
            String experience,
            String education,
            String portfolioUrl,
            String githubUrl,
            String linkedinUrl,
            String resumeUrl,
            String createdAt
    ) {}
}
