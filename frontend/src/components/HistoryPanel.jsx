import { Search, Trash2, Clock, BarChart3 } from 'lucide-react';
import { getScoreTone, isLiveGeminiMode } from '../api/client';

export default function HistoryPanel({
  history,
  stats,
  searchTerm,
  onSearchChange,
  selectedId,
  onSelect,
  onDelete,
  loading,
}) {
  return (
    <div className="history-container">
      {stats && (
        <div className="stats-strip">
          <div className="stat-box">
            <span className="stat-label">Total Analyses</span>
            <strong className="stat-value">{stats.totalAnalyses}</strong>
          </div>
          <div className="stat-box">
            <span className="stat-label">Avg Match</span>
            <strong className="stat-value">{stats.averageMatchScore}%</strong>
          </div>
          <div className="stat-box">
            <span className="stat-label">Avg ATS</span>
            <strong className="stat-value">{stats.averageAtsScore}%</strong>
          </div>
          <div className="stat-box">
            <span className="stat-label">Gemini AI Runs</span>
            <strong className="stat-value">{stats.geminiAnalyses}</strong>
          </div>
        </div>
      )}

      {stats?.topMissingKeywords?.length > 0 && (
        <div className="top-missing-bar">
          <span className="heading-with-icon">
            <BarChart3 size={14} /> Common Missing Keywords:
          </span>
          <div className="pill-group">
            {stats.topMissingKeywords.map((kw, i) => (
              <span key={i} className="pill pill-missing">{kw}</span>
            ))}
          </div>
        </div>
      )}

      <div className="search-row">
        <Search size={16} className="search-icon" />
        <input
          type="text"
          value={searchTerm}
          onChange={(e) => onSearchChange(e.target.value)}
          placeholder="Search by job title, candidate, or filename..."
          className="search-input"
        />
      </div>

      {loading ? (
        <p className="muted-text">Loading saved analyses...</p>
      ) : history.length === 0 ? (
        <div className="empty-state compact">
          <Clock size={26} className="empty-icon" />
          <p>No saved resume analyses found yet.</p>
        </div>
      ) : (
        <div className="history-list">
          {history.map((item) => (
            <div
              key={item.id}
              className={`history-item ${selectedId === item.id ? 'active' : ''}`}
              onClick={() => onSelect(item.id)}
              role="button"
              tabIndex={0}
              onKeyDown={(e) => {
                if (e.key === 'Enter' || e.key === ' ') onSelect(item.id);
              }}
            >
              <div className="history-main">
                <div className="history-title-row">
                  <strong>{item.candidateName || 'Candidate'}</strong>
                  <span className="history-job">— {item.jobTitle}</span>
                </div>
                <div className="history-meta">
                  <span>{item.originalFilename}</span>
                  <span>·</span>
                  <span>{isLiveGeminiMode(item.analysisMode) ? 'LIVE_GEMINI' : 'LOCAL_HEURISTIC'}</span>
                  <span>·</span>
                  <span>{new Date(item.createdAt).toLocaleDateString()}</span>
                </div>
              </div>

              <div className="history-actions">
                <span className={`score-chip tone-${getScoreTone(item.matchScore)}`}>
                  {item.matchScore}% Match
                </span>
                <span className={`score-chip tone-${getScoreTone(item.atsScore)}`}>
                  {item.atsScore}% ATS
                </span>
                <button
                  type="button"
                  className="icon-delete-btn"
                  title="Delete analysis"
                  onClick={(e) => {
                    e.stopPropagation();
                    onDelete(item.id);
                  }}
                >
                  <Trash2 size={15} />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
