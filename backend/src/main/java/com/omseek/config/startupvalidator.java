package com.omseek.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class startupvalidator implements ApplicationRunner {

    private final omseekproperties properties;

    public startupvalidator(omseekproperties properties) {
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        var missing = new java.util.ArrayList<String>();

        if (properties.getJwtSecret() == null || properties.getJwtSecret().isBlank()) {
            missing.add("JWT_SECRET");
        } else if (properties.getJwtSecret().length() < 32) {
            missing.add("JWT_SECRET (must be at least 32 characters)");
        }

        if (properties.getRefreshTokenSecret() == null || properties.getRefreshTokenSecret().isBlank()) {
            missing.add("REFRESH_TOKEN_SECRET");
        } else if (properties.getRefreshTokenSecret().length() < 32) {
            missing.add("REFRESH_TOKEN_SECRET (must be at least 32 characters)");
        }

        if (properties.getFrontendUrl() == null || properties.getFrontendUrl().isBlank()) {
            missing.add("FRONTEND_URL");
        }

        if (properties.getCorsAllowedOrigins() == null || properties.getCorsAllowedOrigins().isBlank()) {
            missing.add("CORS_ALLOWED_ORIGINS");
        }

        if (!missing.isEmpty()) {
            throw new IllegalStateException("Missing required configuration: " + String.join(", ", missing));
        }

        if (properties.getStoragePath() == null || properties.getStoragePath().isBlank()) {
            System.out.println("WARN: STORAGE_PATH is blank. File uploads are disabled.");
        } else if (properties.getFileUrlSecret() == null || properties.getFileUrlSecret().length() < 32) {
            System.out.println("WARN: FILE_URL_SECRET must contain at least 32 characters. Private file links are disabled.");
        }

        if (properties.getGeminiApiKey() == null || properties.getGeminiApiKey().isBlank()) {
            System.out.println("WARN: GEMINI_API_KEY not set. AI features will be disabled.");
        }

        if (properties.getAdminSetupEmail() == null || properties.getAdminSetupEmail().isBlank()
                || properties.getAdminSetupPassword() == null || properties.getAdminSetupPassword().isBlank()) {
            System.out.println("WARN: ADMIN_SETUP_EMAIL or ADMIN_SETUP_PASSWORD not set. First admin will not be created automatically.");
        } else if (properties.getAdminSetupPassword().length() < 10) {
            throw new IllegalStateException("ADMIN_SETUP_PASSWORD must be at least 10 characters");
        }

        var mailHost = System.getenv("MAIL_HOST");
        var mailUsername = System.getenv("MAIL_USERNAME");
        var mailPassword = System.getenv("MAIL_PASSWORD");
        if (mailHost == null || mailHost.isBlank() || mailUsername == null || mailUsername.isBlank() || mailPassword == null || mailPassword.isBlank()) {
            System.out.println("WARN: Mail not fully configured (MAIL_HOST, MAIL_USERNAME, MAIL_PASSWORD). Email features will be disabled.");
        }

        var googleClientId = System.getenv("GOOGLE_CLIENT_ID");
        var googleClientSecret = System.getenv("GOOGLE_CLIENT_SECRET");
        if (googleClientId == null || googleClientId.isBlank() || googleClientSecret == null || googleClientSecret.isBlank()) {
            System.out.println("WARN: Google OAuth not configured (GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET). Google sign-in will be disabled.");
        }
    }
}