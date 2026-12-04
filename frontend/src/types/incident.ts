export type IncidentSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type IncidentStatus = 'OPEN' | 'INVESTIGATING' | 'RESOLVED' | 'CLOSED';

export interface Incident {
  id: string;
  title: string;
  description: string;
  serviceName?: string | null;
  errorMessage?: string | null;
  severity: IncidentSeverity;
  status: IncidentStatus;
  owner?: string | null;
  resolutionNotes?: string | null;
  createdAt: string;
  updatedAt: string;
  resolvedAt?: string | null;
}

export interface IncidentHistory {
  id: string;
  incidentId: string;
  action: string;
  oldValue?: string | null;
  newValue?: string | null;
  changedBy?: string | null;
  comment?: string | null;
  timestamp: string;
}

export interface CreateIncidentPayload {
  title: string;
  description: string;
  serviceName?: string;
  errorMessage?: string;
  severity: IncidentSeverity;
  owner?: string;
  createdBy?: string;
}

export interface UpdateIncidentPayload {
  title?: string;
  description?: string;
  serviceName?: string;
  errorMessage?: string;
  severity?: IncidentSeverity;
  status?: IncidentStatus;
  owner?: string;
  resolutionNotes?: string;
  changedBy?: string;
  changeComment?: string;
}

export interface IncidentFilterOptions {
  status?: IncidentStatus | '';
  severity?: IncidentSeverity | '';
  owner?: string;
  serviceName?: string;
  search?: string;
  page?: number;
  size?: number;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface IncidentStats {
  totalCount: number;
  openCount: number;
  investigatingCount: number;
  criticalCount: number;
  highCount: number;
  resolvedCount: number;
  closedCount: number;
}

export interface CacheStatus {
  status: string;
  provider: string;
  activeCaches: string[];
  totalKeyCount: number;
  keysPerCache: Record<string, number>;
  host: string;
  port: number;
}
