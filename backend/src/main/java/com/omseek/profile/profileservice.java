package com.omseek.profile;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import com.omseek.media.mediaservice;
import com.omseek.connection.connectionrepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class profileservice {

    private final accountrepository accountRepository;
    private final profilesectionrepository sectionRepository;
    private final mediaservice mediaService;
    private final auditservice auditService;
    private final connectionrepository connectionRepository;

    public profileservice(accountrepository accountRepository,
                          profilesectionrepository sectionRepository,
                          mediaservice mediaService,
                          auditservice auditService,
                          connectionrepository connectionRepository) {
        this.accountRepository = accountRepository;
        this.sectionRepository = sectionRepository;
        this.mediaService = mediaService;
        this.auditService = auditService;
        this.connectionRepository = connectionRepository;
    }

    public apiresponse<profileresponse> getProfile(UUID userId, UUID viewerId) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty() || accountOpt.get().getDeletedAt() != null) {
            return apiresponse.error("Profile not found");
        }

        var account = accountOpt.get();

        if (!canViewProfile(account, viewerId)) {
            return apiresponse.error("Profile not found");
        }

        var sections = getVisibleSections(account.getId(), viewerId);

        var response = new profileresponse(
                account.getId(),
                account.getFullName(),
                account.getHeadline(),
                account.getAbout(),
                account.getLocation(),
                account.getPhone(),
                account.getWebsite(),
                account.getGithubUrl(),
                account.getPortfolioUrl(),
                account.getProfilePictureId(),
                account.getCoverImageId(),
                mediaService.getPublicFileUrl(account.getProfilePictureId()),
                mediaService.getPublicFileUrl(account.getCoverImageId()),
                account.getProfileSlug(),
                account.isEmailVerified(),
                sections,
                calculateCompletion(account, sections),
                connectionCount(account.getId())
        );

        return apiresponse.ok(response);
    }

    public apiresponse<profileresponse> getPublicProfile(String slug) {
        var accountOpt = accountRepository.findActiveByProfileSlug(slug);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Profile not found");
        }

        var account = accountOpt.get();
        var sections = sectionRepository.findPublicByUserId(account.getId());

        var response = new profileresponse(
                account.getId(),
                account.getFullName(),
                account.getHeadline(),
                account.getAbout(),
                account.getLocation(),
                null,
                account.getWebsite(),
                account.getGithubUrl(),
                account.getPortfolioUrl(),
                account.getProfilePictureId(),
                account.getCoverImageId(),
                mediaService.getPublicFileUrl(account.getProfilePictureId()),
                mediaService.getPublicFileUrl(account.getCoverImageId()),
                account.getProfileSlug(),
                account.isEmailVerified(),
                sections.stream().map(this::toSectionResponse).collect(Collectors.toList()),
                calculateCompletion(account, sections),
                connectionCount(account.getId())
        );

        return apiresponse.ok(response);
    }

    @Transactional
    public apiresponse<profileresponse> updateProfile(UUID userId, profilerequest request, HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Profile not found");
        }

        var account = accountOpt.get();
        var oldValues = profileAuditValues(account);

        if (request.fullName() != null) account.setFullName(request.fullName());
        if (request.headline() != null) account.setHeadline(request.headline());
        if (request.about() != null) account.setAbout(request.about());
        if (request.location() != null) account.setLocation(request.location());
        if (request.phone() != null) account.setPhone(request.phone());
        if (request.website() != null) account.setWebsite(request.website());
        if (request.githubUrl() != null) account.setGithubUrl(request.githubUrl());
        if (request.portfolioUrl() != null) account.setPortfolioUrl(request.portfolioUrl());
        if (request.profilePictureId() != null) account.setProfilePictureId(request.profilePictureId());
        if (request.coverImageId() != null) account.setCoverImageId(request.coverImageId());

        accountRepository.save(account);

        var newValues = profileAuditValues(account);

        auditService.log(userId, "UPDATE_PROFILE", "account", userId, oldValues, newValues, httpRequest);

        var sections = getVisibleSections(userId, userId);
        return apiresponse.ok(new profileresponse(
                account.getId(),
                account.getFullName(),
                account.getHeadline(),
                account.getAbout(),
                account.getLocation(),
                account.getPhone(),
                account.getWebsite(),
                account.getGithubUrl(),
                account.getPortfolioUrl(),
                account.getProfilePictureId(),
                account.getCoverImageId(),
                mediaService.getPublicFileUrl(account.getProfilePictureId()),
                mediaService.getPublicFileUrl(account.getCoverImageId()),
                account.getProfileSlug(),
                account.isEmailVerified(),
                sections,
                calculateCompletion(account, sections),
                connectionCount(account.getId())
        ), "Profile updated");
    }

    @Transactional
    public apiresponse<profilesectionresponse> addSection(UUID userId, createsectionrequest request, HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("User not found");
        }

        var section = new profilesection();
        section.setUserId(userId);
        section.setSectionType(request.sectionType());
        section.setTitle(request.title());
        section.setDescription(request.description());
        section.setInstitution(request.institution());
        section.setStartDate(request.startDate());
        section.setEndDate(request.endDate());
        section.setCurrent(request.isCurrent() != null && request.isCurrent());
        section.setLocation(request.location());
        section.setGrade(request.grade());
        section.setFieldOfStudy(request.fieldOfStudy());
        section.setSkills(request.skills());
        section.setCertificateId(request.certificateId());
        section.setCredentialUrl(request.credentialUrl());
        section.setCredentialId(request.credentialId());
        section.setLicenseNumber(request.licenseNumber());
        section.setIssuingAuthority(request.issuingAuthority());
        section.setExpiryDate(request.expiryDate());
        section.setGithubUrl(request.githubUrl());
        section.setLiveUrl(request.liveUrl());
        section.setScreenshots(request.screenshots());
        section.setVisibility(request.visibility() != null ? request.visibility() : "PUBLIC");

        var maxOrder = sectionRepository.findByUserIdOrderByDisplayOrderAsc(userId).stream()
                .mapToInt(profilesection::getDisplayOrder)
                .max()
                .orElse(0);
        section.setDisplayOrder(maxOrder + 1);

        sectionRepository.save(section);

        auditService.log(userId, "ADD_PROFILE_SECTION", "profile_section", section.getId(),
                null, Map.of("sectionType", request.sectionType()), httpRequest);

        return apiresponse.ok(toSectionResponse(section), "Section added");
    }

    @Transactional
    public apiresponse<profilesectionresponse> updateSection(UUID userId, UUID sectionId, updatesectionrequest request, HttpServletRequest httpRequest) {
        var sectionOpt = sectionRepository.findById(sectionId);
        if (sectionOpt.isEmpty() || !sectionOpt.get().getUserId().equals(userId)) {
            return apiresponse.error("Section not found");
        }

        var section = sectionOpt.get();
        Map<String, Object> oldValues = new java.util.LinkedHashMap<>();
        oldValues.put("title", section.getTitle());
        oldValues.put("description", section.getDescription());
        oldValues.put("visibility", section.getVisibility());

        if (request.title() != null) section.setTitle(request.title());
        if (request.description() != null) section.setDescription(request.description());
        if (request.institution() != null) section.setInstitution(request.institution());
        if (request.startDate() != null) section.setStartDate(request.startDate());
        if (request.endDate() != null) section.setEndDate(request.endDate());
        if (request.isCurrent() != null) section.setCurrent(request.isCurrent());
        if (request.location() != null) section.setLocation(request.location());
        if (request.grade() != null) section.setGrade(request.grade());
        if (request.fieldOfStudy() != null) section.setFieldOfStudy(request.fieldOfStudy());
        if (request.skills() != null) section.setSkills(request.skills());
        if (request.certificateId() != null) section.setCertificateId(request.certificateId());
        if (request.credentialUrl() != null) section.setCredentialUrl(request.credentialUrl());
        if (request.credentialId() != null) section.setCredentialId(request.credentialId());
        if (request.licenseNumber() != null) section.setLicenseNumber(request.licenseNumber());
        if (request.issuingAuthority() != null) section.setIssuingAuthority(request.issuingAuthority());
        if (request.expiryDate() != null) section.setExpiryDate(request.expiryDate());
        if (request.githubUrl() != null) section.setGithubUrl(request.githubUrl());
        if (request.liveUrl() != null) section.setLiveUrl(request.liveUrl());
        if (request.screenshots() != null) section.setScreenshots(request.screenshots());
        if (request.visibility() != null) section.setVisibility(request.visibility());
        if (request.displayOrder() != null) section.setDisplayOrder(request.displayOrder());

        sectionRepository.save(section);

        Map<String, Object> newValues = new LinkedHashMap<>();

            newValues.put("title", section.getTitle());
            newValues.put("description", section.getDescription());
            newValues.put("visibility", section.getVisibility());
                    
        auditService.log(userId, "UPDATE_PROFILE_SECTION", "profile_section", section.getId(),
                oldValues, newValues, httpRequest);

        return apiresponse.ok(toSectionResponse(section), "Section updated");
    }

    @Transactional
    public apiresponse<Void> deleteSection(UUID userId, UUID sectionId, HttpServletRequest httpRequest) {
        var sectionOpt = sectionRepository.findById(sectionId);
        if (sectionOpt.isEmpty() || !sectionOpt.get().getUserId().equals(userId)) {
            return apiresponse.error("Section not found");
        }

        var section = sectionOpt.get();
        auditService.log(userId, "DELETE_PROFILE_SECTION", "profile_section", section.getId(),
                Map.of("sectionType", section.getSectionType()), null, httpRequest);

        sectionRepository.delete(section);
        return apiresponse.ok(null, "Section deleted");
    }

    @Transactional
    public apiresponse<Void> reorderSections(UUID userId, List<UUID> sectionIds, HttpServletRequest httpRequest) {
        var sections = sectionRepository.findByUserIdOrderByDisplayOrderAsc(userId);
        var sectionMap = sections.stream().collect(Collectors.toMap(profilesection::getId, s -> s));

        for (int i = 0; i < sectionIds.size(); i++) {
            var section = sectionMap.get(sectionIds.get(i));
            if (section != null) {
                section.setDisplayOrder(i);
            }
        }
        sectionRepository.saveAll(sections);

        return apiresponse.ok(null, "Sections reordered");
    }

    private int connectionCount(UUID userId) {
        return (int) connectionRepository.findByRequesterIdOrAddresseeIdAndStatus(userId, "ACCEPTED").stream()
                .map(connection -> connection.getRequesterId().equals(userId) ? connection.getAddresseeId() : connection.getRequesterId())
                .distinct().count();
    }

    private boolean canViewProfile(account account, UUID viewerId) {
        if (viewerId != null && account.getId().equals(viewerId)) return true;
                                                            
        return true;                                    
    }

    private List<profilesectionresponse> getVisibleSections(UUID userId, UUID viewerId) {
        var sections = sectionRepository.findByUserIdOrderByDisplayOrderAsc(userId);
        return sections.stream()
                .filter(s -> isSectionVisible(s, viewerId))
                .map(this::toSectionResponse)
                .collect(Collectors.toList());
    }

    private boolean isSectionVisible(profilesection section, UUID viewerId) {
        if (viewerId != null && section.getUserId().equals(viewerId)) return true;
        return "PUBLIC".equals(section.getVisibility());
    }

    private profilesectionresponse toSectionResponse(profilesection section) {
        return new profilesectionresponse(
                section.getId(),
                section.getSectionType(),
                section.getTitle(),
                section.getDescription(),
                section.getInstitution(),
                section.getStartDate(),
                section.getEndDate(),
                section.isCurrent(),
                section.getLocation(),
                section.getGrade(),
                section.getFieldOfStudy(),
                section.getSkills(),
                section.getCertificateId(),
                section.getCredentialUrl(),
                section.getCredentialId(),
                section.getLicenseNumber(),
                section.getIssuingAuthority(),
                section.getExpiryDate(),
                section.getGithubUrl(),
                section.getLiveUrl(),
                section.getScreenshots(),
                section.getVisibility(),
                section.getDisplayOrder()
        );
    }

   private int calculateCompletion(account account, List<?> sections) {
    int score = 0;

    if (account.getFullName() != null && !account.getFullName().isBlank()) {
        score += 10;
    }

    if (account.getHeadline() != null && !account.getHeadline().isBlank()) {
        score += 10;
    }

    if (account.getAbout() != null && !account.getAbout().isBlank()) {
        score += 15;
    }

    if (account.getLocation() != null && !account.getLocation().isBlank()) {
        score += 10;
    }

    if (account.getProfilePictureId() != null) {
        score += 15;
    }

    if (account.getCoverImageId() != null) {
        score += 5;
    }

    if (sections != null && !sections.isEmpty()) {
        score += 20;
    }

    if (sections != null && sections.size() >= 3) {
        score += 15;
    }

    return Math.min(100, score);
}


    private Map<String, Object> profileAuditValues(account account) {
        var values = new java.util.HashMap<String, Object>();
        values.put("fullName", account.getFullName());
        values.put("headline", account.getHeadline());
        values.put("about", account.getAbout());
        values.put("location", account.getLocation());
        values.put("phone", account.getPhone());
        values.put("website", account.getWebsite());
        values.put("githubUrl", account.getGithubUrl());
        values.put("portfolioUrl", account.getPortfolioUrl());
        return values;
    }

    public record profileresponse(
            UUID id,
            String fullName,
            String headline,
            String about,
            String location,
            String phone,
            String website,
            String githubUrl,
            String portfolioUrl,
            UUID profilePictureId,
            UUID coverImageId,
            String profilePictureUrl,
            String coverImageUrl,
            String profileSlug,
            boolean emailVerified,
            List<profilesectionresponse> sections,
            int completionPercentage,
            int connectionsCount
    ) {}

    public record profilerequest(
            String fullName,
            String headline,
            String about,
            String location,
            String phone,
            String website,
            String githubUrl,
            String portfolioUrl,
            UUID profilePictureId,
            UUID coverImageId
    ) {}

    public record createsectionrequest(
            String sectionType,
            String title,
            String description,
            String institution,
            java.time.LocalDate startDate,
            java.time.LocalDate endDate,
            Boolean isCurrent,
            String location,
            String grade,
            String fieldOfStudy,
            String skills,
            UUID certificateId,
            String credentialUrl,
            String credentialId,
            String licenseNumber,
            String issuingAuthority,
            java.time.LocalDate expiryDate,
            String githubUrl,
            String liveUrl,
            UUID[] screenshots,
            String visibility
    ) {}

    public record updatesectionrequest(
            String title,
            String description,
            String institution,
            java.time.LocalDate startDate,
            java.time.LocalDate endDate,
            Boolean isCurrent,
            String location,
            String grade,
            String fieldOfStudy,
            String skills,
            UUID certificateId,
            String credentialUrl,
            String credentialId,
            String licenseNumber,
            String issuingAuthority,
            java.time.LocalDate expiryDate,
            String githubUrl,
            String liveUrl,
            UUID[] screenshots,
            String visibility,
            Integer displayOrder
    ) {}

    public record profilesectionresponse(
            UUID id,
            String sectionType,
            String title,
            String description,
            String institution,
            java.time.LocalDate startDate,
            java.time.LocalDate endDate,
            boolean isCurrent,
            String location,
            String grade,
            String fieldOfStudy,
            String skills,
            UUID certificateId,
            String credentialUrl,
            String credentialId,
            String licenseNumber,
            String issuingAuthority,
            java.time.LocalDate expiryDate,
            String githubUrl,
            String liveUrl,
            UUID[] screenshots,
            String visibility,
            int displayOrder
    ) {}
}