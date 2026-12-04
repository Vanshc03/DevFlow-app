import React from 'react';
import { IncidentFilterOptions, IncidentSeverity, IncidentStatus } from '../types/incident';

interface IncidentFilterBarProps {
  filters: IncidentFilterOptions;
  onChange: (updated: IncidentFilterOptions) => void;
  onReset: () => void;
}

export const IncidentFilterBar: React.FC<IncidentFilterBarProps> = ({ filters, onChange, onReset }) => {
  return (
    <div className="card shadow-sm border-0 mb-4 bg-light">
      <div className="card-body">
        <div className="row g-2 align-items-center">
          <div className="col-12 col-md-4">
            <div className="input-group">
              <span className="input-group-text bg-white border-end-0">
                <i className="bi bi-search text-muted"></i>
              </span>
              <input
                type="text"
                className="form-control border-start-0"
                placeholder="Search title or description..."
                value={filters.search || ''}
                onChange={(e) => onChange({ ...filters, search: e.target.value, page: 0 })}
              />
            </div>
          </div>

          <div className="col-6 col-md-2">
            <select
              className="form-select"
              value={filters.status || ''}
              onChange={(e) => onChange({ ...filters, status: e.target.value as IncidentStatus, page: 0 })}
            >
              <option value="">All Statuses</option>
              <option value="OPEN">Open</option>
              <option value="INVESTIGATING">Investigating</option>
              <option value="RESOLVED">Resolved</option>
              <option value="CLOSED">Closed</option>
            </select>
          </div>

          <div className="col-6 col-md-2">
            <select
              className="form-select"
              value={filters.severity || ''}
              onChange={(e) => onChange({ ...filters, severity: e.target.value as IncidentSeverity, page: 0 })}
            >
              <option value="">All Severities</option>
              <option value="CRITICAL">Critical</option>
              <option value="HIGH">High</option>
              <option value="MEDIUM">Medium</option>
              <option value="LOW">Low</option>
            </select>
          </div>

          <div className="col-6 col-md-2">
            <input
              type="text"
              className="form-control"
              placeholder="Filter service..."
              value={filters.serviceName || ''}
              onChange={(e) => onChange({ ...filters, serviceName: e.target.value, page: 0 })}
            />
          </div>

          <div className="col-6 col-md-2 d-flex gap-2">
            <button className="btn btn-outline-secondary w-100" onClick={onReset} title="Clear Filters">
              <i className="bi bi-arrow-counterclockwise me-1"></i>
              Reset
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
