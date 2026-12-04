import React, { useEffect, useState } from 'react';
import {
  Incident,
  IncidentHistory,
  IncidentSeverity,
  IncidentStatus,
  UpdateIncidentPayload
} from '../types/incident';
import { User } from '../types/auth';
import { incidentApi } from '../services/api';
import { AiTroubleshooterPanel } from './AiTroubleshooterPanel';

interface IncidentDetailModalProps {
  incident: Incident | null;
  currentUser?: User | null;
  onClose: () => void;
  onUpdate: (id: string, payload: UpdateIncidentPayload) => Promise<void>;
  onRefresh?: () => Promise<void>;
}

export const IncidentDetailModal: React.FC<IncidentDetailModalProps> = ({
  incident,
  currentUser,
  onClose,
  onUpdate,
  onRefresh
}) => {
  const [history, setHistory] = useState<IncidentHistory[]>([]);
  const [activeTab, setActiveTab] = useState<'details' | 'history' | 'ai'>('details');
  const [owner, setOwner] = useState('');
  const [severity, setSeverity] = useState<IncidentSeverity>('MEDIUM');
  const [resolutionNotes, setResolutionNotes] = useState('');
  const [changeComment, setChangeComment] = useState('');
  const [isUpdating, setIsUpdating] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (incident) {
      setOwner(incident.owner || '');
      setSeverity(incident.severity);
      setResolutionNotes(incident.resolutionNotes || '');
      setChangeComment('');
      setError(null);
      fetchHistory(incident.id);
    }
  }, [incident]);

  const fetchHistory = async (id: string) => {
    try {
      const data = await incidentApi.getIncidentHistory(id);
      setHistory(data);
    } catch (e) {
      console.error('Failed to load history', e);
    }
  };

  if (!incident) return null;

  const handleStatusTransition = async (nextStatus: IncidentStatus) => {
    try {
      setIsUpdating(true);
      setError(null);
      await onUpdate(incident.id, {
        status: nextStatus,
        changeComment: changeComment.trim() || `Status changed to ${nextStatus}`,
        changedBy: currentUser?.username || 'system',
        resolutionNotes: nextStatus === 'RESOLVED' ? resolutionNotes : undefined
      });
      await fetchHistory(incident.id);
      setChangeComment('');
    } catch (err: unknown) {
      if (err instanceof Error) setError(err.message);
      else setError('Failed to update status');
    } finally {
      setIsUpdating(false);
    }
  };

  const handleSaveDetails = async () => {
    try {
      setIsUpdating(true);
      setError(null);
      await onUpdate(incident.id, {
        owner: owner.trim() || undefined,
        severity,
        resolutionNotes: resolutionNotes.trim() || undefined,
        changeComment: changeComment.trim() || 'Updated incident properties',
        changedBy: currentUser?.username || 'system'
      });
      await fetchHistory(incident.id);
      setChangeComment('');
    } catch (err: unknown) {
      if (err instanceof Error) setError(err.message);
      else setError('Failed to update incident details');
    } finally {
      setIsUpdating(false);
    }
  };

  const formatDate = (isoString: string) => {
    try {
      return new Date(isoString).toLocaleString();
    } catch {
      return isoString;
    }
  };

  return (
    <div className="modal show d-block" tabIndex={-1} style={{ backgroundColor: 'rgba(0,0,0,0.5)' }}>
      <div className="modal-dialog modal-xl modal-dialog-centered modal-dialog-scrollable">
        <div className="modal-content border-0 shadow">
          {/* Header */}
          <div className="modal-header bg-dark text-white">
            <div className="d-flex align-items-center gap-2">
              <span className={`badge ${incident.severity === 'CRITICAL' ? 'bg-danger' : 'bg-warning text-dark'}`}>
                {incident.severity}
              </span>
              <span className="badge bg-secondary">{incident.status}</span>
              <h5 className="modal-title ms-2 fw-semibold mb-0">{incident.title}</h5>
            </div>
            <button type="button" className="btn-close btn-close-white" onClick={onClose}></button>
          </div>

          {/* Navigation Tabs */}
          <ul className="nav nav-tabs px-3 pt-2 bg-light border-bottom">
            <li className="nav-item">
              <button
                className={`nav-link ${activeTab === 'details' ? 'active fw-bold' : ''}`}
                onClick={() => setActiveTab('details')}
              >
                <i className="bi bi-info-circle me-1"></i>
                Details & Actions
              </button>
            </li>
            <li className="nav-item">
              <button
                className={`nav-link ${activeTab === 'history' ? 'active fw-bold' : ''}`}
                onClick={() => setActiveTab('history')}
              >
                <i className="bi bi-clock-history me-1"></i>
                Audit Timeline ({history.length})
              </button>
            </li>
            <li className="nav-item">
              <button
                className={`nav-link ${activeTab === 'ai' ? 'active fw-bold text-primary' : ''}`}
                onClick={() => setActiveTab('ai')}
              >
                <i className="bi bi-robot me-1"></i>
                AI Troubleshooter
                <span className="badge bg-primary-subtle text-primary ms-2 small">Phase 5</span>
              </button>
            </li>
          </ul>

          <div className="modal-body p-4">
            {error && (
              <div className="alert alert-danger py-2 small" role="alert">
                <i className="bi bi-exclamation-triangle-fill me-2"></i>
                {error}
              </div>
            )}

            {activeTab === 'details' && (
              <div className="row g-4">
                {/* Left Column: Information */}
                <div className="col-lg-7">
                  <div className="mb-4">
                    <h6 className="text-muted text-uppercase small fw-bold">Description</h6>
                    <p className="bg-light p-3 rounded border text-secondary" style={{ whiteSpace: 'pre-wrap' }}>
                      {incident.description}
                    </p>
                  </div>

                  {incident.errorMessage && (
                    <div className="mb-4">
                      <h6 className="text-muted text-uppercase small fw-bold d-flex align-items-center gap-1">
                        <i className="bi bi-terminal-split"></i>
                        Diagnostic Logs / Error Message
                      </h6>
                      <pre className="bg-dark text-success p-3 rounded font-monospace small" style={{ maxHeight: '200px', overflowY: 'auto' }}>
                        {incident.errorMessage}
                      </pre>
                    </div>
                  )}

                  <div className="mb-4">
                    <h6 className="text-muted text-uppercase small fw-bold">Resolution Notes</h6>
                    <textarea
                      className="form-control"
                      rows={3}
                      placeholder="Add resolution details, root cause findings, and fix links..."
                      value={resolutionNotes}
                      onChange={(e) => setResolutionNotes(e.target.value)}
                    />
                  </div>

                  <div className="mb-3">
                    <label className="form-label text-muted small fw-bold">Change Comment / Audit Note</label>
                    <input
                      type="text"
                      className="form-control form-control-sm"
                      placeholder="Reason for making this change (optional)..."
                      value={changeComment}
                      onChange={(e) => setChangeComment(e.target.value)}
                    />
                  </div>
                </div>

                {/* Right Column: Controls & Lifecycle Management */}
                <div className="col-lg-5">
                  <div className="card bg-light border-0 p-3 mb-3">
                    <h6 className="fw-bold mb-3">Workflow State Transition</h6>
                    {currentUser?.role === 'VIEWER' && (
                      <div className="alert alert-secondary py-1 px-2 small mb-2 d-flex align-items-center gap-1">
                        <i className="bi bi-eye"></i>
                        <span>Read-only: VIEWER cannot change states.</span>
                      </div>
                    )}
                    <div className="d-flex flex-column gap-2">
                      {incident.status === 'OPEN' && (
                        <>
                          <button
                            className="btn btn-warning d-flex align-items-center justify-content-center gap-2"
                            onClick={() => handleStatusTransition('INVESTIGATING')}
                            disabled={isUpdating || currentUser?.role === 'VIEWER'}
                          >
                            <i className="bi bi-search"></i>
                            Start Investigation
                          </button>
                          <button
                            className="btn btn-success d-flex align-items-center justify-content-center gap-2"
                            onClick={() => handleStatusTransition('RESOLVED')}
                            disabled={isUpdating || currentUser?.role === 'VIEWER'}
                          >
                            <i className="bi bi-check-circle"></i>
                            Mark as Resolved
                          </button>
                          <button
                            className="btn btn-outline-dark d-flex align-items-center justify-content-center gap-2"
                            onClick={() => handleStatusTransition('CLOSED')}
                            disabled={isUpdating || currentUser?.role === 'VIEWER'}
                          >
                            <i className="bi bi-x-circle"></i>
                            Close Directly
                          </button>
                        </>
                      )}

                      {incident.status === 'INVESTIGATING' && (
                        <>
                          <button
                            className="btn btn-success d-flex align-items-center justify-content-center gap-2"
                            onClick={() => handleStatusTransition('RESOLVED')}
                            disabled={isUpdating || currentUser?.role === 'VIEWER'}
                          >
                            <i className="bi bi-check-circle"></i>
                            Resolve Incident
                          </button>
                          <button
                            className="btn btn-outline-secondary d-flex align-items-center justify-content-center gap-2"
                            onClick={() => handleStatusTransition('OPEN')}
                            disabled={isUpdating || currentUser?.role === 'VIEWER'}
                          >
                            <i className="bi bi-arrow-return-left"></i>
                            Back to Open
                          </button>
                          <button
                            className="btn btn-outline-dark d-flex align-items-center justify-content-center gap-2"
                            onClick={() => handleStatusTransition('CLOSED')}
                            disabled={isUpdating || currentUser?.role === 'VIEWER'}
                          >
                            <i className="bi bi-x-circle"></i>
                            Close
                          </button>
                        </>
                      )}

                      {incident.status === 'RESOLVED' && (
                        <>
                          <button
                            className="btn btn-dark d-flex align-items-center justify-content-center gap-2"
                            onClick={() => handleStatusTransition('CLOSED')}
                            disabled={isUpdating || currentUser?.role === 'VIEWER'}
                          >
                            <i className="bi bi-archive"></i>
                            Close Incident
                          </button>
                          <button
                            className="btn btn-outline-warning d-flex align-items-center justify-content-center gap-2"
                            onClick={() => handleStatusTransition('INVESTIGATING')}
                            disabled={isUpdating || currentUser?.role === 'VIEWER'}
                          >
                            <i className="bi bi-search"></i>
                            Re-investigate
                          </button>
                        </>
                      )}

                      {incident.status === 'CLOSED' && (
                        <button
                          className="btn btn-outline-primary d-flex align-items-center justify-content-center gap-2"
                          onClick={() => handleStatusTransition('OPEN')}
                          disabled={isUpdating || currentUser?.role === 'VIEWER'}
                        >
                          <i className="bi bi-arrow-counterclockwise"></i>
                          Reopen Incident
                        </button>
                      )}
                    </div>
                  </div>

                  {/* Metadata fields */}
                  <div className="card bg-white border p-3">
                    <h6 className="fw-bold mb-3">Incident Properties</h6>
                    <div className="mb-3">
                      <label className="form-label small text-muted fw-bold">Assignee / Owner</label>
                      <input
                        type="text"
                        className="form-control form-control-sm"
                        value={owner}
                        onChange={(e) => setOwner(e.target.value)}
                        placeholder="e.g. dev-ops-team"
                      />
                    </div>
                    <div className="mb-3">
                      <label className="form-label small text-muted fw-bold">Severity</label>
                      <select
                        className="form-select form-select-sm"
                        value={severity}
                        onChange={(e) => setSeverity(e.target.value as IncidentSeverity)}
                      >
                        <option value="CRITICAL">🔴 Critical</option>
                        <option value="HIGH">🟠 High</option>
                        <option value="MEDIUM">🟡 Medium</option>
                        <option value="LOW">🔵 Low</option>
                      </select>
                    </div>

                    <div className="small text-muted mb-2">
                      <strong>Service:</strong> {incident.serviceName || '—'}
                    </div>
                    <div className="small text-muted mb-2">
                      <strong>Created:</strong> {formatDate(incident.createdAt)}
                    </div>
                    <div className="small text-muted mb-3">
                      <strong>Last Updated:</strong> {formatDate(incident.updatedAt)}
                    </div>

                    <button
                      className="btn btn-primary btn-sm w-100"
                      onClick={handleSaveDetails}
                      disabled={isUpdating || currentUser?.role === 'VIEWER'}
                      title={currentUser?.role === 'VIEWER' ? 'VIEWER role cannot edit properties' : undefined}
                    >
                      {isUpdating ? 'Saving...' : 'Save Changes'}
                    </button>
                  </div>
                </div>
              </div>
            )}

            {/* Audit Timeline Tab */}
            {activeTab === 'history' && (
              <div>
                <h6 className="fw-bold mb-3">Audit Trail & Event History</h6>
                {history.length === 0 ? (
                  <p className="text-muted">No history entries recorded yet.</p>
                ) : (
                  <div className="timeline ps-3 border-start border-2 border-primary-subtle">
                    {history.map((h) => (
                      <div key={h.id} className="position-relative mb-4 ps-3">
                        <div
                          className="position-absolute bg-primary rounded-circle"
                          style={{ width: '12px', height: '12px', left: '-20px', top: '4px' }}
                        ></div>
                        <div className="d-flex align-items-center gap-2 mb-1">
                          <span className="badge bg-secondary-subtle text-dark font-monospace small">
                            {h.action}
                          </span>
                          <span className="small text-muted">{formatDate(h.timestamp)}</span>
                          <span className="small fw-semibold text-primary">by {h.changedBy || 'system'}</span>
                        </div>
                        {h.oldValue && h.newValue && (
                          <div className="small text-secondary">
                            Changed from <span className="badge bg-light text-dark border">{h.oldValue}</span> to{' '}
                            <span className="badge bg-light text-dark border">{h.newValue}</span>
                          </div>
                        )}
                        {h.comment && (
                          <div className="small text-muted mt-1 fst-italic">"{h.comment}"</div>
                        )}
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}

            {/* AI Troubleshooter Tab */}
            {activeTab === 'ai' && (
              <AiTroubleshooterPanel
                incident={incident}
                currentUser={currentUser}
                onIncidentUpdated={async () => {
                  await fetchHistory(incident.id);
                  if (onRefresh) {
                    await onRefresh();
                  }
                }}
              />
            )}
          </div>

          <div className="modal-footer bg-light">
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Close
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
