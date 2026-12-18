package com.airesumeanalyzer.dto;

import java.time.Instant;

public record HealthResponse(
        String status,
        boolean databaseConnected,
        boolean geminiConfigured,
        String geminiModel,
        String aiMode,
        Instant timestamp
) {
}
