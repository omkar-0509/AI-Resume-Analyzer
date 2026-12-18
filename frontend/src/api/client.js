const API_BASE = '/api';

async function handleResponse(res) {
  if (res.status === 204) {
    return null;
  }
  const text = await res.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = { message: text };
    }
  }
  if (!res.ok) {
    const message = data?.message || data?.error || `Request failed (${res.status})`;
    throw new Error(message);
  }
  return data;
}

export async function getHealth() {
  const res = await fetch(`${API_BASE}/health`);
  return handleResponse(res);
}

export async function analyzeResume({ file, jobTitle, jobDescription, candidateName, allowFallback }) {
  const formData = new FormData();
  formData.append('file', file);
  formData.append('jobTitle', jobTitle);
  formData.append('jobDescription', jobDescription);
  if (candidateName && candidateName.trim()) {
    formData.append('candidateName', candidateName.trim());
  }
  formData.append('allowFallback', String(Boolean(allowFallback)));

  const res = await fetch(`${API_BASE}/resumes/analyze`, {
    method: 'POST',
    body: formData,
  });
  return handleResponse(res);
}

export async function listResumes(search = '') {
  const query = search.trim() ? `?search=${encodeURIComponent(search.trim())}` : '';
  const res = await fetch(`${API_BASE}/resumes${query}`);
  return handleResponse(res);
}

export async function getResume(id) {
  const res = await fetch(`${API_BASE}/resumes/${id}`);
  return handleResponse(res);
}

export async function deleteResume(id) {
  const res = await fetch(`${API_BASE}/resumes/${id}`, {
    method: 'DELETE',
  });
  return handleResponse(res);
}

export async function getStats() {
  const res = await fetch(`${API_BASE}/resumes/stats`);
  return handleResponse(res);
}

export function getScoreTone(score) {
  if (score >= 80) return 'excellent';
  if (score >= 60) return 'good';
  if (score >= 40) return 'fair';
  return 'poor';
}

export function isLiveGeminiMode(mode) {
  return mode === 'LIVE_GEMINI' || mode === 'GEMINI_AI';
}

export function getGeminiStatus({ health, liveCallStatus }) {
  if (!health) {
    return { tone: 'info', label: 'Checking...' };
  }
  if (!health.geminiConfigured) {
    return { tone: 'info', label: 'Demo Mode' };
  }
  if (liveCallStatus === 'error') {
    return { tone: 'warn', label: 'Request Failed' };
  }
  if (liveCallStatus === 'connected') {
    return { tone: 'ok', label: 'Connected' };
  }
  return { tone: 'ok', label: `Ready (${health.geminiModel || 'gemini-3.8-flash'})` };
}
