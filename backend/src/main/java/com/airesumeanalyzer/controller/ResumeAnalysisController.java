package com.airesumeanalyzer.controller;

import com.airesumeanalyzer.dto.DashboardStatsResponse;
import com.airesumeanalyzer.dto.ResumeAnalysisResponse;
import com.airesumeanalyzer.dto.ResumeSummaryItem;
import com.airesumeanalyzer.service.ResumeAnalysisService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/resumes")
public class ResumeAnalysisController {

    private final ResumeAnalysisService analysisService;

    public ResumeAnalysisController(ResumeAnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeAnalysisResponse analyzeResume(
            @RequestPart("file") MultipartFile file,
            @RequestParam("jobTitle") String jobTitle,
            @RequestParam("jobDescription") String jobDescription,
            @RequestParam(value = "candidateName", required = false) String candidateName,
            @RequestParam(value = "allowFallback", defaultValue = "true") boolean allowFallback
    ) {
        return analysisService.analyzeAndSave(file, jobTitle, jobDescription, candidateName, allowFallback);
    }

    @GetMapping
    public List<ResumeSummaryItem> listResumes(@RequestParam(value = "search", required = false) String search) {
        return analysisService.listHistory(search);
    }

    @GetMapping("/stats")
    public DashboardStatsResponse getStats() {
        return analysisService.getStats();
    }

    @GetMapping("/{id}")
    public ResumeAnalysisResponse getResume(@PathVariable Long id) {
        return analysisService.getById(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteResume(@PathVariable Long id) {
        analysisService.deleteById(id);
    }
}
