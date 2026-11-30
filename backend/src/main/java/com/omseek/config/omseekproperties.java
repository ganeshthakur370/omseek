package com.omseek.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Component
@ConfigurationProperties(prefix = "omseek")
@Validated
public class omseekproperties {

    @NotBlank(message = "JWT secret is required")
    @Size(min = 32, message = "JWT secret must be at least 32 characters")
    private String jwtSecret;

    @NotBlank(message = "Refresh token secret is required")
    @Size(min = 32, message = "Refresh token secret must be at least 32 characters")
    private String refreshTokenSecret;

    private int jwtAccessTokenTtlMinutes = 15;
    private int jwtRefreshTokenTtlDays = 30;
    private int jwtRefreshTokenRememberTtlDays = 90;

    @NotBlank(message = "Frontend URL is required")
    private String frontendUrl;

    @NotBlank(message = "CORS allowed origins is required")
    private String corsAllowedOrigins;

    private String adminSetupEmail;
    private String adminSetupPassword;

    private String storagePath;
    private String fileUrlSecret;
    private String publicFilesBaseUrl;

    private String geminiApiKey;
    private boolean emailVerificationRequired = true;

    private RateLimitProperties rateLimit = new RateLimitProperties();

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public String getRefreshTokenSecret() {
        return refreshTokenSecret;
    }

    public void setRefreshTokenSecret(String refreshTokenSecret) {
        this.refreshTokenSecret = refreshTokenSecret;
    }

    public int getJwtAccessTokenTtlMinutes() {
        return jwtAccessTokenTtlMinutes;
    }

    public void setJwtAccessTokenTtlMinutes(int jwtAccessTokenTtlMinutes) {
        this.jwtAccessTokenTtlMinutes = jwtAccessTokenTtlMinutes;
    }

    public int getJwtRefreshTokenTtlDays() {
        return jwtRefreshTokenTtlDays;
    }

    public void setJwtRefreshTokenTtlDays(int jwtRefreshTokenTtlDays) {
        this.jwtRefreshTokenTtlDays = jwtRefreshTokenTtlDays;
    }

    public int getJwtRefreshTokenRememberTtlDays() {
        return jwtRefreshTokenRememberTtlDays;
    }

    public void setJwtRefreshTokenRememberTtlDays(int jwtRefreshTokenRememberTtlDays) {
        this.jwtRefreshTokenRememberTtlDays = jwtRefreshTokenRememberTtlDays;
    }

    public String getFrontendUrl() {
        return frontendUrl;
    }

    public void setFrontendUrl(String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    public String getCorsAllowedOrigins() {
        return corsAllowedOrigins;
    }

    public void setCorsAllowedOrigins(String corsAllowedOrigins) {
        this.corsAllowedOrigins = corsAllowedOrigins;
    }

    public String getAdminSetupEmail() {
        return adminSetupEmail;
    }

    public void setAdminSetupEmail(String adminSetupEmail) {
        this.adminSetupEmail = adminSetupEmail;
    }

    public String getAdminSetupPassword() {
        return adminSetupPassword;
    }

    public void setAdminSetupPassword(String adminSetupPassword) {
        this.adminSetupPassword = adminSetupPassword;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public String getFileUrlSecret() {
        return fileUrlSecret;
    }

    public void setFileUrlSecret(String fileUrlSecret) {
        this.fileUrlSecret = fileUrlSecret;
    }

    public String getPublicFilesBaseUrl() {
        return publicFilesBaseUrl;
    }

    public void setPublicFilesBaseUrl(String publicFilesBaseUrl) {
        this.publicFilesBaseUrl = publicFilesBaseUrl;
    }

    public boolean isEmailVerificationRequired() { return emailVerificationRequired; }
    public void setEmailVerificationRequired(boolean emailVerificationRequired) { this.emailVerificationRequired = emailVerificationRequired; }

    public String getGeminiApiKey() {
        return geminiApiKey;
    }

    public void setGeminiApiKey(String geminiApiKey) {
        this.geminiApiKey = geminiApiKey;
    }

    public RateLimitProperties getRateLimit() {
        return rateLimit;
    }

    public void setRateLimit(RateLimitProperties rateLimit) {
        this.rateLimit = rateLimit;
    }

    public static class RateLimitProperties {
        private int loginCapacity = 5;
        private int loginRefill = 1;
        private int registerCapacity = 3;
        private int registerRefill = 1;
        private int forgotPasswordCapacity = 2;
        private int forgotPasswordRefill = 1;
        private int resendVerificationCapacity = 3;
        private int resendVerificationRefill = 1;
        private int refreshCapacity = 10;
        private int refreshRefill = 2;
        private int writeCapacity = 30;
        private int writeRefill = 5;
        private int uploadCapacity = 10;
        private int uploadRefill = 2;
        private int aiCapacity = 20;
        private int aiRefill = 5;

        public int getLoginCapacity() { return loginCapacity; }
        public void setLoginCapacity(int loginCapacity) { this.loginCapacity = loginCapacity; }
        public int getLoginRefill() { return loginRefill; }
        public void setLoginRefill(int loginRefill) { this.loginRefill = loginRefill; }
        public int getRegisterCapacity() { return registerCapacity; }
        public void setRegisterCapacity(int registerCapacity) { this.registerCapacity = registerCapacity; }
        public int getRegisterRefill() { return registerRefill; }
        public void setRegisterRefill(int registerRefill) { this.registerRefill = registerRefill; }
        public int getForgotPasswordCapacity() { return forgotPasswordCapacity; }
        public void setForgotPasswordCapacity(int forgotPasswordCapacity) { this.forgotPasswordCapacity = forgotPasswordCapacity; }
        public int getForgotPasswordRefill() { return forgotPasswordRefill; }
        public void setForgotPasswordRefill(int forgotPasswordRefill) { this.forgotPasswordRefill = forgotPasswordRefill; }
        public int getResendVerificationCapacity() { return resendVerificationCapacity; }
        public void setResendVerificationCapacity(int resendVerificationCapacity) { this.resendVerificationCapacity = resendVerificationCapacity; }
        public int getResendVerificationRefill() { return resendVerificationRefill; }
        public void setResendVerificationRefill(int resendVerificationRefill) { this.resendVerificationRefill = resendVerificationRefill; }
        public int getRefreshCapacity() { return refreshCapacity; }
        public void setRefreshCapacity(int refreshCapacity) { this.refreshCapacity = refreshCapacity; }
        public int getRefreshRefill() { return refreshRefill; }
        public void setRefreshRefill(int refreshRefill) { this.refreshRefill = refreshRefill; }
        public int getWriteCapacity() { return writeCapacity; }
        public void setWriteCapacity(int writeCapacity) { this.writeCapacity = writeCapacity; }
        public int getWriteRefill() { return writeRefill; }
        public void setWriteRefill(int writeRefill) { this.writeRefill = writeRefill; }
        public int getUploadCapacity() { return uploadCapacity; }
        public void setUploadCapacity(int uploadCapacity) { this.uploadCapacity = uploadCapacity; }
        public int getUploadRefill() { return uploadRefill; }
        public void setUploadRefill(int uploadRefill) { this.uploadRefill = uploadRefill; }
        public int getAiCapacity() { return aiCapacity; }
        public void setAiCapacity(int aiCapacity) { this.aiCapacity = aiCapacity; }
        public int getAiRefill() { return aiRefill; }
        public void setAiRefill(int aiRefill) { this.aiRefill = aiRefill; }
    }
}