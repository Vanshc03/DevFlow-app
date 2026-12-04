import React, { useState } from 'react';
import { Incident } from '../types/incident';
import { User } from '../types/auth';
import { AiAnalysis, IncidentSummary, SimilarIncident } from '../types/ai';
import { aiApi } from '../services/api';

interface AiTroubleshooterPanelProps {
  incident: Incident;
  currentUser?: User | null;
  onIncidentUpdated: () => Promise<void>;
}

export const AiTroubleshooterPanel: React.FC<AiTroubleshooterPanelProps> = ({
  incident,
  currentUser,
  onIncidentUpdated
}) => {
  const [subTab, setSubTab] = useState<'diagnosis' | 'postmortem'>('diagnosis');
  const [analysis, setAnalysis] = useState<AiAnalysis | null>(null);
  const [summary, setSummary] = useState<IncidentSummary | null>(null);
  const [isAnalyzing, setIsAnalyzing] = useState(false);
  const [isSummarizing, setIsSummarizing] = useState(false);
  const [isApplying, setIsApplying] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [copiedCommand, setCopiedCommand] = useState<string | null>(null);
  const [copiedReport, setCopiedReport] = useState(false);

  const canEdit = currentUser?.role === 'ADMIN' || currentUser?.role === 'ENGINEER';

  const handleRunAnalysis = async () => {
    try {
      setIsAnalyzing(true);
      setErrorMessage(null);
      setSuccessMessage(null);
      const result = await aiApi.analyzeIncident(incident.id);
      setAnalysis(result);
    } catch (err: unknown) {
      if (err instanceof Error) setErrorMessage(err.message);
      else setErrorMessage('Failed to execute AI analysis');
    } finally {
      setIsAnalyzing(false);
    }
  };

  const handleGenerateSummary = async () => {
    try {
      setIsSummarizing(true);
      setErrorMessage(null);
      const result = await aiApi.getIncidentSummary(incident.id);
      setSummary(result);
      setSubTab('postmortem');
    } catch (err: unknown) {
      if (err instanceof Error) setErrorMessage(err.message);
      else setErrorMessage('Failed to generate incident summary');
    } finally {
      setIsSummarizing(false);
    }
  };

  const handleApplyResolution = async (notes: string, markResolved: boolean) => {
    if (!canEdit) {
      setErrorMessage('Only ADMIN or ENGINEER can apply resolutions.');
      return;
    }
    try {
      setIsApplying(true);
      setErrorMessage(null);
      await aiApi.applyResolution(incident.id, {
        resolutionNotes: notes,
        comment: 'Resolution applied via DevFlow AI Troubleshooter',
        markResolved
      });
      setSuccessMessage('Successfully applied resolution notes to incident!');
      await onIncidentUpdated();
    } catch (err: unknown) {
      if (err instanceof Error) setErrorMessage(err.message);
      else setErrorMessage('Failed to apply resolution to incident');
    } finally {
      setIsApplying(false);
    }
  };

  const copyToClipboard = (text: string, identifier: string) => {
    navigator.clipboard.writeText(text);
    setCopiedCommand(identifier);
    setTimeout(() => setCopiedCommand(null), 2500);
  };

  const copyReportMarkdown = () => {
    if (!summary?.fullMarkdownReport) return;
    navigator.clipboard.writeText(summary.fullMarkdownReport);
    setCopiedReport(true);
    setTimeout(() => setCopiedReport(false), 2500);
  };

  const formatConfidence = (val: number) => Math.round(val * 100);

  return (
    <div className="ai-troubleshooter-container">
      {/* Top Action Toolbar */}
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 pb-2 border-bottom gap-2">
        <div className="btn-group btn-group-sm" role="group">
          <button
            type="button"
            className={`btn ${subTab === 'diagnosis' ? 'btn-primary' : 'btn-outline-primary'}`}
            onClick={() => setSubTab('diagnosis')}
          >
            <i className="bi bi-cpu me-1"></i>
            Diagnostic Copilot & RAG
          </button>
          <button
            type="button"
            className={`btn ${subTab === 'postmortem' ? 'btn-primary' : 'btn-outline-primary'}`}
            onClick={() => {
              setSubTab('postmortem');
              if (!summary && !isSummarizing) {
                handleGenerateSummary();
              }
            }}
          >
            <i className="bi bi-file-earmark-medical me-1"></i>
            Post-Mortem & Summary
          </button>
        </div>

        <div className="d-flex align-items-center gap-2">
          {subTab === 'diagnosis' && (
            <button
              className="btn btn-sm btn-primary d-flex align-items-center gap-1 shadow-sm"
              onClick={handleRunAnalysis}
              disabled={isAnalyzing}
            >
              {isAnalyzing ? (
                <>
                  <span className="spinner-border spinner-border-sm" role="status"></span>
                  Analyzing Stack Trace & Logs...
                </>
              ) : (
                <>
                  <i className="bi bi-stars"></i>
                  {analysis ? 'Re-run AI Diagnosis' : 'Run AI Diagnostic Analysis'}
                </>
              )}
            </button>
          )}

          {subTab === 'postmortem' && (
            <button
              className="btn btn-sm btn-outline-secondary d-flex align-items-center gap-1"
              onClick={handleGenerateSummary}
              disabled={isSummarizing}
            >
              {isSummarizing ? (
                <>
                  <span className="spinner-border spinner-border-sm" role="status"></span>
                  Generating Report...
                </>
              ) : (
                <>
                  <i className="bi bi-arrow-clockwise"></i>
                  Regenerate Report
                </>
              )}
            </button>
          )}
        </div>
      </div>

      {/* Notifications */}
      {errorMessage && (
        <div className="alert alert-danger py-2 small d-flex justify-content-between align-items-center mb-3">
          <span><i className="bi bi-exclamation-triangle-fill me-2"></i>{errorMessage}</span>
          <button type="button" className="btn-close btn-close-sm" onClick={() => setErrorMessage(null)}></button>
        </div>
      )}

      {successMessage && (
        <div className="alert alert-success py-2 small d-flex justify-content-between align-items-center mb-3">
          <span><i className="bi bi-check-circle-fill me-2"></i>{successMessage}</span>
          <button type="button" className="btn-close btn-close-sm" onClick={() => setSuccessMessage(null)}></button>
        </div>
      )}

      {/* SUB-TAB 1: DIAGNOSTIC & RAG COPILOT */}
      {subTab === 'diagnosis' && (
        <>
          {!analysis && !isAnalyzing && (
            <div className="card border-0 bg-light p-4 text-center my-3 rounded-3 shadow-sm">
              <div className="bg-primary-subtle text-primary p-3 rounded-circle d-inline-block mx-auto mb-3" style={{ width: '64px', height: '64px' }}>
                <i className="bi bi-robot fs-2"></i>
              </div>
              <h5 className="fw-bold mb-2">DevFlow AI Incident Copilot</h5>
              <p className="text-muted mx-auto mb-3" style={{ maxWidth: '620px' }}>
                Analyze error messages, service stack traces, and historical resolutions using RAG (Retrieval-Augmented Generation) to pinpoint root causes and recommend battle-tested fixes.
              </p>
              <div>
                <button
                  className="btn btn-primary px-4 py-2 fw-semibold shadow-sm"
                  onClick={handleRunAnalysis}
                >
                  <i className="bi bi-stars me-2"></i>
                  Run Diagnostic Analysis Now
                </button>
              </div>
            </div>
          )}

          {isAnalyzing && (
            <div className="text-center py-5">
              <div className="spinner-grow text-primary mb-3" role="status" style={{ width: '3rem', height: '3rem' }}></div>
              <h6 className="fw-bold">AI Diagnostic Engine Analyzing Incident...</h6>
              <p className="text-muted small">
                Extracting stack trace signatures, classifying error patterns, and retrieving similar historical resolutions from PostgreSQL...
              </p>
            </div>
          )}

          {analysis && !isAnalyzing && (
            <div className="ai-results-wrapper">
              {/* Telemetry Header Card */}
              <div className="card border-primary-subtle bg-primary-subtle bg-opacity-10 mb-3 shadow-sm">
                <div className="card-body p-3">
                  <div className="d-flex flex-wrap justify-content-between align-items-center gap-2">
                    <div>
                      <span className="badge bg-primary text-uppercase me-2">{analysis.category.replace(/_/g, ' ')}</span>
                      <span className="badge bg-secondary-subtle text-dark border">
                        <i className="bi bi-cpu me-1"></i>{analysis.aiEngine}
                      </span>
                    </div>

                    <div className="d-flex align-items-center gap-3">
                      <div className="text-end">
                        <small className="text-muted d-block">Confidence Score</small>
                        <span className="fw-bold text-success fs-6">{formatConfidence(analysis.confidenceScore)}%</span>
                      </div>
                      <div className="progress" style={{ width: '100px', height: '8px' }}>
                        <div
                          className="progress-bar bg-success progress-bar-striped progress-bar-animated"
                          style={{ width: `${formatConfidence(analysis.confidenceScore)}%` }}
                        ></div>
                      </div>
                    </div>
                  </div>

                  {analysis.recommendedSeverity && analysis.recommendedSeverity !== incident.severity && (
                    <div className="mt-2 pt-2 border-top border-primary-subtle small text-dark d-flex align-items-center gap-2">
                      <i className="bi bi-exclamation-diamond-fill text-warning"></i>
                      <span>
                        AI suggests adjusting severity from <strong>{incident.severity}</strong> to{' '}
                        <span className={`badge ${analysis.recommendedSeverity === 'CRITICAL' ? 'bg-danger' : 'bg-warning text-dark'}`}>
                          {analysis.recommendedSeverity}
                        </span>{' '}
                        based on classified impact.
                      </span>
                    </div>
                  )}
                </div>
              </div>

              {/* Root Cause Hypothesis */}
              <div className="card mb-3 border shadow-sm">
                <div className="card-header bg-light py-2 fw-semibold d-flex align-items-center gap-2">
                  <i className="bi bi-search text-primary"></i>
                  Root Cause Hypothesis
                </div>
                <div className="card-body">
                  <p className="card-text text-dark mb-0 leading-relaxed">
                    {analysis.rootCauseHypothesis}
                  </p>
                </div>
              </div>

              {/* Remediation Actions & Runbook */}
              <div className="row g-3 mb-3">
                {/* Immediate Mitigations */}
                <div className="col-lg-6">
                  <div className="card h-100 border shadow-sm">
                    <div className="card-header bg-light py-2 fw-semibold text-danger d-flex align-items-center gap-2">
                      <i className="bi bi-lightning-charge-fill"></i>
                      Immediate Mitigation Steps
                    </div>
                    <div className="card-body p-3">
                      <ul className="list-group list-group-flush small">
                        {analysis.immediateMitigations.map((step, idx) => (
                          <li key={idx} className="list-group-item px-0 py-2 d-flex gap-2 align-items-start border-0">
                            <i className="bi bi-check2-circle text-primary mt-1 flex-shrink-0"></i>
                            <span>{step}</span>
                          </li>
                        ))}
                      </ul>
                    </div>
                  </div>
                </div>

                {/* Permanent Remediations */}
                <div className="col-lg-6">
                  <div className="card h-100 border shadow-sm">
                    <div className="card-header bg-light py-2 fw-semibold text-success d-flex align-items-center gap-2">
                      <i className="bi bi-shield-check"></i>
                      Permanent Architecture Remediations
                    </div>
                    <div className="card-body p-3">
                      <ul className="list-group list-group-flush small">
                        {analysis.permanentRemediations.map((step, idx) => (
                          <li key={idx} className="list-group-item px-0 py-2 d-flex gap-2 align-items-start border-0">
                            <i className="bi bi-arrow-right-circle text-success mt-1 flex-shrink-0"></i>
                            <span>{step}</span>
                          </li>
                        ))}
                      </ul>
                    </div>
                  </div>
                </div>
              </div>

              {/* Suggested Runbook Shell Commands */}
              {analysis.runbookCommands && analysis.runbookCommands.length > 0 && (
                <div className="card mb-3 border shadow-sm">
                  <div className="card-header bg-light py-2 fw-semibold d-flex align-items-center gap-2">
                    <i className="bi bi-terminal text-dark"></i>
                    Diagnostic Runbook Commands
                  </div>
                  <div className="card-body p-3 bg-dark rounded-bottom text-light">
                    {analysis.runbookCommands.map((cmd, idx) => (
                      <div key={idx} className="d-flex align-items-center justify-content-between font-monospace small bg-black bg-opacity-50 p-2 rounded mb-2">
                        <span className="text-info text-truncate me-2">$ {cmd}</span>
                        <button
                          type="button"
                          className="btn btn-xs btn-outline-light flex-shrink-0 py-0 px-2"
                          style={{ fontSize: '0.75rem' }}
                          onClick={() => copyToClipboard(cmd, `cmd-${idx}`)}
                        >
                          {copiedCommand === `cmd-${idx}` ? (
                            <>
                              <i className="bi bi-check me-1 text-success"></i>Copied
                            </>
                          ) : (
                            <>
                              <i className="bi bi-clipboard me-1"></i>Copy
                            </>
                          )}
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Historical Incidents / RAG Section */}
              <div className="card border shadow-sm mb-3">
                <div className="card-header bg-light py-2 fw-semibold d-flex justify-content-between align-items-center">
                  <span className="d-flex align-items-center gap-2">
                    <i className="bi bi-database-check text-primary"></i>
                    Historical Similar Incidents (RAG Knowledge Base)
                  </span>
                  <span className="badge bg-primary-subtle text-primary">
                    {analysis.similarIncidents.length} match{analysis.similarIncidents.length === 1 ? '' : 'es'}
                  </span>
                </div>
                <div className="card-body p-3">
                  {analysis.similarIncidents.length === 0 ? (
                    <div className="text-muted small py-2 text-center">
                      <i className="bi bi-info-circle me-1"></i>
                      No previously resolved incidents with matching symptoms found in historical database.
                    </div>
                  ) : (
                    <div className="d-flex flex-column gap-3">
                      {analysis.similarIncidents.map((match: SimilarIncident) => (
                        <div key={match.id} className="border rounded p-3 bg-light bg-opacity-50">
                          <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-2">
                            <div>
                              <h6 className="fw-bold mb-1 text-dark">{match.title}</h6>
                              <div className="d-flex flex-wrap align-items-center gap-2 small text-muted">
                                <span className="badge bg-secondary">{match.serviceName}</span>
                                <span className={`badge ${match.severity === 'CRITICAL' ? 'bg-danger' : 'bg-warning text-dark'}`}>
                                  {match.severity}
                                </span>
                                <span className="badge bg-success">{match.status}</span>
                                {match.resolvedAt && (
                                  <span>
                                    <i className="bi bi-calendar-check me-1"></i>
                                    Resolved {new Date(match.resolvedAt).toLocaleDateString()}
                                  </span>
                                )}
                              </div>
                            </div>

                            <div className="text-end">
                              <span className="badge bg-info text-dark fw-bold">
                                {Math.round(match.similarityScore * 100)}% match
                              </span>
                            </div>
                          </div>

                          {/* Matching factors */}
                          {match.matchingFactors && match.matchingFactors.length > 0 && (
                            <div className="mb-2">
                              {match.matchingFactors.map((factor, fIdx) => (
                                <span key={fIdx} className="badge bg-light text-secondary border me-1 small">
                                  {factor}
                                </span>
                              ))}
                            </div>
                          )}

                          {/* Resolution Notes with 1-click apply */}
                          {match.resolutionNotes ? (
                            <div className="bg-white p-2 rounded border mt-2">
                              <div className="d-flex justify-content-between align-items-center mb-1">
                                <small className="fw-bold text-success">
                                  <i className="bi bi-check-circle me-1"></i>Proven Past Fix:
                                </small>
                                {canEdit && (
                                  <button
                                    type="button"
                                    className="btn btn-sm btn-outline-success py-0 px-2"
                                    style={{ fontSize: '0.75rem' }}
                                    disabled={isApplying}
                                    onClick={() => handleApplyResolution(match.resolutionNotes!, true)}
                                  >
                                    <i className="bi bi-magic me-1"></i>
                                    Apply This Fix to Incident
                                  </button>
                                )}
                              </div>
                              <p className="small text-dark mb-0 font-monospace bg-light p-2 rounded">
                                {match.resolutionNotes}
                              </p>
                            </div>
                          ) : (
                            <small className="text-muted fst-italic">No resolution notes recorded.</small>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </div>
          )}
        </>
      )}

      {/* SUB-TAB 2: POST-MORTEM & EXECUTIVE SUMMARY */}
      {subTab === 'postmortem' && (
        <div className="postmortem-container">
          {isSummarizing && (
            <div className="text-center py-5">
              <div className="spinner-border text-primary mb-3" role="status"></div>
              <h6 className="fw-bold">Generating Incident Post-Mortem & Summary...</h6>
            </div>
          )}

          {summary && !isSummarizing && (
            <div>
              {/* Executive Metrics Overview */}
              <div className="row g-2 mb-3">
                <div className="col-md-3">
                  <div className="card text-center p-2 border bg-light shadow-sm">
                    <small className="text-muted">Total MTTR / Duration</small>
                    <span className="fw-bold fs-5 text-primary">{summary.duration}</span>
                  </div>
                </div>
                <div className="col-md-3">
                  <div className="card text-center p-2 border bg-light shadow-sm">
                    <small className="text-muted">Status</small>
                    <span className="fw-bold fs-5 text-dark">{summary.status}</span>
                  </div>
                </div>
                <div className="col-md-3">
                  <div className="card text-center p-2 border bg-light shadow-sm">
                    <small className="text-muted">Severity</small>
                    <span className={`fw-bold fs-5 ${summary.severity === 'CRITICAL' ? 'text-danger' : 'text-warning'}`}>
                      {summary.severity}
                    </span>
                  </div>
                </div>
                <div className="col-md-3">
                  <div className="card text-center p-2 border bg-light shadow-sm">
                    <small className="text-muted">Detected At</small>
                    <span className="fw-bold fs-6 text-dark mt-1">
                      {new Date(summary.detectedAt).toLocaleTimeString()}
                    </span>
                  </div>
                </div>
              </div>

              {/* Executive Summary Box */}
              <div className="card mb-3 border shadow-sm">
                <div className="card-header bg-light py-2 fw-semibold">
                  <i className="bi bi-file-text me-1 text-primary"></i>
                  Executive Summary
                </div>
                <div className="card-body">
                  <p className="card-text text-dark mb-0">{summary.executiveSummary}</p>
                </div>
              </div>

              {/* Key Timeline Milestones */}
              <div className="card mb-3 border shadow-sm">
                <div className="card-header bg-light py-2 fw-semibold">
                  <i className="bi bi-clock-history me-1 text-primary"></i>
                  Key Audit Timeline Milestones
                </div>
                <div className="card-body p-3">
                  <ul className="list-group list-group-flush small">
                    {summary.timelineHighlights.map((hl, idx) => (
                      <li key={idx} className="list-group-item px-0 py-1 border-0 d-flex gap-2 align-items-center">
                        <i className="bi bi-dot text-primary fs-5"></i>
                        <span>{hl}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              </div>

              {/* Full Markdown Post-Mortem Report */}
              <div className="card border shadow-sm">
                <div className="card-header bg-light py-2 fw-semibold d-flex justify-content-between align-items-center">
                  <span>
                    <i className="bi bi-markdown me-1 text-primary"></i>
                    Exportable Markdown Post-Mortem Report
                  </span>
                  <button
                    type="button"
                    className="btn btn-sm btn-outline-primary"
                    onClick={copyReportMarkdown}
                  >
                    {copiedReport ? (
                      <>
                        <i className="bi bi-check-lg me-1 text-success"></i>Report Copied!
                      </>
                    ) : (
                      <>
                        <i className="bi bi-clipboard me-1"></i>Copy Markdown Report
                      </>
                    )}
                  </button>
                </div>
                <div className="card-body p-3 bg-light">
                  <pre
                    className="p-3 bg-white border rounded font-monospace small mb-0"
                    style={{ maxHeight: '300px', overflowY: 'auto', whiteSpace: 'pre-wrap' }}
                  >
                    {summary.fullMarkdownReport}
                  </pre>
                </div>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
