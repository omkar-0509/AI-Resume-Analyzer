# Development TODO — AI Resume Analyzer

## Completed
- [x] Inspect Mac environment (Java 25, Maven 3.10.2, Node v24.13.1, npm 11.8.0, MySQL 9.3.0, Git 2.55.0)
- [x] Verify MySQL port `3306` and `ai_resume_analyzer` schema read/write/delete
- [x] Implement Spring Boot `3.5.16` backend (`PDFBox`, `POI`, `JPA/MySQL`, `GeminiAnalysisService`, `HeuristicAnalyzer`, `GlobalExceptionHandler`)
- [x] Implement React 19 + Vite 6 frontend (`App.jsx`, `ScoreGauge.jsx`, `AnalysisReport.jsx`, `HistoryPanel.jsx`, `client.js`)
- [x] Implement Gemini 3.8 Flash hardening (`x-goog-api-key` header, `models/` prefix normalization, timeouts, 404/429/401/JSON validation, `LIVE_GEMINI` vs `LOCAL_HEURISTIC`)
- [x] Pass all backend tests (`mvn test`: 13/13), frontend tests (`vitest run`: 3/3), and production build (`vite build`)
- [x] Harden `.gitignore` and write comprehensive GitHub `README.md`
- [x] Audit repository for secrets and initialize local Git repository (`main`)

## Pending (User Actions)
- [ ] Export `DB_PASSWORD` and `GEMINI_API_KEY` locally and run a live `LIVE_GEMINI` analysis to verify real Google Gemini API execution
- [ ] Add GitHub remote (`git remote add origin <url>`), commit, and push to GitHub
- [ ] Optional: capture UI screenshots in `docs/screenshots/`
