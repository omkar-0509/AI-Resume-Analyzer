import { useState } from 'react';
import {
  CheckCircle2,
  AlertTriangle,
  Sparkles,
  FileText,
  Lightbulb,
  ChevronDown,
  ChevronUp,
  Cpu,
} from 'lucide-react';
import ScoreGauge from './ScoreGauge';
import { getScoreTone, isLiveGeminiMode } from '../api/client';

const SECTION_LABELS = {
  skillsMatch: 'Skills Match',
  experienceRelevance: 'Experience Relevance',
  atsFormatting: 'ATS Formatting',
  impactAndMetrics: 'Impact & Metrics',
};

export default function AnalysisReport({ analysis }) {
  const [showResumeText, setShowResumeText] = useState(false);

  if (!analysis) {
    return (
      <div className="empty-state">
        <Sparkles size={36} className="empty-icon" />
        <h3>Ready to Analyze a Resume</h3>
        <p>
          Upload a PDF, DOCX, or TXT resume alongside a target job description to get ATS scoring,
          keyword gap insights, and actionable recommendations.
        </p>
      </div>
    );
  }

  const isGemini = isLiveGeminiMode(analysis.analysisMode);

  return (
    <div className="report-container">
      <div className="report-header">
        <div>
          <div className="report-badges">
            <span className={`mode-badge ${isGemini ? 'mode-gemini' : 'mode-heuristic'}`}>
              <Cpu size={13} />
              {isGemini ? `LIVE_GEMINI · ${analysis.modelUsed}` : 'LOCAL_HEURISTIC (Demo Mode)'}
            </span>
            <span className="file-badge">
              {analysis.fileType} · {Math.max(1, Math.round(analysis.fileSizeBytes / 1024))} KB
            </span>
          </div>
          <h2 className="report-title">{analysis.candidateName || 'Candidate'}</h2>
          <p className="report-subtitle">
            Target Role: <strong>{analysis.jobTitle}</strong> · File: {analysis.originalFilename}
          </p>
        </div>
        <span className="timestamp-text">
          {new Date(analysis.createdAt).toLocaleString()}
        </span>
      </div>

      {!isGemini && (
        <div className="notice-banner">
          <AlertTriangle size={16} />
          <span>
            Generated using offline heuristic scoring because <code>GEMINI_API_KEY</code> is not
            configured on the backend. Export <code>GEMINI_API_KEY</code> for semantic Gemini AI evaluation.
          </span>
        </div>
      )}

      <div className="gauges-grid">
        <ScoreGauge label="Job Match Score" score={analysis.matchScore} subtitle="Role & skill alignment" />
        <ScoreGauge label="ATS Compatibility" score={analysis.atsScore} subtitle="Structure & parsability" />
      </div>

      <section className="report-section">
        <h4>Executive Summary</h4>
        <p className="summary-text">{analysis.summary}</p>
      </section>

      {analysis.sectionScores && Object.keys(analysis.sectionScores).length > 0 && (
        <section className="report-section">
          <h4>Section Breakdown</h4>
          <div className="section-bars">
            {Object.entries(analysis.sectionScores).map(([key, value]) => (
              <div key={key} className="bar-row">
                <div className="bar-header">
                  <span>{SECTION_LABELS[key] || key}</span>
                  <span className="bar-score">{value}%</span>
                </div>
                <div className="bar-track">
                  <div
                    className={`bar-fill tone-${getScoreTone(value)}`}
                    style={{ width: `${Math.max(0, Math.min(100, value))}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      <div className="two-col-grid">
        <section className="report-section">
          <h4>Matched Keywords ({analysis.matchedKeywords?.length || 0})</h4>
          <div className="pill-group">
            {analysis.matchedKeywords?.length ? (
              analysis.matchedKeywords.map((kw, idx) => (
                <span key={idx} className="pill pill-match">{kw}</span>
              ))
            ) : (
              <span className="muted-text">No direct keyword matches detected.</span>
            )}
          </div>
        </section>

        <section className="report-section">
          <h4>Missing Keywords ({analysis.missingKeywords?.length || 0})</h4>
          <div className="pill-group">
            {analysis.missingKeywords?.length ? (
              analysis.missingKeywords.map((kw, idx) => (
                <span key={idx} className="pill pill-missing">{kw}</span>
              ))
            ) : (
              <span className="muted-text">No major keyword gaps identified.</span>
            )}
          </div>
        </section>
      </div>

      <div className="two-col-grid">
        <section className="report-section">
          <h4 className="heading-with-icon">
            <CheckCircle2 size={16} className="icon-green" /> Strengths
          </h4>
          <ul className="bullet-list">
            {analysis.strengths?.map((item, idx) => (
              <li key={idx}>{item}</li>
            ))}
          </ul>
        </section>

        <section className="report-section">
          <h4 className="heading-with-icon">
            <AlertTriangle size={16} className="icon-amber" /> Gaps &amp; Weaknesses
          </h4>
          <ul className="bullet-list">
            {analysis.weaknesses?.map((item, idx) => (
              <li key={idx}>{item}</li>
            ))}
          </ul>
        </section>
      </div>

      <section className="report-section">
        <h4 className="heading-with-icon">
          <Lightbulb size={16} className="icon-blue" /> Actionable Recommendations
        </h4>
        <ol className="numbered-list">
          {analysis.recommendations?.map((rec, idx) => (
            <li key={idx}>{rec}</li>
          ))}
        </ol>
      </section>

      <section className="report-section">
        <button
          type="button"
          className="toggle-preview-btn"
          onClick={() => setShowResumeText((prev) => !prev)}
        >
          <span className="heading-with-icon">
            <FileText size={15} /> Extracted Resume Text Preview
          </span>
          {showResumeText ? <ChevronUp size={16} /> : <ChevronDown size={16} />}
        </button>
        {showResumeText && (
          <pre className="extracted-preview">{analysis.extractedTextPreview}</pre>
        )}
      </section>
    </div>
  );
}
