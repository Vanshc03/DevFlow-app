import {
  CacheStatus,
  CreateIncidentPayload,
  Incident,
  IncidentFilterOptions,
  IncidentHistory,
  IncidentStats,
  PageResponse,
  UpdateIncidentPayload
} from '../types/incident';
import { AuthResponse, LoginPayload, RegisterPayload, User } from '../types/auth';
import { Notification } from '../types/notification';
import { AiAnalysis, ApplyResolutionPayload, IncidentSummary, SimilarIncident } from '../types/ai';

const TOKEN_KEY = 'devflow_jwt_token';
const USER_KEY = 'devflow_user';

export const authStorage = {
  getToken: (): string | null => localStorage.getItem(TOKEN_KEY),
  setToken: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  removeToken: () => localStorage.removeItem(TOKEN_KEY),
  getUser: (): User | null => {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw);
    } catch {
      return null;
    }
  },
  setUser: (user: User) => localStorage.setItem(USER_KEY, JSON.stringify(user)),
  clear: () => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  }
};

function getAuthHeaders(extraHeaders: Record<string, string> = {}): Record<string, string> {
  const token = authStorage.getToken();
  const headers: Record<string, string> = { ...extraHeaders };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  return headers;
}

const BASE_URL = '/api/v1/incidents';

export const authApi = {
  async login(payload: LoginPayload): Promise<AuthResponse> {
    const res = await fetch('/api/v1/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Invalid username or password');
    }
    const data: AuthResponse = await res.json();
    authStorage.setToken(data.token);
    authStorage.setUser({
      id: data.userId,
      username: data.username,
      email: data.email,
      fullName: data.fullName,
      role: data.role
    });
    return data;
  },

  async register(payload: RegisterPayload): Promise<AuthResponse> {
    const res = await fetch('/api/v1/auth/register', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Registration failed');
    }
    const data: AuthResponse = await res.json();
    authStorage.setToken(data.token);
    authStorage.setUser({
      id: data.userId,
      username: data.username,
      email: data.email,
      fullName: data.fullName,
      role: data.role
    });
    return data;
  },

  async getCurrentUser(): Promise<User> {
    const res = await fetch('/api/v1/auth/me', {
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to fetch current user');
    }
    const user: User = await res.json();
    authStorage.setUser(user);
    return user;
  },

  logout(): void {
    authStorage.clear();
  }
};

export const incidentApi = {
  async getIncidents(filters: IncidentFilterOptions = {}): Promise<PageResponse<Incident>> {
    const params = new URLSearchParams();
    if (filters.status) params.append('status', filters.status);
    if (filters.severity) params.append('severity', filters.severity);
    if (filters.owner) params.append('owner', filters.owner);
    if (filters.serviceName) params.append('serviceName', filters.serviceName);
    if (filters.search) params.append('search', filters.search);
    if (filters.page !== undefined) params.append('page', filters.page.toString());
    if (filters.size !== undefined) params.append('size', filters.size.toString());

    const url = params.toString() ? `${BASE_URL}?${params.toString()}` : BASE_URL;
    const res = await fetch(url, {
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch incidents (${res.status})`);
    }
    return res.json();
  },

  async getIncidentById(id: string): Promise<Incident> {
    const res = await fetch(`${BASE_URL}/${id}`, {
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to get incident ${id}`);
    }
    return res.json();
  },

  async createIncident(payload: CreateIncidentPayload): Promise<Incident> {
    const res = await fetch(BASE_URL, {
      method: 'POST',
      headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
      body: JSON.stringify(payload)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to create incident');
    }
    return res.json();
  },

  async updateIncident(id: string, payload: UpdateIncidentPayload): Promise<Incident> {
    const res = await fetch(`${BASE_URL}/${id}`, {
      method: 'PATCH',
      headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
      body: JSON.stringify(payload)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to update incident');
    }
    return res.json();
  },

  async deleteIncident(id: string): Promise<void> {
    const res = await fetch(`${BASE_URL}/${id}`, {
      method: 'DELETE',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to delete incident');
    }
  },

  async getIncidentHistory(id: string): Promise<IncidentHistory[]> {
    const res = await fetch(`${BASE_URL}/${id}/history`, {
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to fetch incident history');
    }
    return res.json();
  },

  async getIncidentStats(): Promise<IncidentStats> {
    const res = await fetch(`${BASE_URL}/stats`, {
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to fetch incident statistics');
    }
    return res.json();
  }
};

const NOTIFICATIONS_URL = '/api/v1/notifications';

export const notificationApi = {
  async getRecentNotifications(): Promise<Notification[]> {
    const res = await fetch(NOTIFICATIONS_URL, {
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      return [];
    }
    return res.json();
  },

  async markAsRead(id: string): Promise<void> {
    await fetch(`${NOTIFICATIONS_URL}/${id}/read`, {
      method: 'PATCH',
      headers: getAuthHeaders()
    });
  },

  async markAllAsRead(): Promise<void> {
    await fetch(`${NOTIFICATIONS_URL}/mark-all-read`, {
      method: 'POST',
      headers: getAuthHeaders()
    });
  }
};

const CACHE_URL = '/api/v1/cache';

export const cacheApi = {
  async getStatus(): Promise<CacheStatus> {
    const res = await fetch(`${CACHE_URL}/status`, {
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to get cache status');
    }
    return res.json();
  },

  async clearCache(cacheName?: string): Promise<{ message: string }> {
    const url = cacheName ? `${CACHE_URL}/clear?cacheName=${encodeURIComponent(cacheName)}` : `${CACHE_URL}/clear`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to clear cache');
    }
    return res.json();
  },

  async evictIncident(id: string): Promise<void> {
    const res = await fetch(`${CACHE_URL}/incidents/${id}`, {
      method: 'DELETE',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to evict incident from cache');
    }
  }
};

export const aiApi = {
  async analyzeIncident(id: string): Promise<AiAnalysis> {
    const res = await fetch(`${BASE_URL}/${id}/ai/analyze`, {
      method: 'POST',
      headers: getAuthHeaders({ 'Content-Type': 'application/json' })
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to run AI diagnostic analysis');
    }
    return res.json();
  },

  async getSimilarIncidents(id: string, limit: number = 3): Promise<SimilarIncident[]> {
    const res = await fetch(`${BASE_URL}/${id}/ai/similar?limit=${limit}`, {
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to fetch similar incidents');
    }
    return res.json();
  },

  async getIncidentSummary(id: string): Promise<IncidentSummary> {
    const res = await fetch(`${BASE_URL}/${id}/ai/summary`, {
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to generate incident summary');
    }
    return res.json();
  },

  async applyResolution(id: string, payload: ApplyResolutionPayload): Promise<Incident> {
    const res = await fetch(`${BASE_URL}/${id}/ai/apply-resolution`, {
      method: 'POST',
      headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
      body: JSON.stringify(payload)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || 'Failed to apply resolution to incident');
    }
    return res.json();
  }
};
