package com.airesumeanalyzer.service;

import com.airesumeanalyzer.dto.*;
import com.airesumeanalyzer.entity.ResumeAnalysis;
import com.airesumeanalyzer.exception.BadRequestException;
import com.airesumeanalyzer.exception.ResourceNotFoundException;
import com.airesumeanalyzer.repository.ResumeAnalysisRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@Service
public class ResumeAnalysisService {

    private static final int PREVIEW_LIMIT = 1500;

    private final ResumeTextExtractorService textExtractorService;
    private final GeminiAnalysisService geminiAnalysisService;
    private final ResumeAnalysisRepository repository;
    private final ObjectMapper objectMapper;

    public ResumeAnalysisService(
            ResumeTextExtractorService textExtractorService,
            GeminiAnalysisService geminiAnalysisService,
            ResumeAnalysisRepository repository,
            ObjectMapper objectMapper
    ) {
        this.textExtractorService = textExtractorService;
        this.geminiAnalysisService = geminiAnalysisService;
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ResumeAnalysisResponse analyzeAndSave(
            MultipartFile file,
            String jobTitle,
            String jobDescription,
            String candidateName,
            boolean allowFallback
    ) {
        if (jobTitle == null || jobTitle.isBlank()) {
            throw new BadRequestException("Job title is required.");
        }
        if (jobDescription == null || jobDescription.isBlank()) {
            throw new BadRequestException("Job description is required.");
        }

        ResumeTextExtractorService.ExtractionResult extracted = textExtractorService.extract(file);
        GeminiAnalysisResult aiResult = geminiAnalysisService.analyze(
                extracted.text(),
                jobTitle.trim(),
                jobDescription.trim(),
                candidateName,
                allowFallback
        );

        ResumeAnalysis entity = new ResumeAnalysis();
        entity.setCandidateName(aiResult.candidateName());
        entity.setOriginalFilename(extracted.filename());
        entity.setFileType(extracted.fileType());
        entity.setFileSizeBytes(extracted.fileSizeBytes());
        entity.setJobTitle(jobTitle.trim());
        entity.setJobDescription(jobDescription.trim());
        entity.setExtractedText(extracted.text());
        entity.setMatchScore(aiResult.matchScore());
        entity.setAtsScore(aiResult.atsScore());
        entity.setSummary(aiResult.summary());
        entity.setStrengthsJson(toJson(aiResult.strengths()));
        entity.setWeaknessesJson(toJson(aiResult.weaknesses()));
        entity.setMatchedKeywordsJson(toJson(aiResult.matchedKeywords()));
        entity.setMissingKeywordsJson(toJson(aiResult.missingKeywords()));
        entity.setRecommendationsJson(toJson(aiResult.recommendations()));
        entity.setSectionScoresJson(toJson(aiResult.sectionScores()));
        entity.setModelUsed(aiResult.modelUsed());
        entity.setAnalysisMode(aiResult.analysisMode());

        ResumeAnalysis saved = repository.save(entity);
        return toDetailResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ResumeSummaryItem> listHistory(String search) {
        List<ResumeAnalysis> rows = (search == null || search.isBlank())
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.searchByTerm(search.trim());

        return rows.stream()
                .map(r -> new ResumeSummaryItem(
                        r.getId(),
                        r.getCandidateName(),
                        r.getOriginalFilename(),
                        r.getFileType(),
                        r.getJobTitle(),
                        r.getMatchScore(),
                        r.getAtsScore(),
                        r.getAnalysisMode(),
                        r.getModelUsed(),
                        r.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeAnalysisResponse getById(Long id) {
        ResumeAnalysis entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Resume analysis not found with id " + id));
        return toDetailResponse(entity);
    }

    @Transactional
    public void deleteById(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Resume analysis not found with id " + id);
        }
        repository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public DashboardStatsResponse getStats() {
        List<ResumeAnalysis> all = repository.findAll();
        long total = all.size();
        if (total == 0) {
            return new DashboardStatsResponse(0, 0.0, 0.0, 0, 0, List.of());
        }

        double avgMatch = all.stream().mapToInt(ResumeAnalysis::getMatchScore).average().orElse(0.0);
        double avgAts = all.stream().mapToInt(ResumeAnalysis::getAtsScore).average().orElse(0.0);
        long geminiCount = all.stream()
                .filter(r -> "LIVE_GEMINI".equals(r.getAnalysisMode()) || "GEMINI_AI".equals(r.getAnalysisMode()))
                .count();
        long fallbackCount = total - geminiCount;

        Map<String, Integer> missingFreq = new HashMap<>();
        for (ResumeAnalysis row : all) {
            for (String kw : readList(row.getMissingKeywordsJson())) {
                missingFreq.merge(kw, 1, Integer::sum);
            }
        }
        List<String> topMissing = missingFreq.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(8)
                .map(Map.Entry::getKey)
                .toList();

        return new DashboardStatsResponse(
                total,
                Math.round(avgMatch * 10.0) / 10.0,
                Math.round(avgAts * 10.0) / 10.0,
                geminiCount,
                fallbackCount,
                topMissing
        );
    }

    private ResumeAnalysisResponse toDetailResponse(ResumeAnalysis r) {
        String text = r.getExtractedText();
        String preview = text.length() > PREVIEW_LIMIT ? text.substring(0, PREVIEW_LIMIT) + "..." : text;

        return new ResumeAnalysisResponse(
                r.getId(),
                r.getCandidateName(),
                r.getOriginalFilename(),
                r.getFileType(),
                r.getFileSizeBytes(),
                r.getJobTitle(),
                r.getJobDescription(),
                preview,
                r.getMatchScore(),
                r.getAtsScore(),
                r.getSummary(),
                readList(r.getStrengthsJson()),
                readList(r.getWeaknessesJson()),
                readList(r.getMatchedKeywordsJson()),
                readList(r.getMissingKeywordsJson()),
                readList(r.getRecommendationsJson()),
                readIntMap(r.getSectionScoresJson()),
                r.getModelUsed(),
                r.getAnalysisMode(),
                r.getCreatedAt()
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize analysis field", ex);
        }
    }

    private List<String> readList(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException ex) {
            return List.of();
        }
    }

    private Map<String, Integer> readIntMap(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException ex) {
            return Map.of();
        }
    }
}
