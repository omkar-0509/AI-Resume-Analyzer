import { useCallback, useEffect, useState } from 'react';
import {
  Upload,
  Sparkles,
  Database,
  Cpu,
  History,
  FileCheck2,
  Loader2,
  AlertCircle,
} from 'lucide-react';
import {
  analyzeResume,
  deleteResume,
  getGeminiStatus,
  getHealth,
  getResume,
  getStats,
  isLiveGeminiMode,
  listResumes,
} from './api/client';
import AnalysisReport from './components/AnalysisReport';
import HistoryPanel from './components/HistoryPanel';

const SAMPLE_RESUME_TEXT = `Omkar Shewale
omkar@example.com | Pune, India
Summary: Full Stack Software Engineer with 3 years of experience building scalable REST APIs and modern React web applications.
Skills: Java, Spring Boot, MySQL, React.js, JavaScript, REST APIs, Git, Maven, HTML, CSS
Experience:
- Software Engineer at TechNova (2023-2026): Designed Java Spring Boot microservices backed by MySQL, reducing query latency by 35% and serving 50k+ daily requests. Built responsive React dashboards.
- Junior Developer at WebCraft (2022-2023): Implemented automated JUnit tests and CI pipelines.
Education: B.E. in Computer Engineering`;

const SAMPLE_JOB_TITLE = 'Senior Full Stack Java & React Developer';
const SAMPLE_JOB_DESCRIPTION = `We are hiring a Full Stack Developer proficient in Java, Spring Boot, React.js, MySQL, Docker, and cloud deployment (AWS).
Responsibilities include designing REST APIs, optimizing relational database schemas, integrating LLM/Gemini AI capabilities, writing automated tests, and collaborating with product teams.`;

export default function App() {
  const [health, setHealth] = useState(null);
  const [file, setFile] = useState(null);
  const [candidateName, setCandidateName] = useState('');
  const [jobTitle, setJobTitle] = useState('');
  const [jobDescription, setJobDescription] = useState('');
  const [allowFallback, setAllowFallback] = useState(true);

  const [activeTab, setActiveTab] = useState('report');
  const [currentAnalysis, setCurrentAnalysis] = useState(null);
  const [history, setHistory] = useState([]);
  const [stats, setStats] = useState(null);
  const [searchTerm, setSearchTerm] = useState('');

  const [submitting, setSubmitting] = useState(false);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const [liveCallStatus, setLiveCallStatus] = useState('idle');
  const [error, setError] = useState('');

  const refreshHealth = useCallback(async () => {
    try {
      const data = await getHealth();
      setHealth(data);
    } catch {
      setHealth({ status: 'DOWN', databaseConnected: false, geminiConfigured: false });
    }
  }, []);

  const refreshHistoryAndStats = useCallback(async (query = '') => {
    setLoadingHistory(true);
    try {
      const [items, statData] = await Promise.all([listResumes(query), getStats()]);
      setHistory(items || []);
      setStats(statData || null);
    } catch {
      // Backend might be starting or DB credentials missing
    } finally {
      setLoadingHistory(false);
    }
  }, []);

  useEffect(() => {
    refreshHealth();
    refreshHistoryAndStats('');
  }, [refreshHealth, refreshHistoryAndStats]);

  useEffect(() => {
    const timer = setTimeout(() => {
      refreshHistoryAndStats(searchTerm);
    }, 250);
    return () => clearTimeout(timer);
  }, [searchTerm, refreshHistoryAndStats]);

  const handleLoadSample = () => {
    const sampleBlob = new Blob([SAMPLE_RESUME_TEXT], { type: 'text/plain' });
    const sampleFile = new File([sampleBlob], 'sample_resume.txt', { type: 'text/plain' });
    setFile(sampleFile);
    setCandidateName('Omkar Shewale');
    setJobTitle(SAMPLE_JOB_TITLE);
    setJobDescription(SAMPLE_JOB_DESCRIPTION);
    setError('');
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (!file) {
      setError('Please select a resume file (.pdf, .docx, .txt, or .md).');
      return;
    }
    if (!jobTitle.trim() || !jobDescription.trim()) {
      setError('Please enter both the target job title and job description.');
      return;
    }

    setSubmitting(true);
    try {
      const result = await analyzeResume({
        file,
        jobTitle,
        jobDescription,
        candidateName,
        allowFallback,
      });
      if (isLiveGeminiMode(result?.analysisMode)) {
        setLiveCallStatus('connected');
      }
      setCurrentAnalysis(result);
      setActiveTab('report');
      await refreshHistoryAndStats(searchTerm);
    } catch (err) {
      if (health?.geminiConfigured) {
        setLiveCallStatus('error');
      }
      setError(err.message || 'Analysis failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleSelectHistory = async (id) => {
    setError('');
    try {
      const detail = await getResume(id);
      setCurrentAnalysis(detail);
      setActiveTab('report');
    } catch (err) {
      setError(err.message || 'Failed to load analysis.');
    }
  };

  const handleDeleteHistory = async (id) => {
    setError('');
    try {
      await deleteResume(id);
      if (currentAnalysis?.id === id) {
        setCurrentAnalysis(null);
      }
      await refreshHistoryAndStats(searchTerm);
    } catch (err) {
      setError(err.message || 'Failed to delete analysis.');
    }
  };

  return (
    <div className="app-shell">
      <header className="top-bar">
        <div className="brand">
          <div className="brand-icon">
            <Sparkles size={20} />
          </div>
          <div>
            <h1>AI Resume Analyzer</h1>
            <p>React.js · Java Spring Boot · MySQL · Gemini AI</p>
          </div>
        </div>

        <div className="status-pills">
          <span className={`status-pill ${health?.databaseConnected ? 'ok' : 'warn'}`}>
            <Database size={14} />
            MySQL: {health?.databaseConnected ? 'Connected' : 'Unavailable'}
          </span>
          {(() => {
            const geminiStatus = getGeminiStatus({ health, liveCallStatus });
            return (
              <span
                className={`status-pill ${geminiStatus.tone}`}
                title={health?.geminiModel ? `Model: ${health.geminiModel}` : undefined}
              >
                <Cpu size={14} />
                Gemini AI: {geminiStatus.label}
              </span>
            );
          })()}
        </div>
      </header>

      <main className="workspace-grid">
        <section className="panel form-panel">
          <div className="panel-header">
            <h2>Analyze Resume</h2>
            <button type="button" className="ghost-btn" onClick={handleLoadSample}>
              Load Sample
            </button>
          </div>

          <form onSubmit={handleSubmit} className="analyze-form">
            <label className="dropzone">
              <input
                type="file"
                accept=".pdf,.docx,.txt,.md"
                onChange={(e) => setFile(e.target.files?.[0] || null)}
              />
              {file ? (
                <div className="file-selected">
                  <FileCheck2 size={24} className="icon-green" />
                  <strong>{file.name}</strong>
                  <span>{(file.size / 1024).toFixed(1)} KB — Click to replace</span>
                </div>
              ) : (
                <div className="file-placeholder">
                  <Upload size={24} />
                  <strong>Click to upload resume</strong>
                  <span>Supports PDF, DOCX, TXT, MD (max 10MB)</span>
                </div>
              )}
            </label>

            <div className="field">
              <label htmlFor="candidateName">Candidate Name (optional)</label>
              <input
                id="candidateName"
                type="text"
                placeholder="Auto-detected if left blank"
                value={candidateName}
                onChange={(e) => setCandidateName(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="jobTitle">Target Job Title *</label>
              <input
                id="jobTitle"
                type="text"
                placeholder="e.g., Full Stack Java Developer"
                value={jobTitle}
                onChange={(e) => setJobTitle(e.target.value)}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="jobDescription">Target Job Description *</label>
              <textarea
                id="jobDescription"
                rows={7}
                placeholder="Paste the job responsibilities, required skills, and qualifications..."
                value={jobDescription}
                onChange={(e) => setJobDescription(e.target.value)}
                required
              />
            </div>

            {!health?.geminiConfigured && (
              <label className="checkbox-row">
                <input
                  type="checkbox"
                  checked={allowFallback}
                  onChange={(e) => setAllowFallback(e.target.checked)}
                />
                <span>Use local heuristic fallback while GEMINI_API_KEY is unset</span>
              </label>
            )}

            {error && (
              <div className="error-banner">
                <AlertCircle size={16} />
                <span>{error}</span>
              </div>
            )}

            <button type="submit" className="primary-btn" disabled={submitting}>
              {submitting ? (
                <>
                  <Loader2 size={17} className="spin" /> Analyzing Resume...
                </>
              ) : (
                <>
                  <Sparkles size={17} /> Run AI Analysis
                </>
              )}
            </button>
          </form>
        </section>

        <section className="panel output-panel">
          <div className="tabs-bar">
            <button
              type="button"
              className={`tab-btn ${activeTab === 'report' ? 'active' : ''}`}
              onClick={() => setActiveTab('report')}
            >
              <Sparkles size={15} /> Analysis Report
            </button>
            <button
              type="button"
              className={`tab-btn ${activeTab === 'history' ? 'active' : ''}`}
              onClick={() => setActiveTab('history')}
            >
              <History size={15} /> Saved History ({history.length})
            </button>
          </div>

          <div className="tab-body">
            {activeTab === 'report' ? (
              <AnalysisReport analysis={currentAnalysis} />
            ) : (
              <HistoryPanel
                history={history}
                stats={stats}
                searchTerm={searchTerm}
                onSearchChange={setSearchTerm}
                selectedId={currentAnalysis?.id}
                onSelect={handleSelectHistory}
                onDelete={handleDeleteHistory}
                loading={loadingHistory}
              />
            )}
          </div>
        </section>
      </main>
    </div>
  );
}
