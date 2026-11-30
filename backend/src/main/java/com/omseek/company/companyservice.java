package com.omseek.company;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.auth.userrole;
import com.omseek.auth.userrolerepository;
import com.omseek.recruiter.recruiterrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import com.omseek.media.mediafilerepository;
import com.omseek.media.mediaservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class companyservice {

    private final companyrepository companyRepository;
    private final companymemberrepository memberRepository;
    private final companyverificationdocumentrepository docRepository;
    private final accountrepository accountRepository;
    private final userrolerepository userRoleRepository;
    private final mediafilerepository mediaFileRepository;
    private final mediaservice mediaService;
    private final auditservice auditService;
    private final recruiterrepository recruiterRepository;

    public companyservice(companyrepository companyRepository,
                          companymemberrepository memberRepository,
                          companyverificationdocumentrepository docRepository,
                          accountrepository accountRepository,
                          userrolerepository userRoleRepository,
                          mediafilerepository mediaFileRepository,
                          mediaservice mediaService,
                          auditservice auditService,
                          recruiterrepository recruiterRepository) {
        this.companyRepository = companyRepository;
        this.memberRepository = memberRepository;
        this.docRepository = docRepository;
        this.accountRepository = accountRepository;
        this.userRoleRepository = userRoleRepository;
        this.mediaFileRepository = mediaFileRepository;
        this.mediaService = mediaService;
        this.auditService = auditService;
        this.recruiterRepository = recruiterRepository;
    }

    @Transactional
    public apiresponse<companyresponse> registerCompany(companyregistrationrequest request, UUID userId, HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Account not found");
        }

        var account = accountOpt.get();

        String emailDomain = extractDomain(request.officialEmail());
        String websiteDomain = extractDomain(request.website());
        boolean domainMismatch = !emailDomain.equalsIgnoreCase(websiteDomain);

        var company = new company();
        company.setName(request.name().trim());
        company.setOfficialEmail(request.officialEmail().trim().toLowerCase());
        company.setWebsite(request.website().trim());
        company.setIndustry(request.industry());
        company.setDescription(request.description().trim());
        company.setHeadquarters(request.headquarters().trim());
        company.setSize(request.size());
        company.setStatus("PENDING");
        company.setEmailDomainMismatch(domainMismatch);

        if (request.logoId() != null) {
            var logoOpt = mediaFileRepository.findById(request.logoId());
            if (logoOpt.isPresent() && "PUBLIC".equals(logoOpt.get().getFileCategory())) {
                company.setLogoId(request.logoId());
            }
        }

        companyRepository.save(company);

        var member = new companymember();
        member.setCompanyId(company.getId());
        member.setUserId(userId);
        member.setMemberRole("ADMIN");
        member.setStatus("ACTIVE");
        member.setJoinedAt(java.time.Instant.now());
        memberRepository.save(member);

        var role = new userrole();
        role.setUserId(userId);
        role.setRole("COMPANY_ADMIN");
        userRoleRepository.save(role);

        if (request.documentIds() != null) {
            for (UUID docId : request.documentIds()) {
                var docOpt = mediaFileRepository.findById(docId);
                if (docOpt.isPresent()) {
                    var doc = new companyverificationdocument();
                    doc.setCompanyId(company.getId());
                    doc.setFileId(docId);
                    doc.setDocumentType("VERIFICATION");
                    doc.setUploadedBy(userId);
                    docRepository.save(doc);
                }
            }
        }

        auditService.log(userId, "REGISTER_COMPANY", "company", company.getId(),
                null, Map.of("name", request.name(), "domainMismatch", domainMismatch), httpRequest);

        return apiresponse.ok(toCompanyResponse(company), "Company registered. Verification pending.");
    }

    public apiresponse<companyresponse> getMyCompany(UUID userId) {
        var memberships = memberRepository.findActiveByUserId(userId);
        var adminMembership = memberships.stream()
                .filter(m -> "ADMIN".equals(m.getMemberRole()))
                .findFirst();

        if (adminMembership.isEmpty()) {
            return apiresponse.error("You are not a company admin");
        }

        var companyOpt = companyRepository.findById(adminMembership.get().getCompanyId());
        if (companyOpt.isEmpty() || companyOpt.get().getDeletedAt() != null) {
            return apiresponse.error("Company not found");
        }

        return apiresponse.ok(toCompanyResponse(companyOpt.get()));
    }

    public apiresponse<companyresponse> getCompany(UUID companyId, UUID userId) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty() || companyOpt.get().getDeletedAt() != null) {
            return apiresponse.error("Company not found");
        }

        var company = companyOpt.get();
        return apiresponse.ok(toCompanyResponse(company));
    }

    public apiresponse<companyresponse> getPublicCompany(UUID companyId) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty() || companyOpt.get().getDeletedAt() != null) {
            return apiresponse.error("Company not found");
        }

        var company = companyOpt.get();
        if (!"VERIFIED".equals(company.getStatus())) {
            return apiresponse.error("Company not found");
        }

        return apiresponse.ok(toPublicCompanyResponse(company));
    }

    @Transactional
    public apiresponse<companyresponse> updateCompany(UUID companyId, companyupdaterequest request, UUID userId, HttpServletRequest httpRequest) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        var company = companyOpt.get();

        if (!isAdmin(userId, companyId)) {
            return apiresponse.error("Only company admins can update the company");
        }

        var oldValues = new java.util.HashMap<String, Object>();
        oldValues.put("name", company.getName());
        oldValues.put("description", company.getDescription());
        oldValues.put("website", company.getWebsite());
        oldValues.put("headquarters", company.getHeadquarters());
        oldValues.put("size", company.getSize());

        if (request.name() != null) company.setName(request.name().trim());
        if (request.description() != null) company.setDescription(request.description().trim());
        if (request.website() != null) company.setWebsite(request.website().trim());
        if (request.headquarters() != null) company.setHeadquarters(request.headquarters().trim());
        if (request.size() != null) company.setSize(request.size());
        if (request.logoId() != null) {
            var logoOpt = mediaFileRepository.findById(request.logoId());
            if (logoOpt.isPresent() && "PUBLIC".equals(logoOpt.get().getFileCategory())) {
                company.setLogoId(request.logoId());
            }
        }

        companyRepository.save(company);

        var newValues = new java.util.HashMap<String, Object>();
        newValues.put("name", company.getName());
        newValues.put("description", company.getDescription());
        newValues.put("website", company.getWebsite());
        newValues.put("headquarters", company.getHeadquarters());
        newValues.put("size", company.getSize());

        auditService.log(userId, "UPDATE_COMPANY", "company", companyId, oldValues, newValues, httpRequest);

        return apiresponse.ok(toCompanyResponse(company), "Company updated");
    }

    @Transactional
    public apiresponse<Void> addDocument(UUID companyId, UUID fileId, String documentType, UUID userId, HttpServletRequest httpRequest) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        if (!isAdmin(userId, companyId)) {
            return apiresponse.error("Only company admins can add documents");
        }

        var fileOpt = mediaFileRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            return apiresponse.error("File not found");
        }

        var doc = new companyverificationdocument();
        doc.setCompanyId(companyId);
        doc.setFileId(fileId);
        doc.setDocumentType(documentType);
        doc.setUploadedBy(userId);
        docRepository.save(doc);

        auditService.log(userId, "ADD_COMPANY_DOCUMENT", "company", companyId,
                null, Map.of("documentType", documentType), httpRequest);

        return apiresponse.ok(null, "Document added");
    }

    public apiresponse<List<companyverificationdocument>> getDocuments(UUID companyId, UUID userId) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        if (!isAdmin(userId, companyId)) {
            return apiresponse.error("Only company admins can view documents");
        }

        var docs = docRepository.findByCompanyId(companyId);
        return apiresponse.ok(docs);
    }

    public apiresponse<List<companymemberresponse>> getMembers(UUID companyId, UUID userId) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        if (!isAdmin(userId, companyId)) {
            return apiresponse.error("Only company admins can view members");
        }

        var members = memberRepository.findByCompanyId(companyId);
        var responses = members.stream().map(this::toMemberResponse).collect(Collectors.toList());
        return apiresponse.ok(responses);
    }

    @Transactional
    public apiresponse<companymemberresponse> inviteRecruiter(UUID companyId, recruiterviterequest request, UUID userId, HttpServletRequest httpRequest) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        if (!isAdmin(userId, companyId)) {
            return apiresponse.error("Only company admins can invite recruiters");
        }

        if (!"VERIFIED".equals(companyOpt.get().getStatus())) {
            return apiresponse.error("Company must be verified to invite recruiters");
        }

        var accountOpt = accountRepository.findByEmail(request.email().toLowerCase());
        if (accountOpt.isEmpty()) {
            return apiresponse.error("No account found with this email");
        }

        var account = accountOpt.get();
        if (account.isBlocked() || account.isSuspended()) {
            return apiresponse.error("Cannot invite blocked or suspended user");
        }

        if (memberRepository.existsByCompanyIdAndUserId(companyId, account.getId())) {
            return apiresponse.error("User is already a member of this company");
        }

        if (!userRoleRepository.existsByUserIdAndRole(account.getId(), "RECRUITER")) {
            return apiresponse.error("User does not have recruiter role");
        }

        var member = new companymember();
        member.setCompanyId(companyId);
        member.setUserId(account.getId());
        member.setMemberRole(request.memberRole() != null ? request.memberRole() : "RECRUITER");
        member.setStatus("PENDING");
        member.setInvitedBy(userId);
        memberRepository.save(member);

        auditService.log(userId, "INVITE_RECRUITER", "company", companyId,
                null, Map.of("invitedUserId", account.getId(), "memberRole", member.getMemberRole()), httpRequest);

        return apiresponse.ok(toMemberResponse(member), "Invitation sent");
    }

    @Transactional
    public apiresponse<companymemberresponse> approveMember(UUID companyId, UUID memberId, UUID userId, HttpServletRequest httpRequest) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        if (!isAdmin(userId, companyId)) {
            return apiresponse.error("Only company admins can approve members");
        }

        var memberOpt = memberRepository.findById(memberId);
        if (memberOpt.isEmpty() || !memberOpt.get().getCompanyId().equals(companyId)) {
            return apiresponse.error("Member not found");
        }

        var member = memberOpt.get();
        if (!"PENDING".equals(member.getStatus())) {
            return apiresponse.error("Member is not pending");
        }

        member.setStatus("ACTIVE");
        member.setJoinedAt(java.time.Instant.now());
        memberRepository.save(member);

        var recruiterProfile = recruiterRepository.findByUserId(member.getUserId()).orElse(null);
        if ("RECRUITER".equals(member.getMemberRole())) {
            if (recruiterProfile == null) {
                recruiterProfile = new com.omseek.recruiter.recruiter();
                recruiterProfile.setUserId(member.getUserId());
                recruiterProfile.setDesignation(accountRepository.findById(member.getUserId()).map(account::getHeadline).orElse("Recruiter"));
            }
            recruiterProfile.setCompanyId(companyId);
            recruiterProfile.setVerified(true);
            recruiterRepository.save(recruiterProfile);
        }

        auditService.log(userId, "APPROVE_RECRUITER", "company", companyId,
                Map.of("status", "PENDING"), Map.of("status", "ACTIVE", "recruiterVerified", recruiterProfile != null), httpRequest);

        return apiresponse.ok(toMemberResponse(member), "Member approved");
    }

    @Transactional
    public apiresponse<Void> removeMember(UUID companyId, UUID memberId, UUID userId, HttpServletRequest httpRequest) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        if (!isAdmin(userId, companyId)) {
            return apiresponse.error("Only company admins can remove members");
        }

        var memberOpt = memberRepository.findById(memberId);
        if (memberOpt.isEmpty() || !memberOpt.get().getCompanyId().equals(companyId)) {
            return apiresponse.error("Member not found");
        }

        var member = memberOpt.get();
        if ("ADMIN".equals(member.getMemberRole()) && member.getUserId().equals(userId)) {
            return apiresponse.error("Cannot remove yourself as admin");
        }

        member.setStatus("REMOVED");
        memberRepository.save(member);

        auditService.log(userId, "REMOVE_RECRUITER", "company", companyId,
                Map.of("status", member.getStatus()), Map.of("status", "REMOVED"), httpRequest);

        return apiresponse.ok(null, "Member removed");
    }

    public apiresponse<List<companyresponse>> searchCompanies(String query) {
        var companies = query != null && !query.isBlank()
                ? companyRepository.searchVerifiedByName(query)
                : companyRepository.findVerifiedCompanies();
        return apiresponse.ok(companies.stream().limit(20).map(this::toPublicCompanyResponse).collect(Collectors.toList()));
    }

    @Transactional
    public apiresponse<companyresponse> reviewCompany(UUID companyId, companyreviewrequest request, UUID userId, HttpServletRequest httpRequest) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty()) {
            return apiresponse.error("Company not found");
        }

        var company = companyOpt.get();
        var oldStatus = company.getStatus();

        if ("APPROVE".equals(request.action())) {
            company.setStatus("VERIFIED");
        } else if ("REJECT".equals(request.action())) {
            company.setStatus("REJECTED");
            company.setRejectionReason(request.reason());
        } else if ("REQUEST_INFO".equals(request.action())) {
            company.setStatus("INFO_REQUESTED");
        } else if ("SUSPEND".equals(request.action())) {
            company.setStatus("SUSPENDED");
        } else {
            return apiresponse.error("Invalid action");
        }

        companyRepository.save(company);

        auditService.log(userId, "REVIEW_COMPANY", "company", companyId,
                Map.of("status", oldStatus), Map.of("status", company.getStatus()), httpRequest);

        return apiresponse.ok(toCompanyResponse(company), "Company " + request.action().toLowerCase() + "d");
    }

    private boolean isAdmin(UUID userId, UUID companyId) {
        return memberRepository.findByCompanyIdAndUserId(companyId, userId)
                .map(m -> "ADMIN".equals(m.getMemberRole()) && "ACTIVE".equals(m.getStatus()))
                .orElse(false);
    }

    private String extractDomain(String urlOrEmail) {
        if (urlOrEmail == null) return "";
        if (urlOrEmail.contains("@")) {
            return urlOrEmail.substring(urlOrEmail.lastIndexOf("@") + 1).toLowerCase();
        }
        try {
            var uri = new java.net.URI(urlOrEmail);
            var host = uri.getHost();
            if (host != null) return host.toLowerCase().replace("www.", "");
        } catch (Exception e) {
                     
        }
        return "";
    }

    private companyresponse toCompanyResponse(company company) {
        return new companyresponse(
                company.getId(),
                company.getName(),
                company.getOfficialEmail(),
                company.getWebsite(),
                company.getIndustry(),
                company.getDescription(),
                company.getHeadquarters(),
                company.getSize(),
                company.getLogoId(),
                mediaService.getPublicFileUrl(company.getLogoId()),
                company.getStatus(),
                company.getRejectionReason(),
                company.isEmailDomainMismatch(),
                company.getCreatedAt(),
                company.getUpdatedAt()
        );
    }

    private companyresponse toPublicCompanyResponse(company company) {
        return new companyresponse(
                company.getId(),
                company.getName(),
                null,
                company.getWebsite(),
                company.getIndustry(),
                company.getDescription(),
                company.getHeadquarters(),
                company.getSize(),
                company.getLogoId(),
                mediaService.getPublicFileUrl(company.getLogoId()),
                company.getStatus(),
                null,
                false,
                company.getCreatedAt(),
                company.getUpdatedAt()
        );
    }

    private companymemberresponse toMemberResponse(companymember member) {
        var accountOpt = accountRepository.findById(member.getUserId());
        String name = accountOpt.map(account::getFullName).orElse("Unknown");
        String email = accountOpt.map(account::getEmail).orElse("Unknown");

        return new companymemberresponse(
                member.getId(),
                member.getCompanyId(),
                member.getUserId(),
                name,
                email,
                member.getMemberRole(),
                member.getStatus(),
                member.getInvitedBy(),
                accountOpt.map(account::getProfilePictureId).orElse(null),
                member.getJoinedAt(),
                member.getCreatedAt(),
                recruiterRepository.findByUserId(member.getUserId()).map(com.omseek.recruiter.recruiter::isVerified).orElse(false)
        );
    }

    public record companyregistrationrequest(
            String name,
            String officialEmail,
            String website,
            String industry,
            String description,
            String headquarters,
            String size,
            UUID logoId,
            UUID[] documentIds
    ) {}

    public record companyupdaterequest(
            String name,
            String description,
            String website,
            String headquarters,
            String size,
            UUID logoId
    ) {}

    public record recruiterviterequest(
            String email,
            String memberRole
    ) {}

    public record companyreviewrequest(
            String action,
            String reason
    ) {}

    public record companyresponse(
            UUID id,
            String name,
            String officialEmail,
            String website,
            String industry,
            String description,
            String headquarters,
            String size,
            UUID logoId,
            String logoUrl,
            String status,
            String rejectionReason,
            boolean emailDomainMismatch,
            java.time.Instant createdAt,
            java.time.Instant updatedAt
    ) {}

    public record companymemberresponse(
            UUID id,
            UUID companyId,
            UUID userId,
            String userName,
            String userEmail,
            String memberRole,
            String status,
            UUID invitedBy,
            UUID userProfilePictureId,
            java.time.Instant joinedAt,
            java.time.Instant createdAt,
            boolean recruiterVerified
    ) {}
}