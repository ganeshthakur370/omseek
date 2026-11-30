package com.omseek.config;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.auth.authservice;
import com.omseek.auth.userrole;
import com.omseek.auth.userrolerepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import java.io.IOException;
import java.util.UUID;

@Component
public class oauth2config extends SimpleUrlAuthenticationSuccessHandler {

    private final accountrepository accountRepository;
    private final userrolerepository userRoleRepository;
    private final authservice authService;
    private final omseekproperties properties;

    public oauth2config(accountrepository accountRepository,
                        userrolerepository userRoleRepository,
                        authservice authService,
                        omseekproperties properties) {
        this.accountRepository = accountRepository;
        this.userRoleRepository = userRoleRepository;
        this.authService = authService;
        this.properties = properties;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        var oauth2Auth = (OAuth2AuthenticationToken) authentication;
        var oauth2User = oauth2Auth.getPrincipal();

        var email = getEmail(oauth2User);
        var emailVerified = getEmailVerified(oauth2User);

        if (email == null || !emailVerified) {
            response.sendRedirect(properties.getFrontendUrl() + "/login?error=google_email_not_verified");
            return;
        }

        email = email.toLowerCase();
        var accountOpt = accountRepository.findActiveByEmail(email);

        account account;
        if (accountOpt.isPresent()) {
            account = accountOpt.get();
            if (account.isBlocked() || account.isSuspended()) {
                response.sendRedirect(properties.getFrontendUrl() + "/login?error=account_blocked");
                return;
            }
            if (!account.isEmailVerified()) {
                account.setEmailVerified(true);
                accountRepository.save(account);
            }
        } else {
            account = new account();
            account.setEmail(email);
            account.setPasswordHash("OAUTH2_GOOGLE_" + UUID.randomUUID());
            account.setFullName(getName(oauth2User));
            account.setProfileSlug(generateUniqueSlug(getName(oauth2User)));
            account.setEmailVerified(true);
            accountRepository.save(account);

            var role = new userrole();
            role.setUserId(account.getId());
            role.setRole("CANDIDATE");
            userRoleRepository.save(role);
        }

        var roles = userRoleRepository.findRolesByUserId(account.getId());
        var permissions = authService.getPermissionsForRoles(roles);

        var familyId = UUID.randomUUID();
        var accessToken = authService.jwtService().generateAccessToken(account.getId(), account.getEmail(), roles, permissions);
        var refreshToken = authService.jwtService().generateRefreshToken(account.getId(), familyId, false);
        var refreshTokenHash = hashToken(refreshToken);

        var refreshTokenEntity = new com.omseek.auth.refreshtoken();
        refreshTokenEntity.setUserId(account.getId());
        refreshTokenEntity.setTokenHash(refreshTokenHash);
        refreshTokenEntity.setFamilyId(familyId);
        refreshTokenEntity.setExpiresAt(java.time.Instant.now().plusSeconds(properties.getJwtRefreshTokenTtlDays() * 86400L));
        authService.refreshTokenRepository().save(refreshTokenEntity);

        var csrfToken = generateCsrfToken();
        var refreshCookie = ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Strict")
                .path("/om/v1/auth")
                .maxAge(properties.getJwtRefreshTokenTtlDays() * 86400L)
                .build();
        response.addHeader("Set-Cookie", refreshCookie.toString());
        var dashboardRoute = authService.getDashboardRoute(roles);

        var callbackParameters = UriComponentsBuilder.newInstance()
                .queryParam("accessToken", accessToken)
                .queryParam("csrfToken", csrfToken)
                .queryParam("dashboardRoute", dashboardRoute)
                .queryParam("requiresRoleSelection", roles.size() > 1)
                .build().encode().getQuery();
        var targetUrl = properties.getFrontendUrl() + "/oauth2/callback#" + callbackParameters;

        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }

    private String getEmail(OAuth2User user) {
        var attrs = user.getAttributes();
        if (attrs.containsKey("email")) {
            return (String) attrs.get("email");
        }
        if (attrs.containsKey("email_verified") && (Boolean) attrs.get("email_verified")) {
            return (String) attrs.get("email");
        }
        return null;
    }

    private Boolean getEmailVerified(OAuth2User user) {
        var attrs = user.getAttributes();
        if (attrs.containsKey("email_verified")) {
            return (Boolean) attrs.get("email_verified");
        }
        if (attrs.containsKey("verified_email")) {
            return (Boolean) attrs.get("verified_email");
        }
        return false;
    }

    private String getName(OAuth2User user) {
        var attrs = user.getAttributes();
        if (attrs.containsKey("name")) {
            return (String) attrs.get("name");
        }
        if (attrs.containsKey("given_name") && attrs.containsKey("family_name")) {
            return attrs.get("given_name") + " " + attrs.get("family_name");
        }
        return "Google User";
    }

    private String generateUniqueSlug(String name) {
        var base = name.toLowerCase()
                .replaceAll("[^a-z0-9]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        if (base.isEmpty()) base = "user";

        var slug = base;
        int suffix = 1;
        while (accountRepository.existsByProfileSlug(slug)) {
            slug = base + "-" + suffix++;
        }
        return slug;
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

    private String generateCsrfToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}