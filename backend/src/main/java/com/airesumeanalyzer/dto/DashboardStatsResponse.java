package com.airesumeanalyzer.dto;

import java.util.List;

public record DashboardStatsResponse(
        long totalAnalyses,
        double averageMatchScore,
        double averageAtsScore,
        long geminiAnalyses,
        long fallbackAnalyses,
        List<String> topMissingKeywords
) {
}
