import React from 'react';
import { Incident, IncidentSeverity, IncidentStatus } from '../types/incident';

interface IncidentTableProps {
  incidents: Incident[];
  isLoading: boolean;
  isAdmin: boolean;
  onSelectIncident: (incident: Incident) => void;
  onDeleteIncident: (id: string) => void;
  currentPage: number;
  totalPages: number;
  onPageChange: (newPage: number) => void;
}

export const IncidentTable: React.FC<IncidentTableProps> = ({
  incidents,
  isLoading,
  isAdmin,
  onSelectIncident,
  onDeleteIncident,
  currentPage,
  totalPages,
  onPageChange
}) => {
  const getSeverityBadge = (sev: IncidentSeverity) => {
    switch (sev) {
      case 'CRITICAL':
        return <span className="badge bg-danger text-uppercase px-2 py-1"><i className="bi bi-fire me-1"></i>Critical</span>;
      case 'HIGH':
        return <span className="badge bg-warning text-dark text-uppercase px-2 py-1"><i className="bi bi-exclamation-triangle me-1"></i>High</span>;
      case 'MEDIUM':
        return <span className="badge bg-info text-dark text-uppercase px-2 py-1">Medium</span>;
      case 'LOW':
        return <span className="badge bg-secondary text-uppercase px-2 py-1">Low</span>;
    }
  };

  const getStatusBadge = (st: IncidentStatus) => {
    switch (st) {
      case 'OPEN':
        return <span className="badge bg-primary px-2 py-1">OPEN</span>;
      case 'INVESTIGATING':
        return <span className="badge bg-warning text-dark px-2 py-1"><i className="bi bi-search me-1"></i>INVESTIGATING</span>;
      case 'RESOLVED':
        return <span className="badge bg-success px-2 py-1"><i className="bi bi-check-lg me-1"></i>RESOLVED</span>;
      case 'CLOSED':
        return <span className="badge bg-dark px-2 py-1">CLOSED</span>;
    }
  };

  const formatDate = (isoString: string) => {
    try {
      const date = new Date(isoString);
      return date.toLocaleString(undefined, {
        month: 'short',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
      });
    } catch {
      return isoString;
    }
  };

  if (isLoading) {
    return (
      <div className="card shadow-sm border-0 py-5 text-center">
        <div className="spinner-border text-primary mx-auto mb-3" role="status">
          <span className="visually-hidden">Loading...</span>
        </div>
        <p className="text-muted">Fetching incidents from DevFlow...</p>
      </div>
    );
  }

  if (incidents.length === 0) {
    return (
      <div className="card shadow-sm border-0 py-5 text-center">
        <div className="text-muted mb-2">
          <i className="bi bi-inbox fs-1"></i>
        </div>
        <h5>No Incidents Found</h5>
        <p className="text-muted small">Try adjusting your filters or report a new incident.</p>
      </div>
    );
  }

  return (
    <div className="card shadow-sm border-0">
      <div className="table-responsive">
        <table className="table table-hover align-middle mb-0">
          <thead className="table-light">
            <tr>
              <th scope="col" style={{ width: '30%' }}>Incident</th>
              <th scope="col">Service</th>
              <th scope="col">Severity</th>
              <th scope="col">Status</th>
              <th scope="col">Assignee</th>
              <th scope="col">Reported</th>
              <th scope="col" className="text-end">Actions</th>
            </tr>
          </thead>
          <tbody>
            {incidents.map((inc) => (
              <tr key={inc.id} style={{ cursor: 'pointer' }} onClick={() => onSelectIncident(inc)}>
                <td>
                  <div className="fw-semibold text-dark">{inc.title}</div>
                  <div className="text-muted small text-truncate" style={{ maxWidth: '350px' }}>
                    {inc.description}
                  </div>
                </td>
                <td>
                  {inc.serviceName ? (
                    <span className="badge bg-light text-dark border">
                      <i className="bi bi-hdd-network me-1"></i>
                      {inc.serviceName}
                    </span>
                  ) : (
                    <span className="text-muted small">—</span>
                  )}
                </td>
                <td>{getSeverityBadge(inc.severity)}</td>
                <td>{getStatusBadge(inc.status)}</td>
                <td>
                  {inc.owner ? (
                    <div className="d-flex align-items-center gap-1">
                      <i className="bi bi-person-circle text-secondary"></i>
                      <span className="small fw-medium">{inc.owner}</span>
                    </div>
                  ) : (
                    <span className="badge bg-light text-muted border">Unassigned</span>
                  )}
                </td>
                <td className="small text-muted">{formatDate(inc.createdAt)}</td>
                <td className="text-end" onClick={(e) => e.stopPropagation()}>
                  <button
                    className="btn btn-sm btn-outline-primary me-2"
                    onClick={() => onSelectIncident(inc)}
                    title="View Incident Details"
                  >
                    <i className="bi bi-eye"></i>
                  </button>
                  {isAdmin && (
                    <button
                      className="btn btn-sm btn-outline-danger"
                      onClick={() => {
                        if (window.confirm(`Delete incident "${inc.title}"?`)) {
                          onDeleteIncident(inc.id);
                        }
                      }}
                      title="Delete Incident (Admin only)"
                    >
                      <i className="bi bi-trash"></i>
                    </button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {totalPages > 1 && (
        <div className="card-footer bg-white d-flex justify-content-between align-items-center py-3">
          <span className="small text-muted">
            Page {currentPage + 1} of {totalPages}
          </span>
          <nav>
            <ul className="pagination pagination-sm mb-0">
              <li className={`page-item ${currentPage === 0 ? 'disabled' : ''}`}>
                <button className="page-link" onClick={() => onPageChange(currentPage - 1)}>
                  Previous
                </button>
              </li>
              <li className={`page-item ${currentPage + 1 >= totalPages ? 'disabled' : ''}`}>
                <button className="page-link" onClick={() => onPageChange(currentPage + 1)}>
                  Next
                </button>
              </li>
            </ul>
          </nav>
        </div>
      )}
    </div>
  );
};
