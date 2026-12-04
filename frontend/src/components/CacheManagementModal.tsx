import React, { useEffect, useState } from 'react';
import { cacheApi } from '../services/api';
import { CacheStatus } from '../types/incident';
import { User } from '../types/auth';

interface CacheManagementModalProps {
  isOpen: boolean;
  onClose: () => void;
  currentUser: User | null;
  onCacheCleared?: () => void;
}

export const CacheManagementModal: React.FC<CacheManagementModalProps> = ({
  isOpen,
  onClose,
  currentUser,
  onCacheCleared
}) => {
  const [status, setStatus] = useState<CacheStatus | null>(null);
  const [loading, setLoading] = useState<boolean>(false);
  const [actionLoading, setActionLoading] = useState<boolean>(false);
  const [message, setMessage] = useState<{ text: string; type: 'success' | 'danger' } | null>(null);

  const canManage = currentUser?.role === 'ADMIN' || currentUser?.role === 'ENGINEER';

  const loadStatus = async () => {
    setLoading(true);
    try {
      const data = await cacheApi.getStatus();
      setStatus(data);
    } catch (err: any) {
      console.error('Failed to load cache status:', err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (isOpen) {
      loadStatus();
      setMessage(null);
    }
  }, [isOpen]);

  const handleClearCache = async (cacheName?: string) => {
    setActionLoading(true);
    setMessage(null);
    try {
      const res = await cacheApi.clearCache(cacheName);
      setMessage({ text: res.message || 'Cache cleared successfully', type: 'success' });
      await loadStatus();
      if (onCacheCleared) onCacheCleared();
    } catch (err: any) {
      setMessage({ text: err.message || 'Failed to clear cache', type: 'danger' });
    } finally {
      setActionLoading(false);
    }
  };

  if (!isOpen) return null;

  return (
    <div className="modal show d-block" style={{ backgroundColor: 'rgba(0, 0, 0, 0.5)', zIndex: 1060 }} tabIndex={-1}>
      <div className="modal-dialog modal-dialog-centered modal-lg">
        <div className="modal-content border-0 shadow-lg">
          <div className="modal-header bg-dark text-white border-0 py-3">
            <div className="d-flex align-items-center gap-2">
              <i className="bi bi-hdd-network text-danger fs-5"></i>
              <h5 className="modal-title fw-bold mb-0">Redis Cache Management & Performance</h5>
            </div>
            <button type="button" className="btn-close btn-close-white" onClick={onClose} aria-label="Close"></button>
          </div>

          <div className="modal-body p-4">
            {message && (
              <div className={`alert alert-${message.type} alert-dismissible fade show`} role="alert">
                {message.text}
                <button type="button" className="btn-close" onClick={() => setMessage(null)}></button>
              </div>
            )}

            {loading && !status ? (
              <div className="text-center py-5">
                <div className="spinner-border text-primary" role="status"></div>
                <div className="text-muted small mt-2">Querying Redis Cache status...</div>
              </div>
            ) : status ? (
              <div>
                {/* Health Overview */}
                <div className="row g-3 mb-4">
                  <div className="col-md-6">
                    <div className="card h-100 border-0 bg-light p-3">
                      <div className="d-flex justify-content-between align-items-center mb-2">
                        <span className="text-muted small fw-semibold text-uppercase">Connection Status</span>
                        <span className={`badge ${status.status === 'CONNECTED' ? 'bg-success' : 'bg-warning text-dark'}`}>
                          {status.status === 'CONNECTED' ? '● Connected' : '○ Standby / Fallback'}
                        </span>
                      </div>
                      <div className="fs-5 fw-bold text-dark font-monospace">{status.provider}</div>
                      <div className="text-muted small mt-1">
                        Host: <code>{status.host}:{status.port}</code>
                      </div>
                    </div>
                  </div>

                  <div className="col-md-6">
                    <div className="card h-100 border-0 bg-light p-3">
                      <div className="d-flex justify-content-between align-items-center mb-2">
                        <span className="text-muted small fw-semibold text-uppercase">Total Keys Cached</span>
                        <span className="badge bg-primary">{status.activeCaches.length} Caches</span>
                      </div>
                      <div className="fs-3 fw-bold text-dark">{status.totalKeyCount}</div>
                      <div className="text-muted small mt-1">Live cache entries currently stored</div>
                    </div>
                  </div>
                </div>

                {/* Cache Regions Breakdown */}
                <h6 className="fw-bold text-secondary text-uppercase small mb-3">Registered Cache Regions</h6>
                <div className="table-responsive mb-4">
                  <table className="table table-bordered table-sm align-middle mb-0">
                    <thead className="table-light small">
                      <tr>
                        <th>Cache Region</th>
                        <th>Purpose</th>
                        <th>Configured TTL</th>
                        <th>Cached Entries</th>
                        {canManage && <th>Action</th>}
                      </tr>
                    </thead>
                    <tbody>
                      <tr>
                        <td>
                          <span className="badge bg-secondary-subtle text-secondary font-monospace">incidents</span>
                        </td>
                        <td>Individual incident records by UUID</td>
                        <td>10 minutes</td>
                        <td>{status.keysPerCache?.['incidents'] ?? 0}</td>
                        {canManage && (
                          <td>
                            <button
                              className="btn btn-outline-danger btn-sm py-0"
                              disabled={actionLoading}
                              onClick={() => handleClearCache('incidents')}
                            >
                              Purge
                            </button>
                          </td>
                        )}
                      </tr>
                      <tr>
                        <td>
                          <span className="badge bg-secondary-subtle text-secondary font-monospace">incident-stats</span>
                        </td>
                        <td>System-wide aggregated counters</td>
                        <td>2 minutes</td>
                        <td>{status.keysPerCache?.['incident-stats'] ?? 0}</td>
                        {canManage && (
                          <td>
                            <button
                              className="btn btn-outline-danger btn-sm py-0"
                              disabled={actionLoading}
                              onClick={() => handleClearCache('incident-stats')}
                            >
                              Purge
                            </button>
                          </td>
                        )}
                      </tr>
                      <tr>
                        <td>
                          <span className="badge bg-secondary-subtle text-secondary font-monospace">incident-history</span>
                        </td>
                        <td>Incident audit timeline logs</td>
                        <td>5 minutes</td>
                        <td>{status.keysPerCache?.['incident-history'] ?? 0}</td>
                        {canManage && (
                          <td>
                            <button
                              className="btn btn-outline-danger btn-sm py-0"
                              disabled={actionLoading}
                              onClick={() => handleClearCache('incident-history')}
                            >
                              Purge
                            </button>
                          </td>
                        )}
                      </tr>
                    </tbody>
                  </table>
                </div>

                {/* Resilience & Error Fallback Info */}
                <div className="alert alert-secondary d-flex align-items-center gap-2 py-2 mb-0" role="alert">
                  <i className="bi bi-shield-check text-success fs-5"></i>
                  <div className="small">
                    <strong>Graceful Fallback:</strong> DevFlow uses a resilient <code>CustomCacheErrorHandler</code>. If Redis becomes temporarily unreachable, queries automatically route to PostgreSQL without service interruption.
                  </div>
                </div>
              </div>
            ) : null}
          </div>

          <div className="modal-footer bg-light border-0 py-3">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              disabled={loading}
              onClick={loadStatus}
            >
              <i className="bi bi-arrow-clockwise me-1"></i> Refresh
            </button>
            {canManage && (
              <button
                type="button"
                className="btn btn-danger btn-sm d-flex align-items-center gap-1"
                disabled={actionLoading}
                onClick={() => handleClearCache()}
              >
                <i className="bi bi-trash3 me-1"></i>
                {actionLoading ? 'Purging...' : 'Flush All Caches'}
              </button>
            )}
            <button type="button" className="btn btn-secondary btn-sm" onClick={onClose}>
              Close
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
