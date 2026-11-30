package com.omseek.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class jwtservice {

    private final String accessSecret;
    private final String refreshSecret;
    private final int accessTokenTtlMinutes;
    private final int refreshTokenTtlDays;
    private final int refreshTokenRememberTtlDays;
    private SecretKey accessKey;
    private SecretKey refreshKey;

    public jwtservice(String accessSecret, String refreshSecret,
                      int accessTokenTtlMinutes, int refreshTokenTtlDays,
                      int refreshTokenRememberTtlDays) {
        this.accessSecret = accessSecret;
        this.refreshSecret = refreshSecret;
        this.accessTokenTtlMinutes = accessTokenTtlMinutes;
        this.refreshTokenTtlDays = refreshTokenTtlDays;
        this.refreshTokenRememberTtlDays = refreshTokenRememberTtlDays;
    }

    @PostConstruct
    public void init() {
        this.accessKey = Keys.hmacShaKeyFor(accessSecret.getBytes(StandardCharsets.UTF_8));
        this.refreshKey = Keys.hmacShaKeyFor(refreshSecret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateAccessToken(UUID userId, String email, List<String> roles, List<String> permissions) {
        var now = new Date();
        var expiry = new Date(now.getTime() + accessTokenTtlMinutes * 60L * 1000);
        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("roles", roles)
                .claim("permissions", permissions)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(accessKey)
                .compact();
    }

    public String generateRefreshToken(UUID userId, UUID familyId, boolean rememberMe) {
        var now = new Date();
        var ttlDays = rememberMe ? refreshTokenRememberTtlDays : refreshTokenTtlDays;
        var expiry = new Date(now.getTime() + ttlDays * 24L * 60 * 60 * 1000);
        return Jwts.builder()
                .subject(userId.toString())
                .claim("familyId", familyId.toString())
                .claim("type", "refresh")
                .issuedAt(now)
                .expiration(expiry)
                .signWith(refreshKey)
                .compact();
    }

    public Jws<Claims> parseAccessToken(String token) {
        return Jwts.parser()
                .verifyWith(accessKey)
                .build()
                .parseSignedClaims(token);
    }

    public Jws<Claims> parseRefreshToken(String token) {
        return Jwts.parser()
                .verifyWith(refreshKey)
                .build()
                .parseSignedClaims(token);
    }

    public boolean validateAccessToken(String token) {
        try {
            parseAccessToken(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public boolean validateRefreshToken(String token) {
        try {
            var claims = parseRefreshToken(token).getPayload();
            return "refresh".equals(claims.get("type"));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public UUID getUserIdFromAccessToken(String token) {
        return UUID.fromString(parseAccessToken(token).getPayload().getSubject());
    }

    public UUID getUserIdFromRefreshToken(String token) {
        return UUID.fromString(parseRefreshToken(token).getPayload().getSubject());
    }

    public UUID getFamilyIdFromRefreshToken(String token) {
        return UUID.fromString(parseRefreshToken(token).getPayload().get("familyId", String.class));
    }

    public List<String> getRolesFromAccessToken(String token) {
        return parseAccessToken(token).getPayload().get("roles", List.class);
    }

    public List<String> getPermissionsFromAccessToken(String token) {
        return parseAccessToken(token).getPayload().get("permissions", List.class);
    }

    public long getAccessTokenExpirySeconds() {
        return accessTokenTtlMinutes * 60L;
    }
}