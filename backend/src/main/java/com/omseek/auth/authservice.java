package com.omseek.auth;

import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import com.omseek.common.mailservice;
import com.omseek.common.ratelimitservice;
import com.omseek.config.omseekproperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class authservice implements UserDetailsService {

    private final accountrepository accountRepository;
    private final userrolerepository userRoleRepository;
    private final refreshtokenrepository refreshTokenRepository;
    private final emailverificationtokenrepository emailTokenRepository;
    private final passwordresettokenrepository passwordTokenRepository;
    private final jwtservice jwtService;
    private final omseekproperties properties;
    private final auditservice auditService;
    private final mailservice mailService;
    private final ratelimitservice rateLimitService;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    public authservice(accountrepository accountRepository,
                       userrolerepository userRoleRepository,
                       refreshtokenrepository refreshTokenRepository,
                       emailverificationtokenrepository emailTokenRepository,
                       passwordresettokenrepository passwordTokenRepository,
                       jwtservice jwtService,
                       omseekproperties properties,
                       auditservice auditService,
                       mailservice mailService,
                       ratelimitservice rateLimitService) {
        this.accountRepository = accountRepository;
        this.userRoleRepository = userRoleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.emailTokenRepository = emailTokenRepository;
        this.passwordTokenRepository = passwordTokenRepository;
        this.jwtService = jwtService;
        this.properties = properties;
        this.auditService = auditService;
        this.mailService = mailService;
        this.rateLimitService = rateLimitService;
    }

    private String generateUniqueSlug(String name) {
        String base = name == null ? "user" : name.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        if (base.isBlank()) {
            base = "user";
        }
        String candidate = base;
        int suffix = 1;
        while (accountRepository.existsByProfileSlug(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    public refreshtokenrepository refreshTokenRepository() {
        return refreshTokenRepository;
    }

    public jwtservice jwtService() {
        return jwtService;
    }

    public List<String> getPermissionsForRoles(List<String> roles) {
        var permissions = new java.util.ArrayList<String>();
        if (roles.contains("ADMIN")) {
            permissions.addAll(List.of("USER_MANAGE", "COMPANY_MANAGE", "JOB_MANAGE", "POST_MANAGE", "REPORT_MANAGE", "ANALYTICS_VIEW"));
        }
        if (roles.contains("COMPANY_ADMIN")) {
            permissions.addAll(List.of("COMPANY_EDIT", "RECRUITER_MANAGE", "JOB_CREATE", "JOB_EDIT", "JOB_DELETE", "COMPANY_POST_CREATE"));
        }
        if (roles.contains("RECRUITER")) {
            permissions.addAll(List.of("JOB_CREATE", "JOB_EDIT_OWN", "APPLICATION_VIEW", "APPLICATION_MANAGE", "INTERVIEW_SCHEDULE"));
        }
        if (roles.contains("CANDIDATE")) {
            permissions.addAll(List.of("PROFILE_EDIT", "JOB_APPLY", "POST_CREATE", "CONNECTION_REQUEST", "MESSAGE_SEND"));
        }
        return permissions;
    }

    public String getDashboardRoute(List<String> roles) {
        if (roles.contains("ADMIN")) return "/admin/dashboard";
        if (roles.contains("COMPANY_ADMIN")) return "/company/dashboard";
        if (roles.contains("RECRUITER")) return "/recruiter/dashboard";
        return "/dashboard";
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        var account = accountRepository.findActiveByEmail(email.toLowerCase())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        var authorities = userRoleRepository.findRolesByUserId(account.getId()).stream()
                .map(role -> role.startsWith("ROLE_") ? role : "ROLE_" + role)
                .map(org.springframework.security.core.authority.SimpleGrantedAuthority::new)
                .collect(Collectors.toList());

        boolean accountLocked = account.getLockedUntil() != null
                && account.getLockedUntil().isAfter(Instant.now());

        return new org.springframework.security.core.userdetails.User(
                account.getEmail(),
                account.getPasswordHash(),
                (!properties.isEmailVerificationRequired() || account.isEmailVerified()) && !account.isBlocked() && !account.isSuspended(),
                true,
                true,
                !accountLocked,
                authorities);
    }

    public apiresponse<logindata> login(String email, String password, boolean rememberMe, HttpServletRequest request) {
        String clientIp = getClientIp(request);
        rateLimitService.checkLimit("login:" + clientIp, properties.getRateLimit().getLoginCapacity(), properties.getRateLimit().getLoginRefill());

        var accountOpt = accountRepository.findActiveByEmail(email.toLowerCase());
        if (accountOpt.isEmpty()) {
            recordLoginAttempt(email, clientIp, false, "USER_NOT_FOUND");
            return apiresponse.error("Email or password is wrong");
        }

        var account = accountOpt.get();

        if (account.isBlocked()) {
            recordLoginAttempt(email, clientIp, false, "ACCOUNT_BLOCKED");
            return apiresponse.error("Account is blocked");
        }

        if (account.isSuspended()) {
            recordLoginAttempt(email, clientIp, false, "ACCOUNT_SUSPENDED");
            return apiresponse.error("Account is suspended");
        }

        if (properties.isEmailVerificationRequired() && !account.isEmailVerified()) {
            recordLoginAttempt(email, clientIp, false, "EMAIL_NOT_VERIFIED");
            return apiresponse.error("Please verify your email before signing in");
        }

        if (account.getLockedUntil() != null && account.getLockedUntil().isAfter(Instant.now())) {
            recordLoginAttempt(email, clientIp, false, "ACCOUNT_LOCKED");
            return apiresponse.error("Account temporarily locked. Try again later.");
        }

        var passwordEncoder = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12);
        if (!passwordEncoder.matches(password, account.getPasswordHash())) {
            int attempts = account.getFailedLoginAttempts() + 1;
            account.setFailedLoginAttempts(attempts);
            if (attempts >= 5) {
                account.setLockedUntil(Instant.now().plusSeconds(900));
            }
            accountRepository.save(account);
            recordLoginAttempt(email, clientIp, false, "INVALID_PASSWORD");
            return apiresponse.error("Email or password is wrong");
        }

        account.setFailedLoginAttempts(0);
        account.setLockedUntil(null);
        account.setLastLoginAt(Instant.now());
        accountRepository.save(account);

        var roles = userRoleRepository.findRolesByUserId(account.getId());
        var permissions = getPermissionsForRoles(roles);

        var familyId = UUID.randomUUID();
        var accessToken = jwtService.generateAccessToken(account.getId(), account.getEmail(), roles, permissions);
        var refreshToken = jwtService.generateRefreshToken(account.getId(), familyId, rememberMe);
        var refreshTokenHash = hashToken(refreshToken);

        var refreshTokenEntity = new refreshtoken();
        refreshTokenEntity.setUserId(account.getId());
        refreshTokenEntity.setTokenHash(refreshTokenHash);
        refreshTokenEntity.setFamilyId(familyId);
        refreshTokenEntity.setExpiresAt(Instant.now().plusSeconds(rememberMe ? properties.getJwtRefreshTokenRememberTtlDays() * 86400L : properties.getJwtRefreshTokenTtlDays() * 86400L));
        refreshTokenRepository.save(refreshTokenEntity);

        var csrfToken = generateCsrfToken();

        recordLoginAttempt(email, clientIp, true, null);
        auditService.log(account.getId(), "LOGIN", "account", account.getId(), null, java.util.Map.of("ip", clientIp), request);

        var rolesList = roles;
        var requiresRoleSelection = rolesList.size() > 1;
        var dashboardRoute = getDashboardRoute(rolesList);

        var response = new loginresponse(
                account.getId(),
                account.getEmail(),
                account.getFullName(),
                account.getProfilePictureId(),
                rolesList,
                permissions,
                requiresRoleSelection,
                dashboardRoute,
                account.isMustChangePassword(),
                jwtService.getAccessTokenExpirySeconds()
        );

        return new apiresponse<>(true,
                new logindata(response, accessToken, refreshToken, csrfToken),
                "Login successful", null, null, Instant.now());
    }

    public apiresponse<Void> registerCandidate(candidateregistrationrequest registrationRequest, HttpServletRequest httpRequest) {
        String clientIp = getClientIp(httpRequest);
        rateLimitService.checkLimit("register:" + clientIp, properties.getRateLimit().getRegisterCapacity(), properties.getRateLimit().getRegisterRefill());

        if (accountRepository.existsByEmail(registrationRequest.email().toLowerCase())) {
            return apiresponse.error("An account with this email already exists");
        }

        var account = new account();
        account.setEmail(registrationRequest.email().toLowerCase());
        account.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12).encode(registrationRequest.password()));
        account.setFullName(registrationRequest.fullName().trim());
        account.setLocation(registrationRequest.location().trim());
        account.setProfileSlug(generateUniqueSlug(registrationRequest.fullName()));
        account.setEmailVerified(!properties.isEmailVerificationRequired());

        accountRepository.save(account);

        var role = new userrole();
        role.setUserId(account.getId());
        role.setRole("CANDIDATE");
        userRoleRepository.save(role);

        if (properties.isEmailVerificationRequired()) sendVerificationEmail(account);

        auditService.log(account.getId(), "REGISTER_CANDIDATE", "account", account.getId(), null, java.util.Map.of("ip", clientIp), httpRequest);

        return apiresponse.ok(null, properties.isEmailVerificationRequired() ? "Registration successful. Please check your email to verify your account." : "Registration successful. You can sign in now.");
    }

    public apiresponse<Void> registerRecruiter(recruiterregistrationrequest registrationRequest, HttpServletRequest httpRequest) {
        String clientIp = getClientIp(httpRequest);
        rateLimitService.checkLimit("register:" + clientIp, properties.getRateLimit().getRegisterCapacity(), properties.getRateLimit().getRegisterRefill());

        if (registrationRequest.companyId() != null) {
            var company = jdbcTemplate.query("SELECT id FROM companies WHERE id = ? AND status = 'VERIFIED' AND deleted_at IS NULL", (rs, row) -> rs.getObject("id", UUID.class), registrationRequest.companyId());
            if (company.isEmpty()) {
                return apiresponse.error("Selected company is not verified or no longer available");
            }
        }
        if (accountRepository.existsByEmail(registrationRequest.email().toLowerCase())) {
            return apiresponse.error("An account with this email already exists");
        }

        var account = new account();
        account.setEmail(registrationRequest.email().toLowerCase());
        account.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12).encode(registrationRequest.password()));
        account.setFullName(registrationRequest.fullName().trim());
        account.setHeadline(registrationRequest.designation().trim());
        account.setProfileSlug(generateUniqueSlug(registrationRequest.fullName()));
        account.setEmailVerified(!properties.isEmailVerificationRequired());

        accountRepository.save(account);

        var role = new userrole();
        role.setUserId(account.getId());
        role.setRole("RECRUITER");
        userRoleRepository.save(role);

        if (registrationRequest.companyId() != null) {
            jdbcTemplate.update("INSERT INTO company_members (id, company_id, user_id, member_role, status) VALUES (?, ?, ?, ?, ?)", UUID.randomUUID(), registrationRequest.companyId(), account.getId(), "RECRUITER", "PENDING");
        }

        if (properties.isEmailVerificationRequired()) sendVerificationEmail(account);

        auditService.log(account.getId(), "REGISTER_RECRUITER", "account", account.getId(), null, java.util.Map.of("ip", clientIp), httpRequest);

        return apiresponse.ok(null, properties.isEmailVerificationRequired() ? "Registration successful. Please check your email to verify your account." : "Registration successful. Your company is pending administrator review; you can sign in now.");
    }

    public apiresponse<Void> registerCompany(companyregistrationrequest registrationRequest, HttpServletRequest httpRequest) {
        String clientIp = getClientIp(httpRequest);
        rateLimitService.checkLimit("register:" + clientIp, properties.getRateLimit().getRegisterCapacity(), properties.getRateLimit().getRegisterRefill());

        if (accountRepository.existsByEmail(registrationRequest.officialEmail().toLowerCase())) {
            return apiresponse.error("An account with this email already exists");
        }

        var account = new account();
        account.setEmail(registrationRequest.officialEmail().toLowerCase());
        account.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12).encode(registrationRequest.password()));
        account.setFullName(registrationRequest.companyName().trim());
        account.setProfileSlug(generateUniqueSlug(registrationRequest.companyName()));
        account.setEmailVerified(!properties.isEmailVerificationRequired());

        accountRepository.save(account);

        var role = new userrole();
        role.setUserId(account.getId());
        role.setRole("COMPANY_ADMIN");
        userRoleRepository.save(role);

        if (properties.isEmailVerificationRequired()) sendVerificationEmail(account);

        auditService.log(account.getId(), "REGISTER_COMPANY", "account", account.getId(), null, java.util.Map.of("ip", clientIp), httpRequest);

        return apiresponse.ok(null, properties.isEmailVerificationRequired() ? "Registration successful. Please check your email to verify your account." : "Registration successful. Your company is pending administrator review; you can sign in now.");
    }

    public apiresponse<Void> verifyEmail(String token, HttpServletRequest request) {
        String tokenHash = hashToken(token);
        var tokenOpt = emailTokenRepository.findByTokenHash(tokenHash);

        if (tokenOpt.isEmpty()) {
            return apiresponse.error("Invalid or expired verification link");
        }

        var emailToken = tokenOpt.get();
        if (emailToken.isUsed() || emailToken.getExpiresAt().isBefore(Instant.now())) {
            return apiresponse.error("Invalid or expired verification link");
        }

        var accountOpt = accountRepository.findById(emailToken.getUserId());
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Account not found");
        }

        var account = accountOpt.get();
        account.setEmailVerified(true);
        accountRepository.save(account);

        emailToken.setUsed(true);
        emailTokenRepository.save(emailToken);

        auditService.log(account.getId(), "VERIFY_EMAIL", "account", account.getId(), null, java.util.Map.of(), request);

        return apiresponse.ok(null, "Email verified successfully. You can now sign in.");
    }

    public apiresponse<Void> resendVerification(String email, HttpServletRequest request) {
        String clientIp = getClientIp(request);
        rateLimitService.checkLimit("resend_verification:" + clientIp, properties.getRateLimit().getResendVerificationCapacity(), properties.getRateLimit().getResendVerificationRefill());

        var accountOpt = accountRepository.findActiveByEmail(email.toLowerCase());
        if (accountOpt.isEmpty() || accountOpt.get().isEmailVerified()) {
            return apiresponse.ok(null, "If the email exists and is not verified, a new verification email has been sent.");
        }

        sendVerificationEmail(accountOpt.get());
        return apiresponse.ok(null, "If the email exists and is not verified, a new verification email has been sent.");
    }

    public apiresponse<Void> forgotPassword(String email, HttpServletRequest request) {
        String clientIp = getClientIp(request);
        rateLimitService.checkLimit("forgot_password:" + clientIp, properties.getRateLimit().getForgotPasswordCapacity(), properties.getRateLimit().getForgotPasswordRefill());

        var accountOpt = accountRepository.findActiveByEmail(email.toLowerCase());
        if (accountOpt.isPresent()) {
            sendPasswordResetEmail(accountOpt.get());
        }

        auditService.log(null, "FORGOT_PASSWORD", "account", null, null, java.util.Map.of("ip", clientIp), request);

        return apiresponse.ok(null, "If the email exists, a password reset link has been sent.");
    }

    public apiresponse<Void> validateResetToken(String token) {
        String tokenHash = hashToken(token);
        var tokenOpt = passwordTokenRepository.findByTokenHash(tokenHash);

        if (tokenOpt.isEmpty() || tokenOpt.get().isUsed() || tokenOpt.get().getExpiresAt().isBefore(Instant.now())) {
            return apiresponse.error("Invalid or expired reset link");
        }

        return apiresponse.ok(null, "Token is valid");
    }

    public apiresponse<Void> resetPassword(String token, String password, HttpServletRequest request) {
        String tokenHash = hashToken(token);
        var tokenOpt = passwordTokenRepository.findByTokenHash(tokenHash);

        if (tokenOpt.isEmpty()) {
            return apiresponse.error("Invalid or expired reset link");
        }

        var resetToken = tokenOpt.get();
        if (resetToken.isUsed() || resetToken.getExpiresAt().isBefore(Instant.now())) {
            return apiresponse.error("Invalid or expired reset link");
        }

        var accountOpt = accountRepository.findById(resetToken.getUserId());
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Account not found");
        }

        var account = accountOpt.get();
        account.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12).encode(password));
        account.setMustChangePassword(false);
        accountRepository.save(account);

        resetToken.setUsed(true);
        passwordTokenRepository.save(resetToken);

        refreshTokenRepository.revokeAllForUser(account.getId());

        auditService.log(account.getId(), "RESET_PASSWORD", "account", account.getId(), null, java.util.Map.of(), request);

        return apiresponse.ok(null, "Password reset successful. You can now sign in with your new password.");
    }

    public apiresponse<Void> changePassword(UUID userId, String currentPassword, String newPassword, HttpServletRequest request) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Account not found");
        }

        var account = accountOpt.get();
        var passwordEncoder = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12);
        if (!passwordEncoder.matches(currentPassword, account.getPasswordHash())) {
            return apiresponse.error("Current password is incorrect");
        }

        account.setPasswordHash(passwordEncoder.encode(newPassword));
        account.setMustChangePassword(false);
        accountRepository.save(account);

        refreshTokenRepository.revokeAllForUser(account.getId());

        auditService.log(account.getId(), "CHANGE_PASSWORD", "account", account.getId(), null, java.util.Map.of(), request);

        return apiresponse.ok(null, "Password changed successfully. All other sessions have been logged out.");
    }

    public apiresponse<refreshtokenresponse> refresh(UUID userId, UUID familyId, String oldTokenHash, boolean rememberMe, HttpServletRequest request) {
        String clientIp = getClientIp(request);
        rateLimitService.checkLimit("refresh:" + clientIp, properties.getRateLimit().getRefreshCapacity(), properties.getRateLimit().getRefreshRefill());

        var tokens = refreshTokenRepository.findByFamilyId(familyId);
        var currentToken = tokens.stream()
                .filter(t -> t.getTokenHash().equals(oldTokenHash) && !t.isRevoked())
                .findFirst();

        if (currentToken.isEmpty()) {
            refreshTokenRepository.revokeFamily(familyId);
            auditService.log(userId, "TOKEN_REUSE_DETECTED", "refresh_token", familyId, null, java.util.Map.of("ip", clientIp), request);
            return apiresponse.error("Token reuse detected. Please sign in again.");
        }

        var token = currentToken.get();
        if (token.getExpiresAt().isBefore(Instant.now())) {
            return apiresponse.error("Refresh token expired. Please sign in again.");
        }

        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Account not found");
        }

        var account = accountOpt.get();
        if (account.isBlocked() || account.isSuspended() || (properties.isEmailVerificationRequired() && !account.isEmailVerified())) {
            refreshTokenRepository.revokeFamily(familyId);
            return apiresponse.error("Account is not active");
        }

        var roles = userRoleRepository.findRolesByUserId(account.getId());
        var permissions = getPermissionsForRoles(roles);

        var newFamilyId = familyId;
        var newAccessToken = jwtService.generateAccessToken(account.getId(), account.getEmail(), roles, permissions);
        var newRefreshToken = jwtService.generateRefreshToken(account.getId(), newFamilyId, rememberMe);
        var newRefreshTokenHash = hashToken(newRefreshToken);

        var newTokenEntity = new refreshtoken();
        newTokenEntity.setUserId(account.getId());
        newTokenEntity.setTokenHash(newRefreshTokenHash);
        newTokenEntity.setFamilyId(newFamilyId);
        newTokenEntity.setExpiresAt(Instant.now().plusSeconds(rememberMe ? properties.getJwtRefreshTokenRememberTtlDays() * 86400L : properties.getJwtRefreshTokenTtlDays() * 86400L));
        refreshTokenRepository.save(newTokenEntity);

        refreshTokenRepository.revokeAndReplace(token.getId(), newTokenEntity.getId());

        var newCsrfToken = generateCsrfToken();

        return apiresponse.ok(new refreshtokenresponse(newAccessToken, newRefreshToken, newCsrfToken, jwtService.getAccessTokenExpirySeconds()));
    }

    public apiresponse<Void> logout(UUID userId, UUID familyId, HttpServletRequest request) {
        refreshTokenRepository.revokeFamily(familyId);
        auditService.log(userId, "LOGOUT", "account", userId, null, java.util.Map.of(), request);
        return apiresponse.ok(null, "Logged out successfully");
    }

    public apiresponse<userinforesponse> getUserInfo(UUID userId) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("User not found");
        }

        var account = accountOpt.get();
        var roles = userRoleRepository.findRolesByUserId(account.getId());
        var permissions = getPermissionsForRoles(roles);

        var response = new userinforesponse(
                account.getId(),
                account.getEmail(),
                account.getFullName(),
                account.getHeadline(),
                account.getProfilePictureId(),
                account.getProfileSlug(),
                roles,
                permissions,
                account.isEmailVerified(),
                account.isMustChangePassword()
        );

        return apiresponse.ok(response);
    }

    public apiresponse<roleselectionresponse> selectRole(UUID userId, String role, HttpServletRequest request) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty()) {
            return apiresponse.error("Account not found");
        }

        var account = accountOpt.get();
        var userRoles = userRoleRepository.findRolesByUserId(account.getId());
        if (!userRoles.contains(role)) {
            return apiresponse.error("Invalid role selection");
        }

        var permissions = getPermissionsForRoles(List.of(role));
        var familyId = UUID.randomUUID();
        var accessToken = jwtService.generateAccessToken(account.getId(), account.getEmail(), List.of(role), permissions);
        var refreshToken = jwtService.generateRefreshToken(account.getId(), familyId, false);
        var refreshTokenHash = hashToken(refreshToken);

        refreshTokenRepository.revokeAllForUser(account.getId());

        var refreshTokenEntity = new refreshtoken();
        refreshTokenEntity.setUserId(account.getId());
        refreshTokenEntity.setTokenHash(refreshTokenHash);
        refreshTokenEntity.setFamilyId(familyId);
        refreshTokenEntity.setExpiresAt(Instant.now().plusSeconds(properties.getJwtRefreshTokenTtlDays() * 86400L));
        refreshTokenRepository.save(refreshTokenEntity);

        var csrfToken = generateCsrfToken();
        var dashboardRoute = getDashboardRoute(List.of(role));

        auditService.log(account.getId(), "SELECT_ROLE", "account", account.getId(), java.util.Map.of("role", role), java.util.Map.of("role", role), request);

        var response = new roleselectionresponse(accessToken, refreshToken, csrfToken, dashboardRoute, jwtService.getAccessTokenExpirySeconds());
        return apiresponse.ok(response);
    }

    public void createFirstAdminIfNeeded() {
        if (properties.getAdminSetupEmail() != null && !properties.getAdminSetupEmail().isBlank()
                && properties.getAdminSetupPassword() != null && !properties.getAdminSetupPassword().isBlank()) {

            var existingAdmin = userRoleRepository.findByRole("ADMIN");
            if (existingAdmin.isEmpty()) {
                var email = properties.getAdminSetupEmail().toLowerCase();
                if (accountRepository.existsByEmail(email)) {
                    System.out.println("Admin email already exists, skipping admin creation");
                    return;
                }

                var account = new account();
                account.setEmail(email);
                account.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12).encode(properties.getAdminSetupPassword()));
                account.setFullName("Administrator");
                account.setProfileSlug("admin");
                account.setEmailVerified(true);
                account.setMustChangePassword(true);
                accountRepository.save(account);

                var role = new userrole();
                role.setUserId(account.getId());
                role.setRole("ADMIN");
                userRoleRepository.save(role);

                System.out.println("First admin created: " + email);
            }
        }
    }

    private void sendVerificationEmail(account account) {
        var token = generateSecureToken();
        var tokenHash = hashToken(token);

        var emailToken = new emailverificationtoken();
        emailToken.setUserId(account.getId());
        emailToken.setTokenHash(tokenHash);
        emailToken.setExpiresAt(Instant.now().plusSeconds(86400));
        emailTokenRepository.save(emailToken);

        var verifyUrl = properties.getFrontendUrl() + "/verify-email?token=" + token;
        mailService.sendVerificationEmail(account.getEmail(), account.getFullName(), verifyUrl);
    }

    private void sendPasswordResetEmail(account account) {
        var token = generateSecureToken();
        var tokenHash = hashToken(token);

        var resetToken = new passwordresettoken();
        resetToken.setUserId(account.getId());
        resetToken.setTokenHash(tokenHash);
        resetToken.setExpiresAt(Instant.now().plusSeconds(3600));
        passwordTokenRepository.save(resetToken);

        var resetUrl = properties.getFrontendUrl() + "/reset-password?token=" + token;
        mailService.sendPasswordResetEmail(account.getEmail(), account.getFullName(), resetUrl);
    }

    private String generateSecureToken() {
        return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
    }

    private String hashToken(String token) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            var hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String generateCsrfToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank()) {
            return ip.split(",")[0].trim();
        }
        ip = request.getHeader("X-Real-IP");
        if (ip != null && !ip.isBlank()) {
            return ip;
        }
        return request.getRemoteAddr();
    }

    private void recordLoginAttempt(String email, String ip, boolean success, String failureReason) {
        if (jdbcTemplate == null || ip == null || ip.isBlank()) {
            return;
        }
        try {
            jdbcTemplate.update(
                    "INSERT INTO login_attempts (email, ip_address, success, failure_reason) VALUES (?, CAST(? AS inet), ?, ?)",
                    email == null ? "unknown" : email.toLowerCase(), ip, success, failureReason);
        } catch (org.springframework.dao.DataAccessException exception) {
            org.slf4j.LoggerFactory.getLogger(authservice.class)
                    .warn("Could not record login attempt", exception);
        }
    }


    public record loginresponse(
            UUID id,
            String email,
            String fullName,
            UUID profilePictureId,
            List<String> roles,
            List<String> permissions,
            boolean requiresRoleSelection,
            String dashboardRoute,
            boolean mustChangePassword,
            long accessTokenExpirySeconds
    ) {}

    public record logindata(
            loginresponse user,
            String accessToken,
            String refreshToken,
            String csrfToken
    ) {}

    public record refreshtokenresponse(
            String accessToken,
            String refreshToken,
            String csrfToken,
            long accessTokenExpirySeconds
    ) {}

    public record userinforesponse(
            UUID id,
            String email,
            String fullName,
            String headline,
            UUID profilePictureId,
            String profileSlug,
            List<String> roles,
            List<String> permissions,
            boolean emailVerified,
            boolean mustChangePassword
    ) {}

    public record roleselectionresponse(
            String accessToken,
            String refreshToken,
            String csrfToken,
            String dashboardRoute,
            long accessTokenExpirySeconds
    ) {}

    public record candidateregistrationrequest(
            String fullName,
            String email,
            String password,
            String location
    ) {}

    public record recruiterregistrationrequest(
            String fullName,
            String email,
            String password,
            String designation,
            UUID companyId,
            String invitationCode
    ) {}

    public record companyregistrationrequest(
            String companyName,
            String officialEmail,
            String website,
            String industry,
            String description,
            String headquarters,
            String size,
            String password
    ) {}
}