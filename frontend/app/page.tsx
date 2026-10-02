"use client";

import { useState } from "react";
import type { ApiError, SummaryResponse } from "./types";

const SENTIMENT_COLORS: Record<string, string> = {
  POSITIVE: "#137333",
  NEUTRAL: "#5f6368",
  NEGATIVE: "#c5221f",
};

export default function Home() {
  const [text, setText] = useState("");
  const [maxLength, setMaxLength] = useState(100);
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<SummaryResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [elapsedMs, setElapsedMs] = useState<number | null>(null);

  const charCount = text.length;
  const overLimit = charCount > 5000;
  const canSubmit = text.trim().length > 0 && !overLimit && !loading;

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setResult(null);
    setElapsedMs(null);

    const started = performance.now();
    try {
      const res = await fetch("/api/summarize", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text, maxLength }),
      });

      if (!res.ok) {
        const errBody = (await res.json().catch(() => null)) as ApiError | null;
        setError(errBody?.message ?? `Request failed (${res.status})`);
        return;
      }

      const data = (await res.json()) as SummaryResponse;
      setResult(data);
    } catch {
      setError("Network error: could not reach the summarizer");
    } finally {
      setElapsedMs(Math.round(performance.now() - started));
      setLoading(false);
    }
  }

  return (
    <main className="container">
      <h1>LLM Summarizer</h1>
      <p className="subtitle">
        Paste text and get a concise, schema-validated summary with sentiment
        and keywords.
      </p>

      <form onSubmit={handleSubmit} className="card">
        <label htmlFor="text">Text to summarize</label>
        <textarea
          id="text"
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder="Paste an article, email, or document..."
          rows={10}
        />
        <div className={`char-count ${overLimit ? "error-text" : ""}`}>
          {charCount} / 5000 characters
        </div>

        <label htmlFor="maxLength">Target length: {maxLength} words</label>
        <input
          id="maxLength"
          type="range"
          min={50}
          max={500}
          step={10}
          value={maxLength}
          onChange={(e) => setMaxLength(Number(e.target.value))}
        />

        <button type="submit" disabled={!canSubmit}>
          {loading ? "Summarizing..." : "Summarize"}
        </button>
      </form>

      {error && <div className="card error-box">{error}</div>}

      {result && (
        <div className="card result">
          <div className="result-header">
            <h2>Summary</h2>
            <span
              className="sentiment-badge"
              style={{ backgroundColor: SENTIMENT_COLORS[result.sentiment] }}
            >
              {result.sentiment}
            </span>
          </div>
          <p className="summary-text">{result.summary}</p>

          <h3>Keywords</h3>
          <div className="keywords">
            {result.keywords.map((kw) => (
              <span key={kw} className="keyword-chip">
                {kw}
              </span>
            ))}
          </div>

          {elapsedMs !== null && (
            <p className="meta">Round trip: {elapsedMs} ms</p>
          )}
        </div>
      )}
    </main>
  );
}
