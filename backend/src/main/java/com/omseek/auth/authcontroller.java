package com.omseek.auth;

import com.omseek.config.omseekproperties;
import com.omseek.common.apiresponse;
import com.omseek.company.companyrepository;
import com.omseek.company.companymember;
import com.omseek.company.companymemberrepository;
import com.omseek.company.companyverificationdocument;
import com.omseek.company.companyverificationdocumentrepository;
import com.omseek.media.mediaservice;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.CookieValue;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
public class authcontroller {

    private final authservice authService;
    private final omseekproperties properties;
    private final accountrepository accountRepository;
    private final companyrepository companyRepository;
    private final companymemberrepository companyMemberRepository;
    private final companyverificationdocumentrepository documentRepository;
    private final mediaservice mediaService;

    public authcontroller(authservice authService, omseekproperties properties,
                          accountrepository accountRepository, companyrepository companyRepository,
                          companymemberrepository companyMemberRepository,
                          companyverificationdocumentrepository documentRepository,
                          mediaservice mediaService) {
        this.authService = authService;
        this.properties = properties;
        this.accountRepository = accountRepository;
        this.companyRepository = companyRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.documentRepository = documentRepository;
        this.mediaService = mediaService;
    }

    @PostMapping("/login")
    public ResponseEntity<apiresponse<authservice.logindata>> login(
            @Valid @RequestBody loginrequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        var response = authService.login(request.email(), request.password(), request.rememberMe(), httpRequest);

        if (response.success() && response.data() != null) {
            var data = response.data();
            var refreshCookie = ResponseCookie.from("refreshToken", data.refreshToken())
                    .httpOnly(true)
                    .secure(httpRequest.isSecure())
                    .sameSite("Strict")
                    .path("/om/v1/auth")
                    .maxAge(properties.getJwtRefreshTokenTtlDays() * 86400L)
                    .build();
            httpResponse.addHeader("Set-Cookie", refreshCookie.toString());

            return ResponseEntity.ok()
                    .header("X-CSRF-Token", data.csrfToken())
                    .body(apiresponse.ok(data, response.message()));
        }

        return ResponseEntity.status(response.success() ? 200 : 401).body(response);
    }

    @PostMapping("/register/candidate")
    public ResponseEntity<apiresponse<Void>> registerCandidate(
            @Valid @RequestBody authservice.candidateregistrationrequest request,
            HttpServletRequest httpRequest) {
        var response = authService.registerCandidate(request, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PostMapping("/register/recruiter")
    public ResponseEntity<apiresponse<Void>> registerRecruiter(
            @Valid @RequestBody authservice.recruiterregistrationrequest request,
            HttpServletRequest httpRequest) {
        var response = authService.registerRecruiter(request, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PostMapping(value = "/register/company", consumes = "multipart/form-data")
    public ResponseEntity<apiresponse<Void>> registerCompany(
            @Valid @ModelAttribute authservice.companyregistrationrequest request,
            @RequestParam(value = "logo", required = false) MultipartFile logo,
            @RequestParam(value = "documents", required = false) List<MultipartFile> documents,
            HttpServletRequest httpRequest) {
        boolean hasUploads = (logo != null && !logo.isEmpty()) || (documents != null && documents.stream().anyMatch(file -> !file.isEmpty()));
        boolean hasPrivateDocuments = documents != null && documents.stream().anyMatch(file -> file != null && !file.isEmpty());
        if (hasUploads && !mediaService.isStorageConfigured()) {
            return ResponseEntity.status(503).body(apiresponse.error("File storage is not configured"));
        }
        if (hasPrivateDocuments && !mediaService.isPrivateStorageConfigured()) {
            return ResponseEntity.status(503).body(apiresponse.error("Private file storage is not configured"));
        }
        var response = authService.registerCompany(request, httpRequest);
        if (!response.success()) return ResponseEntity.badRequest().body(response);

        var account = accountRepository.findByEmail(request.officialEmail().toLowerCase()).orElse(null);
        if (account == null) return ResponseEntity.status(500).body(apiresponse.error("Company account was created but could not be loaded"));

        var companyRecord = companyRepository.findByOfficialEmail(request.officialEmail().toLowerCase()).orElseGet(com.omseek.company.company::new);
        companyRecord.setName(request.companyName().trim());
        companyRecord.setOfficialEmail(request.officialEmail().trim().toLowerCase());
        companyRecord.setWebsite(request.website());
        companyRecord.setIndustry(request.industry());
        companyRecord.setDescription(request.description());
        companyRecord.setHeadquarters(request.headquarters());
        companyRecord.setSize(request.size());
        companyRecord.setStatus("PENDING");
        String emailDomain = request.officialEmail().substring(request.officialEmail().lastIndexOf('@') + 1);
        String websiteHost = request.website() == null ? "" : request.website().replaceFirst("^https?://", "").split("[/ :]", 2)[0];
        companyRecord.setEmailDomainMismatch(!emailDomain.equalsIgnoreCase(websiteHost));
        companyRepository.save(companyRecord);

        if (!companyMemberRepository.existsByCompanyIdAndUserId(companyRecord.getId(), account.getId())) {
            var member = new companymember();
            member.setCompanyId(companyRecord.getId());
            member.setUserId(account.getId());
            member.setMemberRole("ADMIN");
            member.setStatus("ACTIVE");
            member.setJoinedAt(java.time.Instant.now());
            companyMemberRepository.save(member);
        }

        if (logo != null && !logo.isEmpty()) {
            var upload = mediaService.upload(logo, "PUBLIC", "COMPANY", companyRecord.getId(), account.getId(), httpRequest);
            if (!upload.success() || upload.data() == null) return ResponseEntity.status(400).body(apiresponse.error("Company registered, but logo upload failed: " + upload.message()));
            companyRecord.setLogoId(upload.data().id());
            companyRepository.save(companyRecord);
        }

        if (documents != null) {
            for (MultipartFile document : documents) {
                if (document == null || document.isEmpty()) continue;
                var upload = mediaService.upload(document, "PRIVATE", "COMPANY", companyRecord.getId(), account.getId(), httpRequest);
                if (!upload.success() || upload.data() == null) return ResponseEntity.status(400).body(apiresponse.error("Company registered, but a document upload failed: " + upload.message()));
                var verificationDocument = new companyverificationdocument();
                verificationDocument.setCompanyId(companyRecord.getId());
                verificationDocument.setFileId(upload.data().id());
                verificationDocument.setDocumentType("REGISTRATION_DOCUMENT");
                verificationDocument.setUploadedBy(account.getId());
                documentRepository.save(verificationDocument);
            }
        }
        return ResponseEntity.status(201).body(response);
    }

    @PostMapping("/verify-email")
    public ResponseEntity<apiresponse<Void>> verifyEmail(
            @Valid @RequestBody verifyemailrequest request,
            HttpServletRequest httpRequest) {
        var response = authService.verifyEmail(request.token(), httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<apiresponse<Void>> resendVerification(
            @Valid @RequestBody resendverificationrequest request,
            HttpServletRequest httpRequest) {
        var response = authService.resendVerification(request.email(), httpRequest);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<apiresponse<Void>> forgotPassword(
            @Valid @RequestBody forgotpasswordrequest request,
            HttpServletRequest httpRequest) {
        var response = authService.forgotPassword(request.email(), httpRequest);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/validate-reset-token")
    public ResponseEntity<apiresponse<Void>> validateResetToken(
            @Valid @RequestBody validateresettokenrequest request) {
        var response = authService.validateResetToken(request.token());
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<apiresponse<Void>> resetPassword(
            @Valid @RequestBody resetpasswordrequest request,
            HttpServletRequest httpRequest) {
        var response = authService.resetPassword(request.token(), request.password(), httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/change-password")
    public ResponseEntity<apiresponse<Void>> changePassword(
            @Valid @RequestBody changepasswordrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = authService.changePassword(userId, request.currentPassword(), request.newPassword(), httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<apiresponse<authservice.refreshtokenresponse>> refresh(
            @RequestHeader("X-CSRF-Token") String csrfToken,
            @RequestHeader("Origin") String origin,
            @CookieValue("refreshToken") String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        if (!origin.equals(properties.getFrontendUrl())) {
            return ResponseEntity.status(403).body(apiresponse.error("Invalid origin"));
        }

        var jwtService = new com.omseek.auth.jwtservice(
                properties.getJwtSecret(), properties.getRefreshTokenSecret(),
                properties.getJwtAccessTokenTtlMinutes(), properties.getJwtRefreshTokenTtlDays(),
                properties.getJwtRefreshTokenRememberTtlDays()
        );
        jwtService.init();

        UUID userId;
        UUID familyId;
        try {
            var claims = jwtService.parseRefreshToken(refreshToken).getPayload();
            userId = UUID.fromString(claims.getSubject());
            familyId = UUID.fromString(claims.get("familyId", String.class));
        } catch (Exception e) {
            return ResponseEntity.status(401).body(apiresponse.error("Invalid refresh token"));
        }

        var tokenHash = hashToken(refreshToken);
        var response = authService.refresh(userId, familyId, tokenHash, false, httpRequest);

        if (response.success() && response.data() != null) {
            var data = response.data();
            var refreshCookie = ResponseCookie.from("refreshToken", data.refreshToken())
                    .httpOnly(true)
                    .secure(httpRequest.isSecure())
                    .sameSite("Strict")
                    .path("/om/v1/auth")
                    .maxAge(properties.getJwtRefreshTokenTtlDays() * 86400L)
                    .build();
            httpResponse.addHeader("Set-Cookie", refreshCookie.toString());

            return ResponseEntity.ok()
                    .header("X-CSRF-Token", data.csrfToken())
                    .body(apiresponse.ok(data, response.message()));
        }

        return ResponseEntity.status(response.success() ? 200 : 401).body(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<apiresponse<Void>> logout(
            @RequestHeader("X-CSRF-Token") String csrfToken,
            @RequestHeader("Origin") String origin,
            @CookieValue("refreshToken") String refreshToken,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        if (!origin.equals(properties.getFrontendUrl())) {
            return ResponseEntity.status(403).body(apiresponse.error("Invalid origin"));
        }

        var jwtService = new com.omseek.auth.jwtservice(
                properties.getJwtSecret(), properties.getRefreshTokenSecret(),
                properties.getJwtAccessTokenTtlMinutes(), properties.getJwtRefreshTokenTtlDays(),
                properties.getJwtRefreshTokenRememberTtlDays()
        );
        jwtService.init();

        UUID familyId;
        try {
            var claims = jwtService.parseRefreshToken(refreshToken).getPayload();
            familyId = UUID.fromString(claims.get("familyId", String.class));
        } catch (Exception e) {
            return ResponseEntity.ok(apiresponse.ok(null, "Logged out"));
        }

        var response = authService.logout(userId, familyId, httpRequest);

        var expiredCookie = ResponseCookie.from("refreshToken", "")
                .httpOnly(true)
                .secure(httpRequest.isSecure())
                .sameSite("Strict")
                .path("/om/v1/auth")
                .maxAge(0)
                .build();
        httpResponse.addHeader("Set-Cookie", expiredCookie.toString());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/select-role")
    public ResponseEntity<apiresponse<authservice.roleselectionresponse>> selectRole(
            @Valid @RequestBody roleselectionrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = authService.selectRole(userId, request.role(), httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/me")
    public ResponseEntity<apiresponse<authservice.userinforesponse>> getMe(
            @AuthenticationPrincipal UUID userId) {
        var response = authService.getUserInfo(userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @GetMapping("/google")
    public ResponseEntity<Void> googleLogin() {
        return ResponseEntity.status(302).header("Location", "/om/v1/oauth2/authorization/google").build();
    }

    private String hashToken(String token) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            var hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            var hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public record loginrequest(String email, String password, boolean rememberMe) {}
    public record verifyemailrequest(String token) {}
    public record resendverificationrequest(String email) {}
    public record forgotpasswordrequest(String email) {}
    public record validateresettokenrequest(String token) {}
    public record resetpasswordrequest(String token, String password) {}
    public record changepasswordrequest(String currentPassword, String newPassword) {}
    public record roleselectionrequest(String role) {}
}