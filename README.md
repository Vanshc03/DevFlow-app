# DevFlow

> A platform that helps engineering teams report, track, investigate, and resolve software incidents in a structured way, with automation and AI-assisted troubleshooting.

---

## Architecture Overview

```
                      ┌────────────────────────────────────────┐
                      │          React + TypeScript            │
                      │   (Bootstrap Dashboard & Live Events)  │
                      └──────────────────┬─────────────────────┘
                                         │  HTTP / REST (JWT Auth)
                                         ▼
                      ┌────────────────────────────────────────┐
                      │           Spring Boot (Java 25)        │
                      │  REST APIs · JWT Security · RBAC       │
                      │  Lifecycle Engine · Audit Trail        │
                      └────────┬──────────┬──────────┬─────────┘
                               │          │          │
                 ┌─────────────┘          │          └─────────────┐
                 ▼                        ▼                        ▼
      ┌──────────────────┐      ┌──────────────────┐     ┌──────────────────┐
      │    PostgreSQL    │      │   Apache Kafka   │     │  Redis (Cache)   │
      │(Users/Incidents) │      │(Events/Alert/DLQ)│     │(Stats/Lookup/TTL)│
      └──────────────────┘      └──────────────────┘     └──────────────────┘
```

---

## Features Implemented

### 1. Distributed Event-Driven Processing (Apache Kafka)
- **Asynchronous Incident Events (`devflow.incident.events`)**:
  - Partitioned by `incidentId` to enforce strict sequential event ordering per incident across broker partitions.
  - Emits events on lifecycle changes: `INCIDENT_CREATED`, `STATUS_CHANGED`, `SEVERITY_CHANGED`, `OWNER_ASSIGNED`, `INCIDENT_RESOLVED`, `INCIDENT_CLOSED`.
- **Intelligent Notification Routing**:
  - `CRITICAL` severity ➔ Dispatched to PagerDuty (`🚨 [PAGERDUTY ESCALATION]`).
  - `HIGH` severity ➔ Dispatched to Slack `#incidents-prod`.
  - Workflow resolutions (`RESOLVED` / `CLOSED`) ➔ Dispatched to Slack `#incidents-resolved`.
- **Consumer Idempotency**:
  - Event deduplication tracking unique `eventId` tokens to guarantee safe, exactly-once notification semantics during rebalances or retries.
- **Resilience & Dead-Letter Queue (DLQ)**:
  - `DefaultErrorHandler` configured with automatic retries and exponential/fixed backoff.
  - Poison pills or fatal unhandled errors are automatically captured by `DeadLetterPublishingRecoverer` and forwarded to `devflow.incident.events.DLQ`.
  - Dedicated `IncidentDlqConsumer` logs operational alerts and surfaces DLQ incidents to the UI.

### 2. Security & Authentication (Spring Security 6 + JJWT)
- **Stateless JWT Authentication**: Secure HMAC-SHA256 token generation, expiration enforcement, and claims parsing (`userId`, `role`, `email`, `fullName`).
- **Role-Based Access Control (RBAC)**:
  - `ADMIN`: Full privileges (CRUD incidents, delete incidents, user management).
  - `ENGINEER`: Create and investigate incidents, transition workflow states, edit notes and severity.
  - `VIEWER`: Read-only access to view incidents, metrics, logs, and audit trail timeline.
- **Pre-seeded Demo Accounts**:
  - `admin` / `admin123` (`ADMIN`)
  - `engineer` / `engineer123` (`ENGINEER`)
  - `viewer` / `viewer123` (`VIEWER`)
- **Automatic Audit Attribution**: Audit trail entries (`IncidentHistory`) automatically capture the authenticated username as the actor when creating or updating incidents.
- **Security Exception Handling**: JSON RFC-compliant `401 Unauthorized` and `403 Forbidden` responses for unauthenticated requests and insufficient permissions.

### 3. Backend Incident Engine (Spring Boot 4 + Java 25)
- **Incident CRUD & State Engine**: Lifecycle state transitions (`OPEN` -> `INVESTIGATING` -> `RESOLVED` -> `CLOSED`), preventing illegal jumps.
- **Audit Trail**: Every property update, owner reassignment, or state shift is logged to `IncidentHistory` with actor, timestamp, and optional comment.
- **Dynamic Search & Filtering**: JPA Specification supporting text search (title & description), status, severity, owner, and service name with pagination and sorting.
- **Global Error Handling**: Centralized controller advice handling 404s, bad state transitions (400), validation violations (400), authentication failures (401), and permission denials (403).
- **Automated Integration Tests**: 32 passing integration tests covering Core Incidents, Auth, RBAC permissions, Kafka Event/DLQ workflows, Redis Cache & Rate Limiting, and AI Troubleshooting / RAG.

### 4. High-Performance Redis Caching & Resilience (Phase 4)
- **Multi-Tier TTL Caching**:
  - `incidents` (10 min TTL): Fast lookup by UUID (`GET /api/v1/incidents/{id}`) bypassing database queries on repetitive access.
  - `incident-stats` (2 min TTL): Aggregated dashboard metrics (`totalCount`, `openCount`, `criticalCount`, `investigatingCount`, `resolvedCount`) cached for high concurrency.
  - `incident-history` (5 min TTL): Incident audit timeline entries cached per incident.
- **Cache Eviction Lifecycle**:
  - Incident updates and deletions automatically evict individual incident entries, stats cache, and audit history.
  - New incident creation automatically invalidates the `incident-stats` aggregate cache.
- **Resilient Fallback (`CustomCacheErrorHandler`)**:
  - Implements Spring Cache error handlers to catch Redis network hiccups or connection drops, gracefully falling back to database queries without failing client requests.
- **Distributed Rate Limiting (`RedisRateLimiterService`)**:
  - Sliding/fixed window token protection for sensitive endpoints with fail-open fallback.
- **Cache Telemetry & Management REST API**:
  - `GET /api/v1/cache/status`: Inspect live cache provider, connection health, and entry count per cache region.
  - `POST /api/v1/cache/clear`: Selectively or globally flush caches (Admin/Engineer role).
  - `DELETE /api/v1/cache/incidents/{id}`: Manually evict specific records (Admin role).

### 5. AI-Assisted Troubleshooting & RAG Engine (Phase 5)
- **Automated Root Cause Diagnosis (`AiDiagnosticEngine`)**:
  - Automatically identifies failure signatures: Database connection pool starvation (HikariCP), Kafka consumer lag & broker timeouts, Redis memory/partition anomalies, JVM heap exhaustion (OOM), downstream network latency/5xx, and security authorization failures.
  - Generates confidence score, root cause hypothesis, and actionable severity adjustments.
- **Historical RAG Incident Retrieval (`SimilarIncidentMatcher`)**:
  - Compares active incidents against resolved historical incidents in PostgreSQL using tokenized symptom analysis, service exact matching, and error stack frame correlation.
  - Surfaces proven historical fixes and post-mortem notes with similarity percentages.
- **Executable Runbook Shell Commands**:
  - Automatically generates copy-ready CLI commands (e.g. `docker exec`, `psql`, `redis-cli`, `kafka-consumer-groups`) tailored to the failure pattern.
- **Incident Post-Mortem & Summary Generator (`IncidentSummarizerService`)**:
  - Derives Mean Time to Resolution (MTTR), chronological milestone timeline, executive summary, and complete exportable Markdown post-mortem document.
- **1-Click Resolution Applicator**:
  - Allows engineers to directly apply AI/RAG-recommended resolution notes to the incident and optionally resolve it in a single click (`POST /api/v1/incidents/{id}/ai/apply-resolution`).

### 6. Frontend (React 18 + TypeScript + Bootstrap 5)
- **AI Diagnostic Copilot & RAG Panel**:
  - Integrated into the **AI Troubleshooter** tab of the incident modal.
  - Live AI diagnostics with confidence meter, root cause analysis, immediate & long-term remediation checklist, and copyable runbook commands.
  - Historical RAG matches card with similarity scores and 1-click **"Apply This Fix to Incident"** button.
  - Exportable Markdown Post-Mortem viewer with 1-click copy to clipboard.
- **Kafka Event Stream Drawer**: Real-time notification bell and event drawer displaying live messages routed across PagerDuty, Slack, and DLQ with unread badge indicators.
- **Redis Cache Manager Modal**: Live cache status modal in navbar displaying connection status, key counts per region, and on-demand cache purge controls.
- **Cached System Metrics Overview**: Live metric cards backed by `/api/v1/incidents/stats` with Redis cache hit indicator.
- **Authentication & RBAC Bar**: Shows logged-in user profile with role badge, one-click switch between demo roles (Admin/Engineer/Viewer), and JWT token management.
- **Incident Dashboard**: Metric cards (Total, Active/Open, Critical, Investigating/Resolved).
- **Filter & Search Toolbar**: Real-time filtering by status, severity, service, and full-text keyword search.
- **Incident Table**: Status & severity indicators, service tags, owner badges, pagination, and role-guarded deletion (Admin-only).
- **Create Incident Modal**: Form validation for reporting incidents, with fields for service, severity, description, error logs, and initial assignment.
- **Investigation & Audit Modal**:
  - Role-guarded workflow state progression (`Start Investigation`, `Resolve`, `Close`, `Reopen`).
  - Diagnostic logs / stack trace inspector.
  - Property updates (owner assignment, severity, resolution notes).
  - Chronological audit trail timeline showing history and author comments.
  - Interactive AI Troubleshooter Copilot tab.

---

## Quickstart Guide

### Prerequisites
- Java 25 (OpenJDK / Temurin)
- Node.js 20+ & npm
- Docker (optional for local PostgreSQL, Redis, & Apache Kafka)

### 1. Start Infrastructure Services (Optional)
```bash
docker compose up -d
```
*(Tests and local run fall back to embedded in-memory PostgreSQL mode and embedded Kafka broker when Docker is offline).*

### 2. Run the Backend API
```bash
./gradlew bootRun
```
The REST API will be available at: `http://localhost:8080/api/v1`

#### Default Demo Credentials
| Username | Password | Role | Capabilities |
|---|---|---|---|
| `admin` | `admin123` | `ADMIN` | Full control + incident deletion |
| `engineer` | `engineer123` | `ENGINEER` | Create & update incidents, advance states |
| `viewer` | `viewer123` | `VIEWER` | Read-only access to board and timeline |

### 3. Run the Frontend Dashboard
```bash
cd frontend
npm install
npm run dev
```
Open [http://localhost:3000](http://localhost:3000) in your browser. (API requests are automatically proxied to port 8080).

### 4. Running Backend Tests
```bash
./gradlew test
```

### 5. Building Frontend for Production
```bash
cd frontend
npm run build
```
