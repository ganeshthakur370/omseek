package com.omseek.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import com.omseek.common.ratelimitservice;
import com.omseek.config.omseekproperties;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class aiservice {

    private static final Logger logger = LoggerFactory.getLogger(aiservice.class);
    private static final String GEMINI_MODEL = "gemini-2.5-flash";

    private final omseekproperties properties;
    private final ratelimitservice rateLimitService;
    private final auditservice auditService;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public aiservice(omseekproperties properties,
                     ratelimitservice rateLimitService,
                     auditservice auditService,
                     ObjectMapper objectMapper) {
        this.properties = properties;
        this.rateLimitService = rateLimitService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    public boolean isAiEnabled() {
        return properties.getGeminiApiKey() != null && !properties.getGeminiApiKey().isBlank();
    }

    public apiresponse<airesponse> improveHeadline(improveheadlinerequest request, UUID userId, HttpServletRequest httpRequest) {
        if (!isAiEnabled()) {
            return apiresponse.error("AI features are not available. GEMINI_API_KEY not configured.");
        }

        String clientIp = getClientIp(httpRequest);
        rateLimitService.checkLimit("ai:" + clientIp, properties.getRateLimit().getAiCapacity(), properties.getRateLimit().getAiRefill());

        String prompt = buildImproveHeadlinePrompt(request.currentHeadline(), request.targetRole(), request.industry());
        String result;
        try {
            result = callGemini(prompt);
        } catch (AiProviderException e) {
            return apiresponse.error(e.getMessage());
        }

        auditService.log(userId, "AI_IMPROVE_HEADLINE", "ai", userId,
                Collections.singletonMap("input", request.currentHeadline()),
                Map.of("output", result), httpRequest);

        return apiresponse.ok(new airesponse(result, true));
    }

    public apiresponse<airesponse> improveAbout(improveaboutrequest request, UUID userId, HttpServletRequest httpRequest) {
        if (!isAiEnabled()) {
            return apiresponse.error("AI features are not available. GEMINI_API_KEY not configured.");
        }

        String clientIp = getClientIp(httpRequest);
        rateLimitService.checkLimit("ai:" + clientIp, properties.getRateLimit().getAiCapacity(), properties.getRateLimit().getAiRefill());

        String prompt = buildImproveAboutPrompt(request.currentAbout(), request.targetRole(), request.industry(), request.keyAchievements());
        String result;
        try {
            result = callGemini(prompt);
        } catch (AiProviderException e) {
            return apiresponse.error(e.getMessage());
        }

        auditService.log(userId, "AI_IMPROVE_ABOUT", "ai", userId,
                Collections.singletonMap("input", request.currentAbout()),
                Map.of("output", result), httpRequest);

        return apiresponse.ok(new airesponse(result, true));
    }

    public apiresponse<airesponse> suggestJobs(suggestjobsrequest request, UUID userId, HttpServletRequest httpRequest) {
        if (!isAiEnabled()) {
            return apiresponse.error("AI features are not available. GEMINI_API_KEY not configured.");
        }

        String clientIp = getClientIp(httpRequest);
        rateLimitService.checkLimit("ai:" + clientIp, properties.getRateLimit().getAiCapacity(), properties.getRateLimit().getAiRefill());

        String prompt = buildSuggestJobsPrompt(request.skills(), request.experienceYears(), request.preferredLocations(), request.preferredRoles());
        String result;
        try {
            result = callGemini(prompt);
        } catch (AiProviderException e) {
            return apiresponse.error(e.getMessage());
        }

        auditService.log(userId, "AI_SUGGEST_JOBS", "ai", userId,
                Collections.singletonMap("skills", request.skills()),
                Map.of("output", result), httpRequest);

        return apiresponse.ok(new airesponse(result, true));
    }

    public apiresponse<airesponse> resumeFeedback(resumefeedbackrequest request, UUID userId, HttpServletRequest httpRequest) {
        if (!isAiEnabled()) {
            return apiresponse.error("AI features are not available. GEMINI_API_KEY not configured.");
        }

        String clientIp = getClientIp(httpRequest);
        rateLimitService.checkLimit("ai:" + clientIp, properties.getRateLimit().getAiCapacity(), properties.getRateLimit().getAiRefill());

        String prompt = buildResumeFeedbackPrompt(request.resumeText(), request.targetRole());
        String result;
        try {
            result = callGemini(prompt);
        } catch (AiProviderException e) {
            return apiresponse.error(e.getMessage());
        }

        auditService.log(userId, "AI_RESUME_FEEDBACK", "ai", userId,
                null, Map.of("output", result), httpRequest);

        return apiresponse.ok(new airesponse(result, true));
    }

    public apiresponse<airesponse> draftCoverLetter(draftcoverletterrequest request, UUID userId, HttpServletRequest httpRequest) {
        if (!isAiEnabled()) {
            return apiresponse.error("AI features are not available. GEMINI_API_KEY not configured.");
        }

        String clientIp = getClientIp(httpRequest);
        rateLimitService.checkLimit("ai:" + clientIp, properties.getRateLimit().getAiCapacity(), properties.getRateLimit().getAiRefill());

        String prompt = buildCoverLetterPrompt(request.jobTitle(), request.companyName(), request.jobDescription(), request.userSkills(), request.userExperience());
        String result;
        try {
            result = callGemini(prompt);
        } catch (AiProviderException e) {
            return apiresponse.error(e.getMessage());
        }

        auditService.log(userId, "AI_DRAFT_COVER_LETTER", "ai", userId,
                Collections.singletonMap("jobTitle", request.jobTitle()),
                Map.of("output", result), httpRequest);

        return apiresponse.ok(new airesponse(result, true));
    }

    private String callGemini(String prompt) {
        if (!isAiEnabled()) {
            throw new AiProviderException("AI features are not available. GEMINI_API_KEY not configured.");
        }

        try {
            var requestBody = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", Map.of(
                            "temperature", 0.7,
                            "maxOutputTokens", 1024,
                            "topP", 0.8,
                            "topK", 40
                    )
            );

            var json = objectMapper.writeValueAsString(requestBody);
            var encodedApiKey = URLEncoder.encode(properties.getGeminiApiKey(), StandardCharsets.UTF_8);

            var request = HttpRequest.newBuilder()
                    .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
                            + GEMINI_MODEL + ":generateContent?key=" + encodedApiKey))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .timeout(Duration.ofSeconds(60))
                    .build();

            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                logger.error("Gemini request failed with HTTP status {}", response.statusCode());
                throw new AiProviderException("AI service is temporarily unavailable.");
            }

            var generatedText = objectMapper.readTree(response.body())
                    .path("candidates")
                    .path(0)
                    .path("content")
                    .path("parts")
                    .path(0)
                    .path("text")
                    .asText(null);
            if (generatedText == null || generatedText.isBlank()) {
                logger.warn("Gemini response did not contain generated text.");
                throw new AiProviderException("AI service returned an invalid response.");
            }

            return generatedText;

        } catch (java.io.IOException e) {
            logger.error("Gemini request failed due to an I/O error.");
            throw new AiProviderException("AI service is temporarily unavailable.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("Gemini request was interrupted.");
            throw new AiProviderException("AI generation was interrupted.");
        }
    }

    private static final class AiProviderException extends RuntimeException {
        private AiProviderException(String message) {
            super(message);
        }
    }

    private String buildImproveHeadlinePrompt(String current, String targetRole, String industry) {
        return String.format("""
            You are a professional career coach. Improve this LinkedIn headline to be more compelling and searchable.

            Current headline: "%s"
            Target role: %s
            Industry: %s

            Guidelines:
            - Keep it under 220 characters
            - Include relevant keywords for the target role
            - Make it specific and value-oriented
            - Use professional tone
            - Format as: Role | Key Skills | Value Proposition

            Return only the improved headline, nothing else.
            """, current, targetRole != null ? targetRole : "Not specified", industry != null ? industry : "Not specified");
    }

    private String buildImproveAboutPrompt(String current, String targetRole, String industry, String achievements) {
        return String.format("""
            You are a professional career coach. Improve this LinkedIn "About" section to be more compelling and professional.

            Current about: "%s"
            Target role: %s
            Industry: %s
            Key achievements: %s

            Guidelines:
            - Write in first person
            - 3-5 paragraphs
            - Start with a hook
            - Highlight key skills and achievements
            - Include a call to action
            - Professional but personable tone
            - Optimize for keywords

            Return only the improved about section, nothing else.
            """, current, targetRole != null ? targetRole : "Not specified", industry != null ? industry : "Not specified", achievements != null ? achievements : "Not provided");
    }

    private String buildSuggestJobsPrompt(String skills, int experienceYears, String locations, String roles) {
        return String.format("""
            You are a career advisor. Suggest 5-7 job titles and search keywords based on this profile.

            Skills: %s
            Years of experience: %d
            Preferred locations: %s
            Preferred roles: %s

            Format as JSON:
            {
              "suggestions": [
                {"title": "Job Title", "keywords": ["keyword1", "keyword2"], "reason": "Why this fits"}
              ]
            }

            Return only the JSON, nothing else.
            """, skills, experienceYears, locations != null ? locations : "Any", roles != null ? roles : "Any");
    }

    private String buildResumeFeedbackPrompt(String resumeText, String targetRole) {
        return String.format("""
            You are a professional resume reviewer. Provide constructive feedback on this resume.

            Resume content: %s
            Target role: %s

            Provide feedback on:
            1. Overall structure and formatting
            2. Keyword optimization for ATS
            3. Quantifiable achievements
            4. Missing sections or information
            5. Specific improvements for the target role

            Be specific, actionable, and encouraging. Return as markdown.
            """, resumeText, targetRole != null ? targetRole : "General");
    }

    private String buildCoverLetterPrompt(String jobTitle, String companyName, String jobDescription, String userSkills, String userExperience) {
        return String.format("""
            You are a professional cover letter writer. Write a compelling cover letter.

            Job title: %s
            Company: %s
            Job description: %s
            Candidate skills: %s
            Candidate experience: %s

            Guidelines:
            - Address hiring manager professionally
            - Hook in first paragraph
            - Match 2-3 key requirements with specific examples
            - Show company knowledge
            - Professional closing with call to action
            - 3-4 paragraphs, ~300 words
            - Professional tone

            Return only the cover letter, nothing else.
            """, jobTitle, companyName, jobDescription, userSkills, userExperience);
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

    public record improveheadlinerequest(
            String currentHeadline,
            String targetRole,
            String industry
    ) {}

    public record improveaboutrequest(
            String currentAbout,
            String targetRole,
            String industry,
            String keyAchievements
    ) {}

    public record suggestjobsrequest(
            String skills,
            int experienceYears,
            String preferredLocations,
            String preferredRoles
    ) {}

    public record resumefeedbackrequest(
            String resumeText,
            String targetRole
    ) {}

    public record draftcoverletterrequest(
            String jobTitle,
            String companyName,
            String jobDescription,
            String userSkills,
            String userExperience
    ) {}

    public record airesponse(
            String result,
            boolean aiGenerated
    ) {}
}