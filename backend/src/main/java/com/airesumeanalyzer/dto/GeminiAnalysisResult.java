package com.airesumeanalyzer.dto;

import java.util.List;
import java.util.Map;

public record GeminiAnalysisResult(
        String candidateName,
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
        String analysisMode
) {
}
