package com.airesumeanalyzer.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ResumeAnalysisResponse(
        Long id,
        String candidateName,
        String originalFilename,
        String fileType,
        Long fileSizeBytes,
        String jobTitle,
        String jobDescription,
        String extractedTextPreview,
        int matchScore,
        int atsScore,
        String summary,
        List<String> strengths,
        List<String> weaknesses,
        List<String> matchedKeywords,
        List<String> missingKeywords,
        List<String> recommendations,
        Map<String, Integer> sectionScores,
        String modelUsed,
        String analysisMode,
        Instant createdAt
) {
}
