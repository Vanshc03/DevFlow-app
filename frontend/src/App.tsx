import React, { useCallback, useEffect, useState } from 'react';
import { Navbar } from './components/Navbar';
import { StatsOverview } from './components/StatsOverview';
import { IncidentFilterBar } from './components/IncidentFilterBar';
import { IncidentTable } from './components/IncidentTable';
import { CreateIncidentModal } from './components/CreateIncidentModal';
import { IncidentDetailModal } from './components/IncidentDetailModal';
import { AuthModal } from './components/AuthModal';
import { NotificationDrawer } from './components/NotificationDrawer';
import { CacheManagementModal } from './components/CacheManagementModal';
import {
  CreateIncidentPayload,
  Incident,
  IncidentFilterOptions,
  IncidentStats,
  UpdateIncidentPayload
} from './types/incident';
import { User } from './types/auth';
import { Notification } from './types/notification';
import { authApi, authStorage, incidentApi, notificationApi } from './services/api';

export const App: React.FC = () => {
  const [currentUser, setCurrentUser] = useState<User | null>(authStorage.getUser());
  const [isAuthModalOpen, setIsAuthModalOpen] = useState(false);

  const [incidents, setIncidents] = useState<Incident[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [isLoading, setIsLoading] = useState(false);
  const [toastMessage, setToastMessage] = useState<{ text: string; type: 'success' | 'danger' } | null>(null);

  // Kafka notifications state
  const [notifications, setNotifications] = useState<Notification[]>([]);
  const [isNotificationDrawerOpen, setIsNotificationDrawerOpen] = useState(false);

  // Redis cache state & telemetry
  const [stats, setStats] = useState<IncidentStats | null>(null);
  const [isCacheModalOpen, setIsCacheModalOpen] = useState(false);

  const [filters, setFilters] = useState<IncidentFilterOptions>({
    page: 0,
    size: 10
  });

  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [selectedIncident, setSelectedIncident] = useState<Incident | null>(null);

  const showToast = (text: string, type: 'success' | 'danger' = 'success') => {
    setToastMessage({ text, type });
    setTimeout(() => setToastMessage(null), 4000);
  };

  // Attempt initial session check or auto-login with default engineer demo account
  useEffect(() => {
    const initAuth = async () => {
      if (authStorage.getToken()) {
        try {
          const user = await authApi.getCurrentUser();
          setCurrentUser(user);
        } catch {
          try {
            const res = await authApi.login({ usernameOrEmail: 'engineer', password: 'engineer123' });
            setCurrentUser({
              id: res.userId,
              username: res.username,
              email: res.email,
              fullName: res.fullName,
              role: res.role
            });
          } catch {
            authStorage.clear();
            setCurrentUser(null);
          }
        }
      } else {
        try {
          const res = await authApi.login({ usernameOrEmail: 'engineer', password: 'engineer123' });
          setCurrentUser({
            id: res.userId,
            username: res.username,
            email: res.email,
            fullName: res.fullName,
            role: res.role
          });
        } catch {
          // Backend might still be starting or offline
        }
      }
    };
    initAuth();
  }, []);

  const loadIncidents = useCallback(async () => {
    try {
      setIsLoading(true);
      const data = await incidentApi.getIncidents(filters);
      setIncidents(data.content);
      setTotalElements(data.totalElements);
      setTotalPages(data.totalPages);
    } catch (err: unknown) {
      if (err instanceof Error) {
        if (err.message.includes('401') || err.message.toLowerCase().includes('unauthorized')) {
          setIsAuthModalOpen(true);
        }
        showToast(err.message, 'danger');
      } else {
        showToast('Failed to load incidents', 'danger');
      }
    } finally {
      setIsLoading(false);
    }
  }, [filters]);

  const loadNotifications = useCallback(async () => {
    if (!currentUser) return;
    try {
      const data = await notificationApi.getRecentNotifications();
      setNotifications(data);
    } catch {
      // ignore in silent polling
    }
  }, [currentUser]);

  const loadStats = useCallback(async () => {
    if (!currentUser) return;
    try {
      const data = await incidentApi.getIncidentStats();
      setStats(data);
    } catch {
      // fallback to computed stats
    }
  }, [currentUser]);

  useEffect(() => {
    if (currentUser) {
      loadIncidents();
      loadStats();
      loadNotifications();
      const interval = setInterval(loadNotifications, 5000);
      return () => clearInterval(interval);
    }
  }, [currentUser, loadIncidents, loadStats, loadNotifications]);

  const handleAuthSuccess = (user: User) => {
    setCurrentUser(user);
    showToast(`Logged in as @${user.username} (${user.role})`);
    loadIncidents();
    loadStats();
    loadNotifications();
  };

  const handleLogout = () => {
    authApi.logout();
    setCurrentUser(null);
    setIncidents([]);
    setStats(null);
    setNotifications([]);
    showToast('Signed out successfully.');
    setIsAuthModalOpen(true);
  };

  const handleCreateIncident = async (payload: CreateIncidentPayload) => {
    const created = await incidentApi.createIncident(payload);
    showToast(`Incident "${created.title}" reported! Kafka event dispatched.`);
    loadIncidents();
    loadStats();
    setTimeout(loadNotifications, 1000);
  };

  const handleUpdateIncident = async (id: string, payload: UpdateIncidentPayload) => {
    const updated = await incidentApi.updateIncident(id, payload);
    setSelectedIncident(updated);
    showToast(`Incident #${id.substring(0, 8)} updated.`);
    loadIncidents();
    loadStats();
    setTimeout(loadNotifications, 1000);
  };

  const handleDeleteIncident = async (id: string) => {
    try {
      await incidentApi.deleteIncident(id);
      showToast('Incident deleted successfully.');
      if (selectedIncident?.id === id) {
        setSelectedIncident(null);
      }
      loadIncidents();
      loadStats();
      setTimeout(loadNotifications, 1000);
    } catch (err: unknown) {
      if (err instanceof Error) showToast(err.message, 'danger');
    }
  };

  const handleMarkNotificationRead = async (id: string) => {
    await notificationApi.markAsRead(id);
    setNotifications((prev) =>
      prev.map((n) => (n.id === id ? { ...n, read: true } : n))
    );
  };

  const handleMarkAllNotificationsRead = async () => {
    await notificationApi.markAllAsRead();
    setNotifications((prev) => prev.map((n) => ({ ...n, read: true })));
  };

  const handleSelectIncidentById = async (id: string) => {
    try {
      const inc = await incidentApi.getIncidentById(id);
      setSelectedIncident(inc);
    } catch (err: unknown) {
      if (err instanceof Error) showToast(err.message, 'danger');
    }
  };

  const handleResetFilters = () => {
    setFilters({ page: 0, size: 10 });
  };

  const handlePageChange = (newPage: number) => {
    setFilters((prev) => ({ ...prev, page: newPage }));
  };

  const unreadCount = notifications.filter((n) => !n.read).length;

  return (
    <div className="min-vh-100 bg-light">
      <Navbar
        currentUser={currentUser}
        unreadNotificationCount={unreadCount}
        onOpenCreateModal={() => setIsCreateModalOpen(true)}
        onOpenAuthModal={() => setIsAuthModalOpen(true)}
        onOpenNotifications={() => setIsNotificationDrawerOpen(true)}
        onOpenCacheModal={() => setIsCacheModalOpen(true)}
        onLogout={handleLogout}
        onRefresh={() => {
          loadIncidents();
          loadStats();
          loadNotifications();
        }}
        isLoading={isLoading}
      />

      <main className="container-fluid px-4 py-4">
        {toastMessage && (
          <div className="position-fixed top-0 end-0 p-3" style={{ zIndex: 1060 }}>
            <div className={`toast show align-items-center text-bg-${toastMessage.type} border-0 shadow`} role="alert">
              <div className="d-flex">
                <div className="toast-body">{toastMessage.text}</div>
                <button
                  type="button"
                  className="btn-close btn-close-white me-2 m-auto"
                  onClick={() => setToastMessage(null)}
                ></button>
              </div>
            </div>
          </div>
        )}

        <StatsOverview incidents={incidents} totalElements={totalElements} stats={stats} />

        <IncidentFilterBar
          filters={filters}
          onChange={setFilters}
          onReset={handleResetFilters}
        />

        <IncidentTable
          incidents={incidents}
          isLoading={isLoading}
          isAdmin={currentUser?.role === 'ADMIN'}
          onSelectIncident={setSelectedIncident}
          onDeleteIncident={handleDeleteIncident}
          currentPage={filters.page || 0}
          totalPages={totalPages}
          onPageChange={handlePageChange}
        />
      </main>

      <CreateIncidentModal
        isOpen={isCreateModalOpen}
        currentUser={currentUser}
        onClose={() => setIsCreateModalOpen(false)}
        onSubmit={handleCreateIncident}
      />

      <IncidentDetailModal
        incident={selectedIncident}
        currentUser={currentUser}
        onClose={() => setSelectedIncident(null)}
        onUpdate={handleUpdateIncident}
        onRefresh={async () => {
          if (selectedIncident) {
            try {
              const refreshed = await incidentApi.getIncidentById(selectedIncident.id);
              setSelectedIncident(refreshed);
            } catch (e) {
              console.error('Failed to refresh incident', e);
            }
          }
          loadIncidents();
          loadStats();
          setTimeout(loadNotifications, 1000);
        }}
      />

      <AuthModal
        isOpen={isAuthModalOpen}
        onClose={() => setIsAuthModalOpen(false)}
        onAuthSuccess={handleAuthSuccess}
      />

      <NotificationDrawer
        isOpen={isNotificationDrawerOpen}
        onClose={() => setIsNotificationDrawerOpen(false)}
        notifications={notifications}
        onMarkAsRead={handleMarkNotificationRead}
        onMarkAllAsRead={handleMarkAllNotificationsRead}
        onSelectIncidentId={handleSelectIncidentById}
      />

      <CacheManagementModal
        isOpen={isCacheModalOpen}
        onClose={() => setIsCacheModalOpen(false)}
        currentUser={currentUser}
        onCacheCleared={() => {
          loadStats();
          loadIncidents();
        }}
      />
    </div>
  );
};

export default App;
