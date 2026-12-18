package com.airesumeanalyzer.controller;

import com.airesumeanalyzer.config.AppProperties;
import com.airesumeanalyzer.dto.HealthResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;
    private final AppProperties appProperties;

    public HealthController(JdbcTemplate jdbcTemplate, AppProperties appProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.appProperties = appProperties;
    }

    @GetMapping
    public HealthResponse health() {
        boolean dbOk = false;
        try {
            Integer one = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            dbOk = one != null && one == 1;
        } catch (Exception ignored) {
            dbOk = false;
        }

        boolean geminiConfigured = appProperties.getGemini().isConfigured();
        return new HealthResponse(
                dbOk ? "UP" : "DEGRADED",
                dbOk,
                geminiConfigured,
                appProperties.getGemini().getNormalizedModel(),
                geminiConfigured ? "LIVE_GEMINI" : "DEMO_MODE",
                Instant.now()
        );
    }
}
