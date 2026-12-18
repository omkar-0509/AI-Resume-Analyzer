import { getScoreTone } from '../api/client';

export default function ScoreGauge({ label, score, subtitle }) {
  const clamped = Math.max(0, Math.min(100, Number(score) || 0));
  const radius = 42;
  const circumference = 2 * Math.PI * radius;
  const offset = circumference - (clamped / 100) * circumference;
  const tone = getScoreTone(clamped);

  return (
    <div className="gauge-card">
      <div className="gauge-svg-wrap">
        <svg viewBox="0 0 100 100" className="gauge-svg">
          <circle cx="50" cy="50" r={radius} className="gauge-track" />
          <circle
            cx="50"
            cy="50"
            r={radius}
            className={`gauge-fill tone-${tone}`}
            strokeDasharray={circumference}
            strokeDashoffset={offset}
          />
        </svg>
        <div className="gauge-value">{clamped}%</div>
      </div>
      <div className="gauge-meta">
        <span className="gauge-label">{label}</span>
        {subtitle && <span className="gauge-sub">{subtitle}</span>}
      </div>
    </div>
  );
}
