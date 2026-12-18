CREATE DATABASE IF NOT EXISTS ai_resume_analyzer
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE ai_resume_analyzer;

CREATE TABLE IF NOT EXISTS resume_analyses (
  id BIGINT NOT NULL AUTO_INCREMENT,
  candidate_name VARCHAR(160) NULL,
  original_filename VARCHAR(255) NOT NULL,
  file_type VARCHAR(32) NOT NULL,
  file_size_bytes BIGINT NOT NULL,
  job_title VARCHAR(200) NOT NULL,
  job_description LONGTEXT NOT NULL,
  extracted_text LONGTEXT NOT NULL,
  match_score INT NOT NULL,
  ats_score INT NOT NULL,
  summary TEXT NOT NULL,
  strengths_json LONGTEXT NOT NULL,
  weaknesses_json LONGTEXT NOT NULL,
  matched_keywords_json LONGTEXT NOT NULL,
  missing_keywords_json LONGTEXT NOT NULL,
  recommendations_json LONGTEXT NOT NULL,
  section_scores_json LONGTEXT NOT NULL,
  model_used VARCHAR(100) NOT NULL,
  analysis_mode VARCHAR(32) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  INDEX idx_resume_analyses_created_at (created_at),
  INDEX idx_resume_analyses_job_title (job_title)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
