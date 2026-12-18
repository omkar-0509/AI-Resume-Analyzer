package com.airesumeanalyzer.dto;

import java.time.Instant;

public record ResumeSummaryItem(
        Long id,
        String candidateName,
        String originalFilename,
        String fileType,
        String jobTitle,
        int matchScore,
        int atsScore,
        String analysisMode,
        String modelUsed,
        Instant createdAt
) {
}
