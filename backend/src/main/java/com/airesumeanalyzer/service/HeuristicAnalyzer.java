package com.airesumeanalyzer.service;

import com.airesumeanalyzer.dto.GeminiAnalysisResult;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic keyword & structure analyzer used only when GEMINI_API_KEY is not configured
 * and heuristic fallback is enabled. Results are explicitly tagged LOCAL_HEURISTIC.
 */
@Component
public class HeuristicAnalyzer {

    private static final Set<String> STOP_WORDS = Set.of(
            "and", "the", "for", "with", "that", "this", "from", "your", "you", "are", "our",
            "will", "have", "has", "was", "were", "can", "able", "about", "into", "over",
            "such", "their", "they", "them", "been", "being", "than", "then", "also", "more",
            "must", "should", "would", "could", "work", "working", "years", "year", "experience",
            "role", "team", "skills", "required", "preferred", "strong", "knowledge", "using"
    );

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-zA-Z][a-zA-Z0-9.+#/-]{1,30}");
    private static final Pattern METRIC_PATTERN = Pattern.compile("\\b\\d+(?:%|\\+|x|k|m)?\\b", Pattern.CASE_INSENSITIVE);

    public GeminiAnalysisResult analyze(String resumeText, String jobTitle, String jobDescription, String providedCandidateName) {
        String resumeLower = resumeText.toLowerCase(Locale.ROOT);
        List<String> jdKeywords = extractKeywords(jobTitle + " " + jobDescription, 18);

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String kw : jdKeywords) {
            if (resumeLower.contains(kw.toLowerCase(Locale.ROOT))) {
                matched.add(kw);
            } else {
                missing.add(kw);
            }
        }

        int keywordRatio = jdKeywords.isEmpty() ? 55 : (int) Math.round((matched.size() * 100.0) / jdKeywords.size());
        int matchScore = clamp(Math.max(25, keywordRatio));

        boolean hasEmail = resumeLower.contains("@");
        boolean hasExperience = resumeLower.contains("experience") || resumeLower.contains("employment") || resumeLower.contains("work");
        boolean hasEducation = resumeLower.contains("education") || resumeLower.contains("bachelor") || resumeLower.contains("master") || resumeLower.contains("degree");
        boolean hasSkillsSection = resumeLower.contains("skills") || resumeLower.contains("technologies");
        boolean hasMetrics = METRIC_PATTERN.matcher(resumeText).find();

        int structureScore = 40
                + (hasEmail ? 15 : 0)
                + (hasExperience ? 15 : 0)
                + (hasEducation ? 15 : 0)
                + (hasSkillsSection ? 15 : 0);
        int impactScore = hasMetrics ? 78 : 48;
        int experienceScore = clamp((matchScore + (hasExperience ? 80 : 45)) / 2);
        int atsScore = clamp((int) Math.round(structureScore * 0.55 + matchScore * 0.45));

        List<String> strengths = new ArrayList<>();
        if (!matched.isEmpty()) {
            strengths.add("Matches " + matched.size() + " key terms from the job description (" + String.join(", ", matched.stream().limit(5).toList()) + ").");
        }
        if (hasMetrics) {
            strengths.add("Includes quantified details or metrics in resume content.");
        }
        if (hasSkillsSection && hasExperience) {
            strengths.add("Contains clear Experience and Skills sections suitable for ATS parsing.");
        }
        if (strengths.isEmpty()) {
            strengths.add("Readable plain-text structure extracted cleanly for evaluation.");
        }

        List<String> weaknesses = new ArrayList<>();
        if (!missing.isEmpty()) {
            weaknesses.add("Missing or unmentioned role keywords: " + String.join(", ", missing.stream().limit(6).toList()) + ".");
        }
        if (!hasMetrics) {
            weaknesses.add("Limited quantified impact metrics (percentages, scale, latency, revenue).");
        }
        if (!hasEmail) {
            weaknesses.add("Contact email address was not clearly detected in the extracted text.");
        }

        List<String> recommendations = new ArrayList<>();
        if (!missing.isEmpty()) {
            recommendations.add("Incorporate relevant missing skills/terms honestly into project bullets where applicable: " + String.join(", ", missing.stream().limit(5).toList()) + ".");
        }
        recommendations.add("Tailor the top professional summary directly toward the '" + jobTitle + "' role.");
        recommendations.add("Add measurable outcomes (e.g., % improvement, users served, time saved) to recent work bullets.");

        Map<String, Integer> sectionScores = new LinkedHashMap<>();
        sectionScores.put("skillsMatch", matchScore);
        sectionScores.put("experienceRelevance", experienceScore);
        sectionScores.put("atsFormatting", clamp(structureScore));
        sectionScores.put("impactAndMetrics", impactScore);

        String candidateName = (providedCandidateName != null && !providedCandidateName.isBlank())
                ? providedCandidateName.trim()
                : guessCandidateName(resumeText);

        String summary = String.format(
                "Offline heuristic evaluation for '%s': matched %d of %d extracted job-description keywords (Match %d%%, ATS %d%%). Configure GEMINI_API_KEY for full semantic Gemini AI evaluation.",
                jobTitle, matched.size(), jdKeywords.size(), matchScore, atsScore
        );

        return new GeminiAnalysisResult(
                candidateName,
                matchScore,
                atsScore,
                summary,
                strengths,
                weaknesses,
                matched,
                missing,
                recommendations,
                sectionScores,
                "local-heuristic-v1",
                "LOCAL_HEURISTIC"
        );
    }

    private List<String> extractKeywords(String text, int limit) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Matcher matcher = TOKEN_PATTERN.matcher(text);
        while (matcher.find()) {
            String token = matcher.group().replaceAll("^[.+/-]+|[.+/-]+$", "");
            String lower = token.toLowerCase(Locale.ROOT);
            if (lower.length() < 3 || STOP_WORDS.contains(lower)) {
                continue;
            }
            counts.merge(token, 1, Integer::sum);
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
    }

    private String guessCandidateName(String resumeText) {
        return Arrays.stream(resumeText.split("\n"))
                .map(String::trim)
                .filter(line -> !line.isBlank() && !line.contains("@") && line.length() <= 50)
                .findFirst()
                .orElse("Candidate");
    }

    private int clamp(int score) {
        return Math.max(0, Math.min(100, score));
    }
}
