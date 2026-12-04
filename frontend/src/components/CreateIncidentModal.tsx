import React, { useState } from 'react';
import { CreateIncidentPayload, IncidentSeverity } from '../types/incident';
import { User } from '../types/auth';

interface CreateIncidentModalProps {
  isOpen: boolean;
  currentUser?: User | null;
  onClose: () => void;
  onSubmit: (payload: CreateIncidentPayload) => Promise<void>;
}

export const CreateIncidentModal: React.FC<CreateIncidentModalProps> = ({
  isOpen,
  currentUser,
  onClose,
  onSubmit
}) => {
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [serviceName, setServiceName] = useState('');
  const [errorMessage, setErrorMessage] = useState('');
  const [severity, setSeverity] = useState<IncidentSeverity>('MEDIUM');
  const [owner, setOwner] = useState('');
  const [createdBy, setCreatedBy] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim() || !description.trim()) {
      setError('Title and description are required.');
      return;
    }

    try {
      setIsSubmitting(true);
      setError(null);
      await onSubmit({
        title: title.trim(),
        description: description.trim(),
        serviceName: serviceName.trim() || undefined,
        errorMessage: errorMessage.trim() || undefined,
        severity,
        owner: owner.trim() || undefined,
        createdBy: createdBy.trim() || currentUser?.username || undefined
      });
      // reset form
      setTitle('');
      setDescription('');
      setServiceName('');
      setErrorMessage('');
      setSeverity('MEDIUM');
      setOwner('');
      setCreatedBy('');
      onClose();
    } catch (err: unknown) {
      if (err instanceof Error) {
        setError(err.message);
      } else {
        setError('Failed to create incident');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="modal show d-block" tabIndex={-1} style={{ backgroundColor: 'rgba(0,0,0,0.5)' }}>
      <div className="modal-dialog modal-lg modal-dialog-centered">
        <div className="modal-content border-0 shadow">
          <div className="modal-header bg-dark text-white">
            <h5 className="modal-title d-flex align-items-center gap-2">
              <i className="bi bi-shield-plus text-primary"></i>
              Report New Incident
            </h5>
            <button
              type="button"
              className="btn-close btn-close-white"
              onClick={onClose}
              disabled={isSubmitting}
            ></button>
          </div>

          <form onSubmit={handleSubmit}>
            <div className="modal-body p-4">
              {error && (
                <div className="alert alert-danger py-2 small" role="alert">
                  <i className="bi bi-exclamation-circle-fill me-2"></i>
                  {error}
                </div>
              )}

              <div className="mb-3">
                <label className="form-label fw-semibold">
                  Incident Title <span className="text-danger">*</span>
                </label>
                <input
                  type="text"
                  className="form-control"
                  placeholder="e.g. Gateway 504 Gateway Timeout during peak traffic"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  required
                />
              </div>

              <div className="row g-3 mb-3">
                <div className="col-md-6">
                  <label className="form-label fw-semibold">Affected Service</label>
                  <input
                    type="text"
                    className="form-control"
                    placeholder="e.g. api-gateway, auth-service, order-db"
                    value={serviceName}
                    onChange={(e) => setServiceName(e.target.value)}
                  />
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-semibold">
                    Severity <span className="text-danger">*</span>
                  </label>
                  <select
                    className="form-select"
                    value={severity}
                    onChange={(e) => setSeverity(e.target.value as IncidentSeverity)}
                  >
                    <option value="CRITICAL">🔴 Critical - Outage / Data loss</option>
                    <option value="HIGH">🟠 High - Major degraded performance</option>
                    <option value="MEDIUM">🟡 Medium - Partial disruption</option>
                    <option value="LOW">🔵 Low - Minor glitch / cosmetic</option>
                  </select>
                </div>
              </div>

              <div className="mb-3">
                <label className="form-label fw-semibold">
                  Incident Description <span className="text-danger">*</span>
                </label>
                <textarea
                  className="form-control"
                  rows={3}
                  placeholder="Describe the symptoms, impacted users, and timeline..."
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  required
                />
              </div>

              <div className="mb-3">
                <label className="form-label fw-semibold">
                  Error Logs / Stack Trace <span className="text-muted fw-normal">(Useful for AI Troubleshooting)</span>
                </label>
                <textarea
                  className="form-control font-monospace small bg-light"
                  rows={3}
                  placeholder="Paste stack trace, HTTP status codes, or error logs..."
                  value={errorMessage}
                  onChange={(e) => setErrorMessage(e.target.value)}
                />
              </div>

              <div className="row g-3">
                <div className="col-md-6">
                  <label className="form-label fw-semibold">Assign Owner</label>
                  <input
                    type="text"
                    className="form-control"
                    placeholder="e.g. alice, oncall-dev"
                    value={owner}
                    onChange={(e) => setOwner(e.target.value)}
                  />
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-semibold">Reporter Name</label>
                  <input
                    type="text"
                    className="form-control"
                    placeholder="e.g. system-monitor or your name"
                    value={createdBy}
                    onChange={(e) => setCreatedBy(e.target.value)}
                  />
                </div>
              </div>
            </div>

            <div className="modal-footer bg-light">
              <button
                type="button"
                className="btn btn-secondary"
                onClick={onClose}
                disabled={isSubmitting}
              >
                Cancel
              </button>
              <button
                type="submit"
                className="btn btn-primary d-flex align-items-center gap-2"
                disabled={isSubmitting}
              >
                {isSubmitting && <span className="spinner-border spinner-border-sm"></span>}
                <span>Submit Incident</span>
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};
