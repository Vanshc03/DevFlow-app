import React from 'react';
import { Incident, IncidentStats } from '../types/incident';

interface StatsOverviewProps {
  incidents: Incident[];
  totalElements: number;
  stats?: IncidentStats | null;
  cacheConnected?: boolean;
}

export const StatsOverview: React.FC<StatsOverviewProps> = ({
  incidents,
  totalElements,
  stats,
  cacheConnected = true
}) => {
  const total = stats ? stats.totalCount : totalElements;
  const openCount = stats ? stats.openCount : incidents.filter(i => i.status === 'OPEN').length;
  const investigatingCount = stats ? stats.investigatingCount : incidents.filter(i => i.status === 'INVESTIGATING').length;
  const criticalCount = stats ? stats.criticalCount : incidents.filter(i => i.severity === 'CRITICAL').length;
  const resolvedCount = stats
    ? stats.resolvedCount + stats.closedCount
    : incidents.filter(i => i.status === 'RESOLVED' || i.status === 'CLOSED').length;

  return (
    <div className="mb-4">
      <div className="d-flex justify-content-between align-items-center mb-2">
        <h6 className="text-secondary fw-semibold small text-uppercase mb-0">System Metrics</h6>
        {stats && (
          <span className="badge bg-light text-secondary border d-flex align-items-center gap-1 font-monospace" style={{ fontSize: '0.75rem' }}>
            <i className={`bi bi-lightning-charge-fill ${cacheConnected ? 'text-danger' : 'text-warning'}`}></i>
            <span>{cacheConnected ? 'Redis Cache: Hit' : 'In-Memory Cache'}</span>
          </span>
        )}
      </div>

      <div className="row g-3">
        <div className="col-12 col-sm-6 col-lg-3">
          <div className="card shadow-sm border-0 border-start border-primary border-4 h-100">
            <div className="card-body">
              <div className="d-flex justify-content-between align-items-center">
                <div>
                  <h6 className="text-muted fw-bold text-uppercase small mb-1">Total Incidents</h6>
                  <div className="fs-3 fw-bold text-dark">{total}</div>
                </div>
                <div className="bg-primary-subtle text-primary p-3 rounded-circle">
                  <i className="bi bi-collection fs-4"></i>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="col-12 col-sm-6 col-lg-3">
          <div className="card shadow-sm border-0 border-start border-warning border-4 h-100">
            <div className="card-body">
              <div className="d-flex justify-content-between align-items-center">
                <div>
                  <h6 className="text-muted fw-bold text-uppercase small mb-1">Active / Open</h6>
                  <div className="fs-3 fw-bold text-warning">{openCount}</div>
                </div>
                <div className="bg-warning-subtle text-warning p-3 rounded-circle">
                  <i className="bi bi-exclamation-triangle fs-4"></i>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="col-12 col-sm-6 col-lg-3">
          <div className="card shadow-sm border-0 border-start border-danger border-4 h-100">
            <div className="card-body">
              <div className="d-flex justify-content-between align-items-center">
                <div>
                  <h6 className="text-muted fw-bold text-uppercase small mb-1">Critical Issues</h6>
                  <div className="fs-3 fw-bold text-danger">{criticalCount}</div>
                </div>
                <div className="bg-danger-subtle text-danger p-3 rounded-circle">
                  <i className="bi bi-fire fs-4"></i>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="col-12 col-sm-6 col-lg-3">
          <div className="card shadow-sm border-0 border-start border-success border-4 h-100">
            <div className="card-body">
              <div className="d-flex justify-content-between align-items-center">
                <div>
                  <h6 className="text-muted fw-bold text-uppercase small mb-1">Investigating / Done</h6>
                  <div className="fs-3 fw-bold text-success">{investigatingCount} / {resolvedCount}</div>
                </div>
                <div className="bg-success-subtle text-success p-3 rounded-circle">
                  <i className="bi bi-check-circle fs-4"></i>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
