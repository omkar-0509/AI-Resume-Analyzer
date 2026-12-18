package com.airesumeanalyzer.service;

import com.airesumeanalyzer.config.AppProperties;
import com.airesumeanalyzer.dto.GeminiAnalysisResult;
import com.airesumeanalyzer.exception.BadRequestException;
import com.airesumeanalyzer.exception.ExternalServiceException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.SocketTimeoutException;
import java.util.*;

@Service
public class GeminiAnalysisService {

    public static final String MODE_LIVE_GEMINI = "LIVE_GEMINI";
    public static final String MODE_LOCAL_HEURISTIC = "LOCAL_HEURISTIC";

    private final RestClient restClient;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final HeuristicAnalyzer heuristicAnalyzer;

    public GeminiAnalysisService(
            RestClient.Builder restClientBuilder,
            AppProperties appProperties,
            ObjectMapper objectMapper,
            HeuristicAnalyzer heuristicAnalyzer
    ) {
        this.restClient = restClientBuilder
                .baseUrl(appProperties.getGemini().getNormalizedBaseUrl())
                .build();
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.heuristicAnalyzer = heuristicAnalyzer;
    }

    public GeminiAnalysisResult analyze(
            String resumeText,
            String jobTitle,
            String jobDescription,
            String providedCandidateName,
            boolean allowFallback
    ) {
        if (!appProperties.getGemini().isConfigured()) {
            if (allowFallback) {
                return heuristicAnalyzer.analyze(resumeText, jobTitle, jobDescription, providedCandidateName);
            }
            throw new BadRequestException("GEMINI_API_KEY is not configured. Export GEMINI_API_KEY or enable Demo Mode fallback.");
        }

        String model = appProperties.getGemini().getNormalizedModel();
        String apiKey = appProperties.getGemini().getApiKey().trim();

        Map<String, Object> requestBody = buildGeminiRequest(resumeText, jobTitle, jobDescription);

        try {
            String rawResponse = restClient.post()
                    .uri("/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            if (rawResponse == null || rawResponse.isBlank()) {
                throw new ExternalServiceException("Gemini AI returned an empty HTTP response.");
            }

            return parseGeminiResponse(rawResponse, model, providedCandidateName);
        } catch (HttpStatusCodeException ex) {
            throw new ExternalServiceException(mapHttpError(ex, model), ex);
        } catch (ResourceAccessException ex) {
            if (hasTimeoutCause(ex)) {
                throw new ExternalServiceException("Gemini AI request timed out. Please try again.", ex);
            }
            throw new ExternalServiceException("Unable to reach Gemini AI service. Check network connectivity.", ex);
        } catch (RestClientException ex) {
            throw new ExternalServiceException("Gemini AI request failed. Please try again.", ex);
        }
    }

    public GeminiAnalysisResult parseGeminiResponse(String rawResponse, String model, String providedCandidateName) {
        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            if (textNode.isMissingNode() || textNode.asText().isBlank()) {
                throw new ExternalServiceException("Gemini AI returned an empty response payload.");
            }

            String cleanedJson = stripMarkdownFences(textNode.asText());
            JsonNode payload = objectMapper.readTree(cleanedJson);
            validatePayload(payload);

            String candidateName = (providedCandidateName != null && !providedCandidateName.isBlank())
                    ? providedCandidateName.trim()
                    : textOrDefault(payload, "candidateName", "Candidate");

            int matchScore = clamp(payload.path("matchScore").asInt());
            int atsScore = clamp(payload.path("atsScore").asInt());
            String summary = payload.path("summary").asText().trim();

            List<String> strengths = readStringList(payload.path("strengths"));
            List<String> weaknesses = readStringList(payload.path("weaknesses"));
            List<String> matchedKeywords = readStringList(payload.path("matchedKeywords"));
            List<String> missingKeywords = readStringList(payload.path("missingKeywords"));
            List<String> recommendations = readStringList(payload.path("recommendations"));

            Map<String, Integer> sectionScores = new LinkedHashMap<>();
            JsonNode sections = payload.path("sectionScores");
            sectionScores.put("skillsMatch", clamp(sections.path("skillsMatch").asInt(matchScore)));
            sectionScores.put("experienceRelevance", clamp(sections.path("experienceRelevance").asInt(matchScore)));
            sectionScores.put("atsFormatting", clamp(sections.path("atsFormatting").asInt(atsScore)));
            sectionScores.put("impactAndMetrics", clamp(sections.path("impactAndMetrics").asInt(atsScore)));

            return new GeminiAnalysisResult(
                    candidateName,
                    matchScore,
                    atsScore,
                    summary,
                    strengths,
                    weaknesses,
                    matchedKeywords,
                    missingKeywords,
                    recommendations,
                    sectionScores,
                    model,
                    MODE_LIVE_GEMINI
            );
        } catch (JsonProcessingException ex) {
            throw new ExternalServiceException("Failed to parse Gemini AI JSON output.", ex);
        }
    }

    private void validatePayload(JsonNode payload) {
        if (payload == null || !payload.isObject()) {
            throw new ExternalServiceException("Gemini AI response is not a valid JSON object.");
        }
        if (!payload.path("matchScore").isNumber() || !payload.path("atsScore").isNumber()) {
            throw new ExternalServiceException("Gemini AI response is missing numeric matchScore or atsScore.");
        }
        if (payload.path("summary").asText("").isBlank()) {
            throw new ExternalServiceException("Gemini AI response is missing an analysis summary.");
        }
        if (!payload.path("sectionScores").isObject()
                || !payload.path("strengths").isArray()
                || !payload.path("weaknesses").isArray()
                || !payload.path("matchedKeywords").isArray()
                || !payload.path("missingKeywords").isArray()
                || !payload.path("recommendations").isArray()) {
            throw new ExternalServiceException("Gemini AI response is missing required structured analysis fields.");
        }
    }

    private String mapHttpError(HttpStatusCodeException ex, String model) {
        int code = ex.getStatusCode().value();
        return switch (code) {
            case 401, 403 -> "Gemini AI authentication failed (HTTP " + code + "). Verify GEMINI_API_KEY on the backend.";
            case 404 -> "Gemini AI model or endpoint not found (HTTP 404) for model '" + model + "'. Verify GEMINI_MODEL and GEMINI_BASE_URL.";
            case 429 -> "Gemini AI rate limit exceeded (HTTP 429). Please wait a moment and try again.";
            case 400 -> "Gemini AI rejected the request payload (HTTP 400).";
            default -> "Gemini AI service returned HTTP " + code + ". Please try again.";
        };
    }

    private boolean hasTimeoutCause(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SocketTimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private Map<String, Object> buildGeminiRequest(String resumeText, String jobTitle, String jobDescription) {
        String prompt = """
                You are an expert technical recruiter and ATS resume analyzer.
                Evaluate the candidate resume against the target job title and job description.
                Be accurate, objective, and grounded strictly in the provided resume text.

                Provide:
                - candidateName: candidate's full name from the resume (or "Candidate" if absent)
                - matchScore: overall job match score (0-100)
                - atsScore: ATS compatibility score (0-100) based on structure, clarity, and keyword alignment
                - summary: concise executive evaluation including keyword analysis highlights
                - strengths: specific strengths aligned with the target role
                - weaknesses: specific gaps or weaknesses compared to the job description
                - matchedKeywords: matched technical/domain skills and keywords found in the resume
                - missingKeywords: missing skills and important job-description keywords absent from the resume
                - recommendations: actionable improvement recommendations and concrete resume bullet/section rewrite suggestions
                - sectionScores: integer 0-100 scores for skillsMatch, experienceRelevance, atsFormatting, impactAndMetrics

                Target Job Title:
                %s

                Target Job Description:
                %s

                Candidate Resume Text:
                %s
                """.formatted(jobTitle, jobDescription, resumeText);

        Map<String, Object> sectionScoreProps = Map.of(
                "skillsMatch", Map.of("type", "INTEGER"),
                "experienceRelevance", Map.of("type", "INTEGER"),
                "atsFormatting", Map.of("type", "INTEGER"),
                "impactAndMetrics", Map.of("type", "INTEGER")
        );

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("candidateName", Map.of("type", "STRING"));
        properties.put("matchScore", Map.of("type", "INTEGER"));
        properties.put("atsScore", Map.of("type", "INTEGER"));
        properties.put("summary", Map.of("type", "STRING"));
        properties.put("strengths", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        properties.put("weaknesses", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        properties.put("matchedKeywords", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        properties.put("missingKeywords", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        properties.put("recommendations", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        properties.put("sectionScores", Map.of(
                "type", "OBJECT",
                "properties", sectionScoreProps,
                "required", List.of("skillsMatch", "experienceRelevance", "atsFormatting", "impactAndMetrics")
        ));

        Map<String, Object> responseSchema = Map.of(
                "type", "OBJECT",
                "properties", properties,
                "required", List.of(
                        "candidateName", "matchScore", "atsScore", "summary",
                        "strengths", "weaknesses", "matchedKeywords", "missingKeywords",
                        "recommendations", "sectionScores"
                )
        );

        return Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of(
                        "temperature", 0.2,
                        "responseMimeType", "application/json",
                        "responseSchema", responseSchema
                )
        );
    }

    private String stripMarkdownFences(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(?:json)?\\s*", "");
            trimmed = trimmed.replaceFirst("\\s*```$", "");
        }
        return trimmed.trim();
    }

    private List<String> readStringList(JsonNode arrayNode) {
        if (!arrayNode.isArray()) {
            return List.of();
        }
        List<String> items = new ArrayList<>();
        for (JsonNode node : arrayNode) {
            String val = node.asText("").trim();
            if (!val.isBlank()) {
                items.add(val);
            }
        }
        return items;
    }

    private String textOrDefault(JsonNode node, String field, String fallback) {
        String val = node.path(field).asText("").trim();
        return val.isBlank() ? fallback : val;
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
