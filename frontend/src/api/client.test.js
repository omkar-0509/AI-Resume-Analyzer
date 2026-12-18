import { describe, it, expect } from 'vitest';
import { getGeminiStatus, getScoreTone, isLiveGeminiMode } from './client';

describe('getScoreTone', () => {
  it('maps score ranges to semantic tones', () => {
    expect(getScoreTone(90)).toBe('excellent');
    expect(getScoreTone(80)).toBe('excellent');
    expect(getScoreTone(65)).toBe('good');
    expect(getScoreTone(45)).toBe('fair');
    expect(getScoreTone(20)).toBe('poor');
  });
});

describe('Gemini mode helpers', () => {
  it('identifies LIVE_GEMINI mode cleanly', () => {
    expect(isLiveGeminiMode('LIVE_GEMINI')).toBe(true);
    expect(isLiveGeminiMode('GEMINI_AI')).toBe(true);
    expect(isLiveGeminiMode('LOCAL_HEURISTIC')).toBe(false);
  });

  it('derives status pill state from health and liveCallStatus', () => {
    expect(getGeminiStatus({ health: { geminiConfigured: false }, liveCallStatus: 'idle' }))
      .toEqual({ tone: 'info', label: 'Demo Mode' });
    expect(getGeminiStatus({ health: { geminiConfigured: true, geminiModel: 'gemini-3.8-flash' }, liveCallStatus: 'connected' }))
      .toEqual({ tone: 'ok', label: 'Connected' });
    expect(getGeminiStatus({ health: { geminiConfigured: true }, liveCallStatus: 'error' }))
      .toEqual({ tone: 'warn', label: 'Request Failed' });
  });
});
