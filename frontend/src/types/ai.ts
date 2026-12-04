import { IncidentSeverity, IncidentStatus } from './incident';

export interface SimilarIncident {
  id: string;
  title: string;
  serviceName: string;
  severity: IncidentSeverity;
  status: IncidentStatus;
  resolutionNotes: string | null;
  resolvedAt: string | null;
  similarityScore: number;
  matchingFactors: string[];
}

export interface AiAnalysis {
  incidentId: string;
  analyzedAt: string;
  category: string;
  confidenceScore: number;
  rootCauseHypothesis: string;
  immediateMitigations: string[];
  permanentRemediations: string[];
  runbookCommands: string[];
  recommendedSeverity: IncidentSeverity;
  similarIncidents: SimilarIncident[];
  aiEngine: string;
}

export interface IncidentSummary {
  incidentId: string;
  title: string;
  status: IncidentStatus;
  severity: IncidentSeverity;
  executiveSummary: string;
  duration: string;
  detectedAt: string;
  resolvedAt: string | null;
  timelineHighlights: string[];
  fullMarkdownReport: string;
}

export interface ApplyResolutionPayload {
  resolutionNotes: string;
  comment?: string;
  markResolved: boolean;
}
