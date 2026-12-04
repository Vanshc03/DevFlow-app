import React from 'react';
import { User, UserRole } from '../types/auth';

interface NavbarProps {
  currentUser: User | null;
  unreadNotificationCount: number;
  onOpenCreateModal: () => void;
  onOpenAuthModal: () => void;
  onOpenNotifications: () => void;
  onOpenCacheModal: () => void;
  onLogout: () => void;
  onRefresh: () => void;
  isLoading: boolean;
}

export const Navbar: React.FC<NavbarProps> = ({
  currentUser,
  unreadNotificationCount,
  onOpenCreateModal,
  onOpenAuthModal,
  onOpenNotifications,
  onOpenCacheModal,
  onLogout,
  onRefresh,
  isLoading
}) => {
  const getRoleBadge = (role: UserRole) => {
    switch (role) {
      case 'ADMIN':
        return <span className="badge bg-danger text-uppercase px-2 py-1"><i className="bi bi-shield-lock me-1"></i>ADMIN</span>;
      case 'ENGINEER':
        return <span className="badge bg-primary text-uppercase px-2 py-1"><i className="bi bi-gear me-1"></i>ENGINEER</span>;
      case 'VIEWER':
        return <span className="badge bg-secondary text-uppercase px-2 py-1"><i className="bi bi-eye me-1"></i>VIEWER</span>;
    }
  };

  const canCreateIncident = currentUser && (currentUser.role === 'ADMIN' || currentUser.role === 'ENGINEER');

  return (
    <nav className="navbar navbar-expand-lg navbar-dark bg-dark px-4 py-3 shadow-sm">
      <div className="container-fluid">
        <a className="navbar-brand d-flex align-items-center gap-2 fw-bold" href="#">
          <span className="badge bg-danger rounded-circle p-2">
            <i className="bi bi-shield-exclamation text-white"></i>
          </span>
          <span className="fs-4 tracking-tight">DevFlow</span>
          <span className="badge bg-secondary ms-2 small">v1.3 · Kafka & Redis</span>
        </a>

        <div className="d-flex align-items-center gap-3">
          {/* Redis Cache Status & Management */}
          <button
            className="btn btn-outline-danger btn-sm d-flex align-items-center gap-1 px-3 text-light"
            onClick={onOpenCacheModal}
            title="Redis Cache & Performance Management"
          >
            <i className="bi bi-hdd-network-fill text-danger"></i>
            <span className="d-none d-md-inline">Redis Cache</span>
          </button>

          {/* Kafka Notifications Bell */}
          <button
            className="btn btn-outline-light btn-sm position-relative d-flex align-items-center gap-1 px-3"
            onClick={onOpenNotifications}
            title="Kafka Event Notifications & Alerts"
          >
            <i className="bi bi-bell-fill text-warning"></i>
            <span className="d-none d-md-inline">Events</span>
            {unreadNotificationCount > 0 && (
              <span className="position-absolute top-0 start-100 translate-middle badge rounded-pill bg-danger">
                {unreadNotificationCount}
              </span>
            )}
          </button>

          {/* User profile & RBAC indicator */}
          {currentUser ? (
            <div className="d-flex align-items-center gap-2 bg-secondary bg-opacity-25 px-3 py-1 rounded-pill border border-secondary border-opacity-50 text-white">
              <i className="bi bi-person-circle fs-5 text-light"></i>
              <div className="d-flex flex-column text-start">
                <div className="d-flex align-items-center gap-2">
                  <span className="fw-semibold small">{currentUser.fullName}</span>
                  {getRoleBadge(currentUser.role)}
                </div>
                <span className="text-light text-opacity-75" style={{ fontSize: '0.75rem' }}>@{currentUser.username}</span>
              </div>
              <button
                className="btn btn-link btn-sm text-light text-opacity-75 p-0 ms-2 text-decoration-none"
                onClick={onOpenAuthModal}
                title="Switch Account / Demo Role"
              >
                <i className="bi bi-arrow-repeat fs-6"></i>
              </button>
              <button
                className="btn btn-link btn-sm text-danger p-0 ms-1 text-decoration-none"
                onClick={onLogout}
                title="Sign Out"
              >
                <i className="bi bi-box-arrow-right fs-6"></i>
              </button>
            </div>
          ) : (
            <button
              className="btn btn-outline-warning btn-sm d-flex align-items-center gap-2 fw-semibold px-3"
              onClick={onOpenAuthModal}
            >
              <i className="bi bi-box-arrow-in-right"></i>
              <span>Sign In / Demo Roles</span>
            </button>
          )}

          <button
            className="btn btn-outline-light btn-sm d-flex align-items-center gap-2"
            onClick={onRefresh}
            disabled={isLoading}
            title="Refresh Incident Board"
          >
            <i className={`bi bi-arrow-clockwise ${isLoading ? 'spin' : ''}`}></i>
            <span>Refresh</span>
          </button>

          <button
            className="btn btn-primary d-flex align-items-center gap-2 px-3 fw-semibold shadow-sm"
            onClick={onOpenCreateModal}
            disabled={!canCreateIncident}
            title={canCreateIncident ? 'Report a new software incident' : 'Requires ENGINEER or ADMIN role to report incidents'}
          >
            <i className="bi bi-plus-circle"></i>
            <span>Report Incident</span>
          </button>
        </div>
      </div>
    </nav>
  );
};
