# AI Resume Analyzer

An end-to-end, full-stack **AI Resume Analyzer** built with **React.js (Vite)**, **Java 25 + Spring Boot**, **MySQL**, and **Google Gemini AI (`gemini-3.8-flash`)**. Upload a resume (`.pdf`, `.docx`, `.txt`, `.md`) alongside a target job description to receive ATS compatibility scoring, skill/keyword gap analysis, structured strengths & weaknesses, and actionable resume improvement recommendations—all persisted in MySQL for searchable history and analytics.

---

## Features

- **Multi-Format Resume Parsing:** Extracts clean text from PDF (Apache PDFBox), DOCX (Apache POI), TXT, and Markdown resumes up to 10 MB.
- **Google Gemini 2.5 Flash Integration (`LIVE_GEMINI`):** Generates structured JSON evaluations (overall match score, ATS score, section breakdown, matched/missing keywords, strengths, weaknesses, and rewrite suggestions) validated before database persistence.
- **Explicit Demo Mode Fallback (`LOCAL_HEURISTIC`):** Automatically activates deterministic keyword & structure scoring when `GEMINI_API_KEY` is not set, clearly tagged as `LOCAL_HEURISTIC` so offline results are never misrepresented as live AI output.
- **Graceful Error Handling:** Surfaces rate limits (`429`), authentication failures (`401`/`403`), network timeouts, and malformed AI JSON cleanly without leaking credentials.
- **MySQL Persistence & Analytics:** Stores every analysis in `ai_resume_analyzer.resume_analyses`, powering searchable history, saved report viewing, deletion, and aggregate dashboard metrics (total runs, average match/ATS scores, top missing keywords).
- **Live Status Indicators:** Top status pills reflect MySQL connectivity (`MySQL: Connected` / `Unavailable`) and AI status (`Gemini AI: Demo Mode`, `Ready`, `Connected`, or `Request Failed`).

---

## Technologies Used

| Layer | Stack |
| :--- | :--- |
| **Frontend** | React 19, Vite 6, Lucide React, Vitest |
| **Backend** | Java 25 LTS, Spring Boot 3.5.16, Spring Data JPA, Spring Validation, RestClient |
| **Document Parsing** | Apache PDFBox 3.0.8, Apache POI 6.0.1 (`poi-ooxml`) |
| **Database** | MySQL 9.x (production), H2 in `MODE=MySQL` (automated tests) |
| **AI Model** | Google Gemini API (`gemini-3.8-flash`) |
| **Build & Tooling** | Apache Maven 3.10+, npm 11+, Git |

---

## Architecture

```
React + Vite Frontend (:5173)
   │  /api/* (Vite dev proxy)
   ▼
Spring Boot REST API (:8080)
   ├── HealthController        ──► DB ping + Gemini config status
   ├── ResumeAnalysisController
   │      ├── ResumeTextExtractorService (PDFBox / POI / UTF-8)
   │      ├── GeminiAnalysisService      ──► Google Gemini API (x-goog-api-key header)
   │      │      └── HeuristicAnalyzer   ──► Explicit LOCAL_HEURISTIC fallback
   │      └── ResumeAnalysisRepository   ──► MySQL (ai_resume_analyzer.resume_analyses)
```

For deeper schema and module details, see [PROJECT_ARCHITECTURE.md](PROJECT_ARCHITECTURE.md).

---

## Prerequisites

- **Java JDK 25** (`JAVA_HOME` configured)
- **Apache Maven 3.10+**
- **Node.js 24+** & **npm 11+**
- **MySQL Server** running locally on `127.0.0.1:3306`
- **Google Gemini API Key** *(optional — Demo Mode works without a key)*

---

## Installation Steps

1. **Clone the repository:**
   ```bash
   git clone <your-github-repo-url>
   cd "AI Resume Analyzer"
   ```

2. **Install frontend dependencies:**
   ```bash
   cd frontend
   npm install
   cd ..
   ```

3. **Verify backend dependencies & tests:**
   ```bash
   cd backend
   mvn test
   cd ..
   ```

---

## Database Setup

Initialize the `ai_resume_analyzer` schema and `resume_analyses` table safely (idempotent, does not modify unrelated databases):

```bash
mysql -h 127.0.0.1 -P 3306 -u root -p < database/schema.sql
```

> **Note:** `backend/src/main/resources/application.yml` also configures `createDatabaseIfNotExist=true` and `spring.jpa.hibernate.ddl-auto=update`.

---

## Gemini API Configuration

`GEMINI_API_KEY` is read **only on the backend** and transmitted exclusively in the `x-goog-api-key` HTTP header. It is never bundled into frontend code or logged.

**Option A — Export in your terminal (recommended):**
```zsh
read -s "DB_PASSWORD?Enter MySQL password: " && echo && export DB_PASSWORD
read -s "GEMINI_API_KEY?Enter Gemini API key: " && echo && export GEMINI_API_KEY
export GEMINI_MODEL=gemini-3.8-flash
```

**Option B — Untracked `.env` file in the project root:**
```bash
cp .env.example .env
```
Edit `.env` locally with your values (`.gitignore` excludes `.env` and `.env.*`):
```properties
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=ai_resume_analyzer
DB_USERNAME=root
DB_PASSWORD=your-mysql-password
GEMINI_API_KEY=your-gemini-api-key
GEMINI_MODEL=gemini-3.8-flash
GEMINI_TIMEOUT_SECONDS=30
```

- **With `GEMINI_API_KEY` set:** Analyses execute against `gemini-3.8-flash` (`LIVE_GEMINI`).
- **Without `GEMINI_API_KEY`:** Analyses use Demo Mode (`LOCAL_HEURISTIC`) when fallback is enabled.

---

## Backend Startup

```bash
cd backend
mvn spring-boot:run
```

Backend runs at `http://localhost:8080`. Verify health:
```bash
curl http://localhost:8080/api/health
```

---

## Frontend Startup

In a second terminal:
```bash
cd frontend
npm run dev
```

Frontend runs at `http://localhost:5173` and proxies `/api` requests to `http://localhost:8080`.

To build for production:
```bash
cd frontend
npm test
npm run build
```

---

## API Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/health` | Returns service health, `databaseConnected`, `geminiConfigured`, `geminiModel`, and `aiMode` (`LIVE_GEMINI` or `DEMO_MODE`). |
| `POST` | `/api/resumes/analyze` | `multipart/form-data` (`file`, `jobTitle`, `jobDescription`, optional `candidateName`, `allowFallback`). Extracts text, analyzes via Gemini or heuristic fallback, persists to MySQL, and returns full report (`201 Created`). |
| `GET` | `/api/resumes` | Lists saved analyses ordered newest-first. Supports optional `?search=` filter by job title, candidate name, or filename. |
| `GET` | `/api/resumes/{id}` | Returns the full saved analysis report for a given ID. |
| `DELETE` | `/api/resumes/{id}` | Deletes a saved analysis record (`204 No Content`). |
| `GET` | `/api/resumes/stats` | Returns aggregate metrics (`totalAnalyses`, `averageMatchScore`, `averageAtsScore`, `geminiAnalyses`, `fallbackAnalyses`, `topMissingKeywords`). |

---

## Screenshots

Add screenshots to `docs/screenshots/` before or after pushing to GitHub:

| View | Suggested Filename | Description |
| :--- | :--- | :--- |
| **Analyze Workspace** | `docs/screenshots/analyze-workspace.png` | Resume upload dropzone, job description form, and live MySQL / Gemini status pills |
| **Analysis Report** | `docs/screenshots/analysis-report.png` | Match & ATS score gauges, section breakdown bars, keyword gap pills, and recommendations |
| **Saved History & Stats** | `docs/screenshots/saved-history.png` | Aggregate dashboard stats, common missing keywords, and searchable MySQL history |


1. Start MySQL

Make sure MySQL Server is running.

2. Start Backend (Terminal 1)

cd "/Users/omkarshewale/Desktop/AI Resume Analyzer"
read -s "DB_PASSWORD?Enter MySQL root password: " && echo
export DB_PASSWORD
mvn -f backend/pom.xml spring-boot:run

3. Start Frontend (Terminal 2)

cd "/Users/omkarshewale/Desktop/AI Resume Analyzer"
npm run dev --prefix frontend


## Technical Skills

### Programming Languages
- Java
- JavaScript (ES6+)
- SQL
- HTML5
- CSS3

### Backend & Frameworks
- Spring Boot
- Spring Data JPA
- Hibernate
- RESTful APIs

### Frontend Development
- React.js
- Vite
- Responsive Web Design

### AI & Document Processing
- Google Gemini API
- Prompt Engineering
- Structured JSON Parsing
- Apache PDFBox
- Apache POI

### Databases
- MySQL
- H2 Database

### Testing & Development Tools
- JUnit 5
- MockMvc
- Vitest
- Maven
- npm
- Git
- GitHub
