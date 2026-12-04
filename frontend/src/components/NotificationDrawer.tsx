import React from 'react';
import { Notification, NotificationChannel } from '../types/notification';

interface NotificationDrawerProps {
  isOpen: boolean;
  onClose: () => void;
  notifications: Notification[];
  onMarkAsRead: (id: string) => Promise<void>;
  onMarkAllAsRead: () => Promise<void>;
  onSelectIncidentId?: (id: string) => void;
}

export const NotificationDrawer: React.FC<NotificationDrawerProps> = ({
  isOpen,
  onClose,
  notifications,
  onMarkAsRead,
  onMarkAllAsRead,
  onSelectIncidentId
}) => {
  if (!isOpen) return null;

  const getChannelBadge = (channel: NotificationChannel) => {
    switch (channel) {
      case 'PAGERDUTY':
        return <span className="badge bg-danger text-uppercase"><i className="bi bi-bell-fill me-1"></i>PagerDuty Escalation</span>;
      case 'SLACK_ALERTS':
        return <span className="badge bg-primary text-uppercase"><i className="bi bi-chat-dots-fill me-1"></i>Slack Alerts</span>;
      case 'DLQ_OPERATIONS':
        return <span className="badge bg-dark text-white text-uppercase"><i className="bi bi-exclamation-octagon-fill text-warning me-1"></i>Kafka DLQ</span>;
      case 'EMAIL':
        return <span className="badge bg-info text-dark text-uppercase"><i className="bi bi-envelope-fill me-1"></i>Email</span>;
    }
  };

  const formatDate = (isoString: string) => {
    try {
      const d = new Date(isoString);
      return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' }) +
        ' · ' + d.toLocaleDateString([], { month: 'short', day: 'numeric' });
    } catch {
      return isoString;
    }
  };

  return (
    <div
      className="modal show d-block"
      tabIndex={-1}
      style={{ backgroundColor: 'rgba(0,0,0,0.5)', zIndex: 1055 }}
      onClick={onClose}
    >
      <div
        className="modal-dialog modal-dialog-scrollable modal-lg"
        onClick={(e) => e.stopPropagation()}
        style={{ margin: '1.75rem auto' }}
      >
        <div className="modal-content shadow-lg border-0">
          <div className="modal-header bg-dark text-white">
            <div className="d-flex align-items-center gap-2">
              <span className="badge bg-danger p-2 rounded-circle">
                <i className="bi bi-broadcast"></i>
              </span>
              <div>
                <h5 className="modal-title mb-0">Kafka Event Stream & Notifications</h5>
                <small className="text-light text-opacity-75" style={{ fontSize: '0.8rem' }}>
                  Live consumer events dispatched across PagerDuty, Slack, and DLQ
                </small>
              </div>
            </div>
            <button type="button" className="btn-close btn-close-white" onClick={onClose} aria-label="Close"></button>
          </div>

          <div className="modal-body p-3 bg-light">
            <div className="d-flex justify-content-between align-items-center mb-3 px-1">
              <span className="small text-muted fw-semibold">
                Showing {notifications.length} recent events
              </span>
              {notifications.some((n) => !n.read) && (
                <button
                  className="btn btn-sm btn-outline-secondary d-flex align-items-center gap-1"
                  onClick={onMarkAllAsRead}
                >
                  <i className="bi bi-check2-all"></i>
                  <span>Mark All as Read</span>
                </button>
              )}
            </div>

            {notifications.length === 0 ? (
              <div className="text-center py-5 text-muted">
                <i className="bi bi-inbox fs-1 d-block mb-2 text-secondary"></i>
                <p className="mb-0">No notifications yet.</p>
                <small>Create or update an incident to trigger Kafka event consumers.</small>
              </div>
            ) : (
              <div className="d-flex flex-column gap-2">
                {notifications.map((n) => (
                  <div
                    key={n.id}
                    className={`card border-0 shadow-sm p-3 ${n.read ? 'bg-white opacity-75' : 'bg-white border-start border-4 border-primary'}`}
                    style={{ transition: 'all 0.2s ease' }}
                  >
                    <div className="d-flex justify-content-between align-items-start mb-2">
                      <div className="d-flex align-items-center gap-2">
                        {getChannelBadge(n.channel)}
                        <span className="small text-muted">{formatDate(n.createdAt)}</span>
                      </div>
                      {!n.read && (
                        <button
                          className="btn btn-link btn-sm text-secondary p-0 text-decoration-none"
                          onClick={() => onMarkAsRead(n.id)}
                          title="Mark as read"
                        >
                          <i className="bi bi-check-circle"></i>
                        </button>
                      )}
                    </div>

                    <h6 className="fw-bold mb-1 text-dark">{n.title}</h6>
                    <p className="small text-secondary mb-2">{n.message}</p>

                    <div className="d-flex justify-content-between align-items-center pt-2 border-top">
                      <span className="small text-muted font-monospace" style={{ fontSize: '0.75rem' }}>
                        To: {n.recipient || 'all-subscribers'}
                      </span>
                      {n.incidentId && onSelectIncidentId && (
                        <button
                          className="btn btn-sm btn-outline-primary py-0 px-2 small"
                          style={{ fontSize: '0.75rem' }}
                          onClick={() => {
                            onClose();
                            onSelectIncidentId(n.incidentId!);
                          }}
                        >
                          View Incident <i className="bi bi-arrow-right"></i>
                        </button>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
