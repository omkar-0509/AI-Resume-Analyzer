package com.airesumeanalyzer.service;

import com.airesumeanalyzer.config.AppProperties;
import com.airesumeanalyzer.dto.GeminiAnalysisResult;
import com.airesumeanalyzer.exception.BadRequestException;
import com.airesumeanalyzer.exception.ExternalServiceException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiAnalysisServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HeuristicAnalyzer heuristicAnalyzer = new HeuristicAnalyzer();

    @Test
    void callsGeminiApiWithHeaderKeyAndParsesStructuredJson() {
        AppProperties props = configuredProps();

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        String innerJson = """
                {
                  "candidateName": "Omkar Shewale",
                  "matchScore": 88,
                  "atsScore": 91,
                  "summary": "Strong backend and React match.",
                  "strengths": ["Spring Boot REST APIs", "MySQL optimization"],
                  "weaknesses": ["No Kubernetes listed"],
                  "matchedKeywords": ["Java", "Spring Boot", "MySQL", "React"],
                  "missingKeywords": ["Kubernetes", "Docker"],
                  "recommendations": ["Add Docker containerization bullets"],
                  "sectionScores": {
                    "skillsMatch": 90,
                    "experienceRelevance": 85,
                    "atsFormatting": 92,
                    "impactAndMetrics": 87
                  }
                }
                """;

        String apiWrapper = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": %s
                          }
                        ]
                      }
                    }
                  ]
                }
                """.formatted(quoteJson(innerJson));

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"))
                .andExpect(header("x-goog-api-key", "secret-test-key"))
                .andRespond(withSuccess(apiWrapper, MediaType.APPLICATION_JSON));

        GeminiAnalysisService service = new GeminiAnalysisService(builder, props, objectMapper, heuristicAnalyzer);
        GeminiAnalysisResult result = service.analyze("Java Spring Boot React MySQL", "Full Stack Engineer", "Need Java Spring Boot React MySQL Docker", null, false);

        server.verify();
        assertThat(result.analysisMode()).isEqualTo("LIVE_GEMINI");
        assertThat(result.modelUsed()).isEqualTo("gemini-3.8-flash");
        assertThat(result.candidateName()).isEqualTo("Omkar Shewale");
        assertThat(result.matchScore()).isEqualTo(88);
        assertThat(result.atsScore()).isEqualTo(91);
        assertThat(result.matchedKeywords()).contains("Spring Boot", "MySQL");
        assertThat(result.missingKeywords()).contains("Docker");
    }

    @Test
    void stripsDuplicateModelsPrefixAndTrailingSlash() {
        AppProperties props = configuredProps();
        props.getGemini().setModel("models/gemini-3.8-flash");
        props.getGemini().setBaseUrl("https://generativelanguage.googleapis.com/v1beta/");

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        String innerJson = """
                {
                  "candidateName": "Test Candidate",
                  "matchScore": 80,
                  "atsScore": 85,
                  "summary": "Good match.",
                  "strengths": ["Java"],
                  "weaknesses": ["Docker"],
                  "matchedKeywords": ["Java"],
                  "missingKeywords": ["Docker"],
                  "recommendations": ["Add Docker"],
                  "sectionScores": {
                    "skillsMatch": 80,
                    "experienceRelevance": 80,
                    "atsFormatting": 85,
                    "impactAndMetrics": 85
                  }
                }
                """;
        String apiWrapper = """
                {"candidates":[{"content":{"parts":[{"text":%s}]}}]}
                """.formatted(quoteJson(innerJson));

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"))
                .andExpect(header("x-goog-api-key", "secret-test-key"))
                .andRespond(withSuccess(apiWrapper, MediaType.APPLICATION_JSON));

        GeminiAnalysisService service = new GeminiAnalysisService(builder, props, objectMapper, heuristicAnalyzer);
        GeminiAnalysisResult result = service.analyze("Java", "Java Dev", "Java Docker", null, true);

        server.verify();
        assertThat(result.modelUsed()).isEqualTo("gemini-3.8-flash");
        assertThat(result.analysisMode()).isEqualTo("LIVE_GEMINI");
    }

    @Test
    void handlesRateLimitWithoutExposingApiKeyOrFallingBackSilently() {
        AppProperties props = configuredProps();

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        GeminiAnalysisService service = new GeminiAnalysisService(builder, props, objectMapper, heuristicAnalyzer);

        assertThatThrownBy(() -> service.analyze("Resume", "Engineer", "JD", null, true))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("rate limit")
                .hasMessageNotContaining("secret-test-key");
    }

    @Test
    void handlesNotFoundWithoutExposingApiKeyOrFallingBackSilently() {
        AppProperties props = configuredProps();

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        GeminiAnalysisService service = new GeminiAnalysisService(builder, props, objectMapper, heuristicAnalyzer);

        assertThatThrownBy(() -> service.analyze("Resume", "Engineer", "JD", null, true))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("HTTP 404")
                .hasMessageContaining("gemini-3.8-flash")
                .hasMessageNotContaining("secret-test-key");
    }

    @Test
    void handlesInvalidAuthWithoutExposingApiKey() {
        AppProperties props = configuredProps();

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        GeminiAnalysisService service = new GeminiAnalysisService(builder, props, objectMapper, heuristicAnalyzer);

        assertThatThrownBy(() -> service.analyze("Resume", "Engineer", "JD", null, true))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("authentication failed")
                .hasMessageNotContaining("secret-test-key");
    }

    @Test
    void rejectsIncompleteGeminiJsonBeforePersistence() {
        AppProperties props = configuredProps();
        GeminiAnalysisService service = new GeminiAnalysisService(RestClient.builder(), props, objectMapper, heuristicAnalyzer);

        String invalidWrapper = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"candidateName\\": \\"Test\\"}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        assertThatThrownBy(() -> service.parseGeminiResponse(invalidWrapper, "gemini-3.8-flash", null))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("missing numeric matchScore");
    }

    @Test
    void usesHeuristicFallbackWhenApiKeyMissingAndAllowed() {
        AppProperties props = new AppProperties();
        props.getGemini().setApiKey("");

        GeminiAnalysisService service = new GeminiAnalysisService(RestClient.builder(), props, objectMapper, heuristicAnalyzer);
        GeminiAnalysisResult result = service.analyze(
                "Jane Doe\njane@example.com\nExperience: Built Java Spring Boot APIs with MySQL reducing latency by 40%.\nSkills: Java, Spring Boot, MySQL, React\nEducation: B.Tech CS",
                "Backend Engineer",
                "Looking for Java, Spring Boot, MySQL, Docker, AWS",
                null,
                true
        );

        assertThat(result.analysisMode()).isEqualTo("LOCAL_HEURISTIC");
        assertThat(result.matchedKeywords()).contains("Java", "Spring", "Boot", "MySQL");
    }

    @Test
    void throwsWhenApiKeyMissingAndFallbackDisabled() {
        AppProperties props = new AppProperties();
        props.getGemini().setApiKey("");

        GeminiAnalysisService service = new GeminiAnalysisService(RestClient.builder(), props, objectMapper, heuristicAnalyzer);
        assertThatThrownBy(() -> service.analyze("Resume text", "Engineer", "Job desc", null, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("GEMINI_API_KEY");
    }

    private AppProperties configuredProps() {
        AppProperties props = new AppProperties();
        props.getGemini().setApiKey("secret-test-key");
        props.getGemini().setModel("gemini-3.8-flash");
        props.getGemini().setBaseUrl("https://generativelanguage.googleapis.com/v1beta");
        return props;
    }

    private String quoteJson(String raw) {
        try {
            return objectMapper.writeValueAsString(raw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
