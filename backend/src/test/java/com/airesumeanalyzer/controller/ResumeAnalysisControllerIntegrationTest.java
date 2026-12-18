package com.airesumeanalyzer.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResumeAnalysisControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void healthEndpointReportsDatabaseUp() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.databaseConnected").value(true));
    }

    @Test
    void fullResumeLifecycleAnalyzeListGetStatsDelete() throws Exception {
        MockMultipartFile resume = new MockMultipartFile(
                "file",
                "sample-resume.txt",
                "text/plain",
                ("Omkar Shewale\nomkar@example.com\nExperience: 3 years building Java Spring Boot microservices, React dashboards, and MySQL schemas. Improved API throughput by 35%.\nSkills: Java, Spring Boot, React, MySQL, Git\nEducation: B.E. Computer Engineering")
                        .getBytes(StandardCharsets.UTF_8)
        );

        MvcResult createResult = mockMvc.perform(multipart("/api/resumes/analyze")
                        .file(resume)
                        .param("jobTitle", "Full Stack Java Developer")
                        .param("jobDescription", "Seeking Java, Spring Boot, React, MySQL, Docker, Kubernetes experience.")
                        .param("allowFallback", "true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.originalFilename").value("sample-resume.txt"))
                .andExpect(jsonPath("$.jobTitle").value("Full Stack Java Developer"))
                .andExpect(jsonPath("$.matchScore").isNumber())
                .andExpect(jsonPath("$.atsScore").isNumber())
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long id = created.get("id").asLong();
        assertThat(id).isPositive();

        mockMvc.perform(get("/api/resumes").param("search", "Full Stack"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));

        mockMvc.perform(get("/api/resumes/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.strengths").isArray())
                .andExpect(jsonPath("$.recommendations").isArray());

        mockMvc.perform(get("/api/resumes/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAnalyses").value(1));

        mockMvc.perform(delete("/api/resumes/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/resumes/" + id))
                .andExpect(status().isNotFound());
    }
}
