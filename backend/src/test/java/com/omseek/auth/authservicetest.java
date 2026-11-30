package com.omseek.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.omseek.common.auditservice;
import com.omseek.common.mailservice;
import com.omseek.common.ratelimitservice;
import com.omseek.config.omseekproperties;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;

class authservicetest {

    @Mock private accountrepository accountRepository;
    @Mock private userrolerepository userRoleRepository;
    @Mock private refreshtokenrepository refreshTokenRepository;
    @Mock private emailverificationtokenrepository emailTokenRepository;
    @Mock private passwordresettokenrepository passwordTokenRepository;
    @Mock private jwtservice jwtService;
    @Mock private omseekproperties properties;
    @Mock private omseekproperties.RateLimitProperties rateLimitProperties;
    @Mock private auditservice auditService;
    @Mock private mailservice mailService;
    @Mock private ratelimitservice rateLimitService;
    @Mock private HttpServletRequest request;

    private authservice authService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
    private final String testPassword = "Password123!";
    private final String passwordHash = encoder.encode(testPassword);
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        when(properties.getJwtSecret()).thenReturn("test-secret-key-at-least-32-chars-long");
        when(properties.getRefreshTokenSecret()).thenReturn("test-refresh-secret-key-at-least-32-chars");
        when(properties.getJwtAccessTokenTtlMinutes()).thenReturn(15);
        when(properties.getJwtRefreshTokenTtlDays()).thenReturn(30);
        when(properties.getJwtRefreshTokenRememberTtlDays()).thenReturn(90);
        when(properties.getFrontendUrl()).thenReturn("http://localhost:8082");
        when(properties.isEmailVerificationRequired()).thenReturn(true);
        when(properties.getRateLimit()).thenReturn(rateLimitProperties);
        when(rateLimitProperties.getLoginCapacity()).thenReturn(5);
        when(rateLimitProperties.getLoginRefill()).thenReturn(1);
        when(rateLimitProperties.getRegisterCapacity()).thenReturn(3);
        when(rateLimitProperties.getRegisterRefill()).thenReturn(1);
        when(rateLimitProperties.getRefreshCapacity()).thenReturn(10);
        when(rateLimitProperties.getRefreshRefill()).thenReturn(2);

        authService = new authservice(accountRepository, userRoleRepository, refreshTokenRepository,
                emailTokenRepository, passwordTokenRepository, jwtService, properties,
                auditService, mailService, rateLimitService);
    }

    @Test
    void login_success_returnsTokens() {
        var account = new account();
        account.setId(userId);
        account.setEmail("test@example.com");
        account.setPasswordHash(passwordHash);
        account.setFullName("Test User");
        account.setEmailVerified(true);
        account.setBlocked(false);
        account.setSuspended(false);

        when(accountRepository.findActiveByEmail("test@example.com")).thenReturn(Optional.of(account));
        when(userRoleRepository.findRolesByUserId(userId)).thenReturn(List.of("CANDIDATE"));
        when(jwtService.generateAccessToken(any(), any(), any(), any())).thenReturn("access-token");
        when(jwtService.generateRefreshToken(any(), any(), anyBoolean())).thenReturn("refresh-token");
        when(jwtService.getAccessTokenExpirySeconds()).thenReturn(900L);
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = authService.login("test@example.com", testPassword, false, request);

        assertTrue(response.success());
        assertNotNull(response.data());
        assertEquals("access-token", response.data().accessToken());
        assertEquals("refresh-token", response.data().refreshToken());
        assertFalse(response.data().user().requiresRoleSelection());
    }

    @Test
    void login_wrongPassword_returnsError() {
        var account = new account();
        account.setId(userId);
        account.setEmail("test@example.com");
        account.setPasswordHash(passwordHash);
        account.setEmailVerified(true);
        account.setBlocked(false);
        account.setSuspended(false);
        account.setFailedLoginAttempts(0);

        when(accountRepository.findActiveByEmail("test@example.com")).thenReturn(Optional.of(account));
        when(accountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = authService.login("test@example.com", "WrongPassword123!", false, request);

        assertFalse(response.success());
        assertEquals("Email or password is wrong", response.message());
    }

    @Test
    void login_unverifiedEmail_returnsError() {
        var account = new account();
        account.setId(userId);
        account.setEmail("test@example.com");
        account.setPasswordHash(passwordHash);
        account.setEmailVerified(false);

        when(accountRepository.findActiveByEmail("test@example.com")).thenReturn(Optional.of(account));

        var response = authService.login("test@example.com", testPassword, false, request);

        assertFalse(response.success());
        assertEquals("Please verify your email before signing in", response.message());
    }

    @Test
    void login_blockedAccount_returnsError() {
        var account = new account();
        account.setId(userId);
        account.setEmail("test@example.com");
        account.setPasswordHash(passwordHash);
        account.setEmailVerified(true);
        account.setBlocked(true);

        when(accountRepository.findActiveByEmail("test@example.com")).thenReturn(Optional.of(account));

        var response = authService.login("test@example.com", testPassword, false, request);

        assertFalse(response.success());
        assertEquals("Account is blocked", response.message());
    }

    @Test
    void registerCandidate_success_createsAccount() {
        var request = new authservice.candidateregistrationrequest(
                "John Doe", "john@example.com", "Password123!", "New York, USA");

        when(accountRepository.existsByEmail("john@example.com")).thenReturn(false);
        when(accountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userRoleRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = authService.registerCandidate(request, this.request);

        assertTrue(response.success());
        assertEquals("Registration successful. Please check your email to verify your account.", response.message());
    }

    @Test
    void registerCandidate_duplicateEmail_returnsError() {
        var request = new authservice.candidateregistrationrequest(
                "John Doe", "john@example.com", "Password123!", "New York, USA");

        when(accountRepository.existsByEmail("john@example.com")).thenReturn(true);

        var response = authService.registerCandidate(request, this.request);

        assertFalse(response.success());
        assertEquals("An account with this email already exists", response.message());
    }

    @Test
    void verifyEmail_success_verifiesAccount() {
        var token = "valid-token-123";
        var tokenHash = hashToken(token);
        var emailToken = new emailverificationtoken();
        emailToken.setId(UUID.randomUUID());
        emailToken.setUserId(userId);
        emailToken.setTokenHash(tokenHash);
        emailToken.setExpiresAt(Instant.now().plusSeconds(86400));
        emailToken.setUsed(false);

        var account = new account();
        account.setId(userId);
        account.setEmailVerified(false);

        when(emailTokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(emailToken));
        when(accountRepository.findById(userId)).thenReturn(Optional.of(account));
        when(accountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = authService.verifyEmail(token, request);

        assertTrue(response.success());
        assertTrue(account.isEmailVerified());
        assertTrue(emailToken.isUsed());
    }

    @Test
    void verifyEmail_expiredToken_returnsError() {
        var token = "expired-token";
        var tokenHash = hashToken(token);
        var emailToken = new emailverificationtoken();
        emailToken.setTokenHash(tokenHash);
        emailToken.setExpiresAt(Instant.now().minusSeconds(1));

        when(emailTokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(emailToken));

        var response = authService.verifyEmail(token, request);

        assertFalse(response.success());
        assertEquals("Invalid or expired verification link", response.message());
    }

    @Test
    void refresh_reusedToken_revokesFamily() {
        var familyId = UUID.randomUUID();
        var oldTokenHash = "old-hash";
        var userId = UUID.randomUUID();

        var oldToken = new refreshtoken();
        oldToken.setId(UUID.randomUUID());
        oldToken.setUserId(userId);
        oldToken.setTokenHash(oldTokenHash);
        oldToken.setFamilyId(familyId);
        oldToken.setRevoked(true);
        oldToken.setExpiresAt(Instant.now().plusSeconds(86400));

        when(refreshTokenRepository.findByFamilyId(familyId)).thenReturn(List.of(oldToken));

        var response = authService.refresh(userId, familyId, oldTokenHash, false, request);

        assertFalse(response.success());
        assertEquals("Token reuse detected. Please sign in again.", response.message());
        verify(refreshTokenRepository).revokeFamily(familyId);
    }

    @Test
    void refresh_reusedToken_returnsError() {
        var familyId = UUID.randomUUID();
        var oldTokenHash = "old-hash";
        var userId = UUID.randomUUID();

        var oldToken = new refreshtoken();
        oldToken.setId(UUID.randomUUID());
        oldToken.setUserId(userId);
        oldToken.setTokenHash(oldTokenHash);
        oldToken.setFamilyId(familyId);
        oldToken.setRevoked(true);

        when(refreshTokenRepository.findByFamilyId(familyId)).thenReturn(List.of(oldToken));

        var response = authService.refresh(userId, familyId, oldTokenHash, false, request);

        assertFalse(response.success());
        assertEquals("Token reuse detected. Please sign in again.", response.message());
        verify(refreshTokenRepository).revokeFamily(familyId);
    }

    @Test
    void changePassword_success_revokesAllTokens() {
        var account = new account();
        account.setId(userId);
        account.setPasswordHash(passwordHash);

        when(accountRepository.findById(userId)).thenReturn(Optional.of(account));
        when(accountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = authService.changePassword(userId, testPassword, "NewPassword123!", request);

        assertTrue(response.success());
        verify(refreshTokenRepository).revokeAllForUser(userId);
    }

    @Test
    void changePassword_wrongCurrentPassword_returnsError() {
        var account = new account();
        account.setId(userId);
        account.setPasswordHash(passwordHash);

        when(accountRepository.findById(userId)).thenReturn(Optional.of(account));

        var response = authService.changePassword(userId, "WrongPassword123!", "NewPassword123!", request);

        assertFalse(response.success());
        assertEquals("Current password is incorrect", response.message());
    }

    @Test
    void selectRole_validRole_returnsNewTokens() {
        var account = new account();
        account.setId(userId);
        account.setEmail("test@example.com");

        when(accountRepository.findById(userId)).thenReturn(Optional.of(account));
        when(userRoleRepository.findRolesByUserId(userId)).thenReturn(List.of("CANDIDATE", "RECRUITER"));
        when(userRoleRepository.existsByUserIdAndRole(userId, "RECRUITER")).thenReturn(true);
        when(jwtService.generateAccessToken(any(), any(), any(), any())).thenReturn("access-token");
        when(jwtService.generateRefreshToken(any(), any(), anyBoolean())).thenReturn("refresh-token");
        when(jwtService.getAccessTokenExpirySeconds()).thenReturn(900L);
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(refreshTokenRepository).revokeAllForUser(userId);

        var response = authService.selectRole(userId, "RECRUITER", request);

        assertTrue(response.success());
        assertNotNull(response.data().accessToken());
    }

    @Test
    void selectRole_invalidRole_returnsError() {
        var account = new account();
        account.setId(userId);

        when(accountRepository.findById(userId)).thenReturn(Optional.of(account));
        when(userRoleRepository.findRolesByUserId(userId)).thenReturn(List.of("CANDIDATE"));

        var response = authService.selectRole(userId, "ADMIN", request);

        assertFalse(response.success());
        assertEquals("Invalid role selection", response.message());
    }

    private account createActiveAccount() {
        var account = new account();
        account.setId(userId);
        account.setEmailVerified(true);
        account.setBlocked(false);
        account.setSuspended(false);
        return account;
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
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}