package com.airesumeanalyzer.repository;

import com.airesumeanalyzer.entity.ResumeAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis, Long> {

    List<ResumeAnalysis> findAllByOrderByCreatedAtDesc();

    @Query("""
            SELECT r FROM ResumeAnalysis r
            WHERE LOWER(r.jobTitle) LIKE LOWER(CONCAT('%', :term, '%'))
               OR LOWER(COALESCE(r.candidateName, '')) LIKE LOWER(CONCAT('%', :term, '%'))
               OR LOWER(r.originalFilename) LIKE LOWER(CONCAT('%', :term, '%'))
            ORDER BY r.createdAt DESC
            """)
    List<ResumeAnalysis> searchByTerm(@Param("term") String term);
}
