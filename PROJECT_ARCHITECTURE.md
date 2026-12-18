# Project Architecture — AI Resume Analyzer

## Stack Overview
- **Frontend:** React.js + Vite (`frontend/`, port `5173`, proxying `/api` -> `http://localhost:8080`)
- **Backend:** Java 25 + Spring Boot `3.5.16` + Maven (`backend/`, port `8080`)
- **Database:** MySQL (`ai_resume_analyzer` schema on `127.0.0.1:3306`; H2 MySQL-mode for automated tests)
- **AI Engine:** Google Gemini REST API (`generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` with `responseMimeType: application/json` & structured `responseSchema`), plus an explicit offline heuristic fallback mode (`LOCAL_HEURISTIC`) when `GEMINI_API_KEY` is unconfigured and fallback is requested.
- **Document Parsing:** Apache PDFBox `3.0.8` (`.pdf`), Apache POI `6.0.1` (`.docx`), plain UTF-8 text (`.txt`, `.md`).

## Directory Layout
```
AI Resume Analyzer/
├── PROJECT_PROGRESS.md
├── PROJECT_ARCHITECTURE.md
├── DEVELOPMENT_TODO.md
├── KNOWN_ISSUES.md
├── README.md
├── .env.example
├── .gitignore
├── database/
│   └── schema.sql
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/airesumeanalyzer/
│       │   ├── AiResumeAnalyzerApplication.java
│       │   ├── config/
│       │   ├── controller/
│       │   ├── dto/
│       │   ├── entity/
│       │   ├── exception/
│       │   ├── repository/
│       │   └── service/
│       ├── main/resources/application.yml
│       └── test/...
└── frontend/
    ├── package.json
    ├── vite.config.js
    ├── index.html
    └── src/
        ├── App.jsx
        ├── api/client.js
        ├── components/
        └── styles/app.css
```

## REST API Contract
- `GET /api/health` — Returns service status, database connectivity (`databaseConnected`), and Gemini API key presence (`geminiConfigured`, `geminiModel`).
- `POST /api/resumes/analyze` (`multipart/form-data`) — Fields: `file` (PDF/DOCX/TXT), `jobTitle` (required), `jobDescription` (required), `candidateName` (optional), `allowFallback` (optional boolean, default `true` when Gemini key is absent if opted in by UI). Returns full `ResumeAnalysisResponse`.
- `GET /api/resumes` — Optional `?search=` query; returns list of `ResumeSummaryItem` sorted newest-first.
- `GET /api/resumes/{id}` — Returns full `ResumeAnalysisResponse` for a saved analysis.
- `DELETE /api/resumes/{id}` — Deletes an analysis record.
- `GET /api/resumes/stats` — Returns `DashboardStatsResponse` (total analyses, avg match score, avg ATS score, mode breakdown).

## Database Schema (`ai_resume_analyzer.resume_analyses`)
- `id` (`BIGINT AUTO_INCREMENT PRIMARY KEY`)
- `candidate_name` (`VARCHAR(160)`)
- `original_filename` (`VARCHAR(255) NOT NULL`)
- `file_type` (`VARCHAR(32) NOT NULL`)
- `file_size_bytes` (`BIGINT NOT NULL`)
- `job_title` (`VARCHAR(200) NOT NULL`)
- `job_description` (`LONGTEXT NOT NULL`)
- `extracted_text` (`LONGTEXT NOT NULL`)
- `match_score` (`INT NOT NULL`)
- `ats_score` (`INT NOT NULL`)
- `summary` (`TEXT NOT NULL`)
- `strengths_json` (`LONGTEXT NOT NULL`)
- `weaknesses_json` (`LONGTEXT NOT NULL`)
- `matched_keywords_json` (`LONGTEXT NOT NULL`)
- `missing_keywords_json` (`LONGTEXT NOT NULL`)
- `recommendations_json` (`LONGTEXT NOT NULL`)
- `section_scores_json` (`LONGTEXT NOT NULL`)
- `model_used` (`VARCHAR(100) NOT NULL`)
- `analysis_mode` (`VARCHAR(32) NOT NULL`) — `GEMINI_AI` or `LOCAL_HEURISTIC`
- `created_at` (`TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`)
