# TalentMatch: Architecture

Status: **approved** (Phase 0 review, 2026-12-02). Decisions are recorded in §12.

## 1. Context

TalentMatch tracks a company's recruitment: recruiters publish job offers, candidates apply, recruiters review applications, schedule interviews and decide. Administrators manage accounts and supervise activity.

```
Angular SPA (localhost:4200)  --HTTP/JSON + Bearer JWT-->  Spring Boot API (localhost:8080)  --JDBC-->  SQL Server (TalentMatch DB)
```

Modular monolith: one Spring Boot application, one Angular application, one database. No microservices, cache, message broker or AI.

## 2. Technical stack

| Layer | Choice | Version | Notes |
|---|---|---|---|
| JDK | Oracle JDK (installed) | 17.0.12 | Boot 4 baseline is Java 17; no JDK 21 install |
| Backend | Spring Boot | 4.1.3 | Spring Framework 7.0.11, Spring Security 7.1.3, Hibernate 7.4.15, Jackson 3.1.8, Tomcat 11.0.27 |
| Build | Maven Wrapper (`mvnw`) | from Initializr | no global Maven needed |
| Persistence | Spring Data JPA + Hibernate | Boot-managed | `open-in-view: false`, `ddl-auto: validate` |
| Migrations | Flyway + `flyway-sqlserver` | 12.4.0 | versioned SQL = the required DB script; fallback: run the same files with `sqlcmd` |
| Driver | `mssql-jdbc` + `mssql-jdbc_auth` DLL | 13.4.0 | Windows integrated auth; Maven copies the matching x64 DLL to `target/native` (no system change) |
| Security | Spring Security + `oauth2-resource-server` (Nimbus JWT 10.9.1, HS256) | Boot-managed | no third-party JWT library |
| Validation | `spring-boot-starter-validation` | Boot-managed | |
| API docs | `springdoc-openapi-starter-webmvc-ui` | 3.2.1 | compatible with Boot 4.1/4.2 per springdoc matrix |
| Boilerplate | none (no Lombok) | – | plain getters/setters in entities; DTOs are records |
| DB | SQL Server 2025 Developer (17.0.1000.7) | installed | Windows authentication only |
| Frontend | Angular (standalone, signals) | 21.2.x (LTS) | CLI 21.2.31 installed; Angular 22 exists but 21 is requested |
| UI | Angular Material + CDK | 21.2.x | |
| Charts | Chart.js | 4.6.x | used directly via one wrapper component; `ng2-charts` 11 needs Angular 22 |
| Tests | JUnit 5, Mockito, Spring MockMvc, spring-security-test | Boot-managed | Angular: Vitest (CLI default), minimal |

## 3. Data model

### 3.1 Entities and relationships

```mermaid
erDiagram
    USERS ||--o| CANDIDATE_PROFILES : "has (candidates only)"
    USERS ||--o{ JOB_OFFERS : "recruiter owns"
    USERS ||--o{ APPLICATIONS : "candidate submits"
    JOB_OFFERS ||--o{ APPLICATIONS : receives
    APPLICATIONS ||--o{ APPLICATION_STATUS_HISTORY : "tracked by"
    APPLICATIONS ||--o{ INTERVIEWS : schedules
    USERS ||--o{ INTERVIEWS : "interviewer"
    USERS ||--o{ APPLICATION_STATUS_HISTORY : "changed by"
    USERS ||--o{ NOTIFICATIONS : receives
    USERS |o--o{ AUDIT_LOGS : "actor"
```

| Table | Key columns and constraints |
|---|---|
| `users` | `id` PK identity · `email` NVARCHAR(150) **UNIQUE** NOT NULL · `password_hash` NOT NULL · `first_name`, `last_name` NOT NULL · `phone` · `role` CHECK IN (ADMIN, RECRUITER, CANDIDATE) · `active` BIT default 1 · `created_at`, `updated_at` |
| `candidate_profiles` | `id` PK · `user_id` FK **UNIQUE** NOT NULL (1:1) · `headline` · `summary` · `skills` (comma-separated, searchable) · `years_experience` CHECK 0..60 · `education_level` CHECK IN (...) · `city` · `linkedin_url` |
| `job_offers` | `id` PK · `reference` **UNIQUE** (e.g. `JOB-2026-0001`) · `title` NOT NULL · `description` NVARCHAR(MAX) NOT NULL · `department` · `location` NOT NULL · `contract_type` CHECK IN (CDI, CDD, INTERNSHIP, FREELANCE) · `work_mode` CHECK IN (ONSITE, HYBRID, REMOTE) · `salary_min`, `salary_max` CHECK min ≤ max · `positions` CHECK ≥ 1 · `deadline` DATE · `status` CHECK IN (DRAFT, PUBLISHED, CLOSED) · `published_at` · `recruiter_id` FK NOT NULL · timestamps |
| `applications` | `id` PK · `candidate_id` FK NOT NULL · `job_offer_id` FK NOT NULL · **UNIQUE (candidate_id, job_offer_id)** · `cover_letter` · `status` CHECK IN (6 values) · `submitted_at` · `updated_at` · `version` (optimistic lock) |
| `application_status_history` | `id` PK · `application_id` FK NOT NULL · `from_status` NULL · `to_status` NOT NULL · `comment` · `changed_by` FK NOT NULL · `changed_at` |
| `interviews` | `id` PK · `application_id` FK NOT NULL · `interviewer_id` FK NOT NULL · `scheduled_at` DATETIME2 NOT NULL · `duration_minutes` CHECK 15..240 · `type` CHECK IN (ONSITE, VIDEO, PHONE) · `location_or_link` · `status` CHECK IN (SCHEDULED, COMPLETED, CANCELLED) · `rating` CHECK 1..5 NULL · `feedback` · timestamps |
| `notifications` | `id` PK · `recipient_id` FK NOT NULL · `type` · `message` · `link` (frontend route) · `is_read` BIT · `created_at` · index (recipient_id, is_read) |
| `audit_logs` | `id` PK · `actor_id` FK NULL · `action` · `entity_type` · `entity_id` · `details` (never secrets) · `created_at` · index (created_at) |

Business entities for §7: **CandidateProfile, JobOffer, Application, Interview** (+ supporting StatusHistory, Notification, AuditLog, User).

### 3.2 Integrity and JPA mapping rules
- All FKs use `ON DELETE NO ACTION` (SQL Server rejects multiple cascade paths). Deletions are guarded in services and return **409 Conflict** when linked data exists.
- Users are never hard-deleted: they are deactivated (`active = 0`). A deactivated user cannot log in, and previously issued JWTs are rejected because the JWT authentication converter reloads the user (by `sub`) on every request and fails with 401 when `active = 0`.
- All `@ManyToOne` are `LAZY`. Bidirectional collections only where used: `Application.history` (`cascade = ALL, orphanRemoval = true`) and `Application.interviews` (no cascade remove).
- Controllers never return entities; services map to record DTOs. List queries use `@EntityGraph` / `JOIN FETCH` to avoid N+1.
- Timestamps stored in UTC (`DATETIME2`, `Instant` in Java).

## 4. Role-permission matrix

✔ allowed · **own** = only records the user owns or is linked to · ✖ forbidden (403)

| Operation | ADMIN | RECRUITER | CANDIDATE |
|---|---|---|---|
| Register (public) | – | – | ✔ (self) |
| Login / logout / view & edit own account, change password | ✔ | ✔ | ✔ |
| List / create / edit / deactivate / reactivate users | ✔ | ✖ | ✖ |
| Edit own candidate profile | ✖ | ✖ | ✔ own |
| View a candidate profile | ✔ | ✔ if candidate applied to one of their offers | ✔ own |
| List / view job offers | ✔ all | ✔ own | ✔ PUBLISHED only |
| Create / edit / delete job offer | ✖ | ✔ own | ✖ |
| Publish / close job offer | ✔ close any | ✔ own | ✖ |
| Apply to a job offer | ✖ | ✖ | ✔ |
| List / view applications | ✔ all (read-only) | ✔ for own offers | ✔ own |
| Change application status (review, interview, accept, reject) | ✖ | ✔ for own offers | ✖ |
| Withdraw application | ✖ | ✖ | ✔ own |
| Schedule / reschedule / cancel / complete interview | ✖ | ✔ for own offers | ✖ |
| View interviews | ✔ all | ✔ own | ✔ own (no feedback/rating) |
| Notifications (list, mark read, delete) | ✔ own | ✔ own | ✔ own |
| Audit log | ✔ | ✖ | ✖ |
| Dashboard | ✔ global | ✔ own scope | ✔ own scope |

Separation of duties: the admin supervises but does not take hiring decisions. Enforcement: URL rules in `SecurityFilterChain`, `@PreAuthorize("hasRole(...)")` per endpoint, ownership checks in services. Records outside the user's scope return **404** (no existence leak); role violations return **403**.

## 5. Workflows and business rules

### 5.1 Job offer
`DRAFT → PUBLISHED → CLOSED` (no reopening in MVP).
- JO1 Only DRAFT or PUBLISHED offers are editable; CLOSED is read-only.
- JO2 Publishing requires title, description, location, contract type, and a deadline that is today or later (if set). Sets `published_at`.
- JO3 Delete is allowed only when the offer has no applications; otherwise 409 with "close it instead".
- JO4 Closing an offer or passing its deadline blocks **new** applications only. Existing applications stay fully processable (review, interviews, decision).

### 5.2 Application (main business process)

```mermaid
stateDiagram-v2
    [*] --> SUBMITTED : candidate applies
    SUBMITTED --> IN_REVIEW : recruiter
    IN_REVIEW --> INTERVIEW : recruiter schedules 1st interview (automatic)
    INTERVIEW --> ACCEPTED : recruiter
    SUBMITTED --> REJECTED : recruiter
    IN_REVIEW --> REJECTED : recruiter
    INTERVIEW --> REJECTED : recruiter
    SUBMITTED --> WITHDRAWN : candidate
    IN_REVIEW --> WITHDRAWN : candidate
    INTERVIEW --> WITHDRAWN : candidate
    ACCEPTED --> [*]
    REJECTED --> [*]
    WITHDRAWN --> [*]
```

Rules checked before every transition (violations return 409 with a clear message, rights violations 403/404):
- AP1 Apply: job offer is PUBLISHED and its deadline (if any) is today or later, account active, no existing application for this offer (service check + DB UNIQUE (candidate_id, job_offer_id); a race ends in 409, not 500).
- AP2 Each transition must be in the table above and triggered by the allowed role; the recruiter must own the job offer. Rejection (recruiter) and withdrawal (candidate) are allowed from every non-terminal status: SUBMITTED, IN_REVIEW, INTERVIEW. The deadline is not checked for transitions.
- AP3 `IN_REVIEW → INTERVIEW` happens only by scheduling an interview (one transaction).
- AP4 `INTERVIEW → ACCEPTED` requires at least one COMPLETED interview.
- AP5 Accepting is refused when accepted applications already equal `positions`. Concurrency: the service first locks the job offer row (`PESSIMISTIC_WRITE`, SQL Server `UPDLOCK`) then counts ACCEPTED applications, so two simultaneous accepts for the last position are serialized and the second gets 409.
- AP6 REJECTED is final; a rejection comment is required.
- AP7 Moving to REJECTED or WITHDRAWN cancels all SCHEDULED interviews of the application.
- AP8 Each transition writes one history row (from, to, author, date, comment) and one notification to the other party in the same `@Transactional` method. It does **not** write an audit log: `application_status_history` is the single trace for application events. Concurrent updates of the same application are caught by `@Version` (409).

### 5.3 Interview
`SCHEDULED → COMPLETED` or `SCHEDULED → CANCELLED`.
- IV1 Schedulable only when the application is IN_REVIEW or INTERVIEW (also after the offer deadline or closing, see JO4).
- IV2 `scheduled_at` must be in the future; duration 15–240 minutes.
- IV3 Availability: the interviewer has no other SCHEDULED interview overlapping the slot; the candidate neither. Both user rows are locked (`PESSIMISTIC_WRITE`) during the check so concurrent bookings cannot both pass.
- IV4 Complete only after `scheduled_at`; rating 1–5 and feedback required.
- IV5 Reschedule only while SCHEDULED; same checks as IV2–IV3.
- IV6 Scheduling, rescheduling and cancelling notify the candidate.

### 5.4 Audited actions
Login failures are not stored. `audit_logs` covers actions **outside** the application workflow: user created/updated/deactivated/reactivated, job offer created/updated/published/closed/deleted, interview scheduled/rescheduled/cancelled/completed. Application submissions and status changes live only in `application_status_history` (shown in the application detail).

## 6. Backend architecture

Package by feature, layered inside each feature:

```
backend/src/main/java/com/talentmatch/
  TalentMatchApplication.java
  common/        config (OpenAPI, CORS, Clock), exception (GlobalExceptionHandler, BusinessException, NotFoundException), PageResponse, AuditableEntity
  security/      SecurityConfig, JwtService, CurrentUser, RestAuthEntryPoint (401), RestAccessDeniedHandler (403)
  auth/          AuthController, AuthService, dto
  user/          User, Role, UserRepository, UserService, UserController, dto, UserMapper
  candidate/     CandidateProfile, repository, service, controller, dto
  job/           JobOffer, JobStatus, ContractType, WorkMode, repository, JobOfferSpecifications, service, controller, dto, mapper
  application/   Application, ApplicationStatus, ApplicationStatusHistory, ApplicationWorkflow (transition table), repository, service, controller, dto, mapper
  interview/     Interview, InterviewStatus, repository, service, controller, dto
  notification/  Notification, repository, NotificationService, controller
  audit/         AuditLog, repository, AuditService, controller
  dashboard/     DashboardService (aggregate JPQL queries), controller, dto
backend/src/main/resources/
  application.yml               (no secrets; reads env vars)
  db/migration/V1__schema.sql, V2__seed_demo.sql
```

Cross-cutting conventions:
- **Errors**: `@RestControllerAdvice` returns RFC 9457 `ProblemDetail` with `fieldErrors` for validation. Mapping: validation 400, unauthenticated 401, forbidden 403, not found 404, business rule / duplicate / FK conflict 409. No stack traces in responses.
- **Pagination**: `page`, `size` (default 10, max 50), `sort=field,dir` checked against a per-endpoint whitelist. Responses use a `PageResponse<T>` record (content, page, size, totalElements, totalPages).
- **Search**: Spring Data JPA `Specification`s combining keyword (`LIKE`) and filters.
- **Time**: an injected `Clock` makes date rules testable.

### 6.1 API surface (prefix `/api`)

| Resource | Endpoints |
|---|---|
| Auth | `POST /auth/register` · `POST /auth/login` · `GET /auth/me` |
| Me | `GET/PUT /me` · `PATCH /me/password` · `GET/PUT /me/candidate-profile` |
| Users (admin) | `GET /users?q&role&active` · `GET /users/{id}` · `POST /users` · `PUT /users/{id}` · `PATCH /users/{id}/active` |
| Candidates | `GET /candidates/{userId}/profile` |
| Job offers | `GET /jobs?q&status&contractType&workMode&location&from&to` · `GET /jobs/{id}` · `POST /jobs` · `PUT /jobs/{id}` · `PATCH /jobs/{id}/status` · `DELETE /jobs/{id}` |
| Applications | `POST /applications` · `GET /applications?q&status&jobId&from&to` · `GET /applications/{id}` (with history, interviews) · `PATCH /applications/{id}/status` |
| Interviews | `POST /applications/{id}/interviews` · `GET /interviews?status&from&to` · `PUT /interviews/{id}` · `PATCH /interviews/{id}/complete` · `PATCH /interviews/{id}/cancel` |
| Notifications | `GET /notifications` · `GET /notifications/unread-count` · `PATCH /notifications/{id}/read` · `PATCH /notifications/read-all` · `DELETE /notifications/{id}` |
| Audit (admin) | `GET /audit-logs?actorId&action&entityType&from&to` |
| Dashboard | `GET /dashboard` (role-specific payload) |

Swagger UI: `http://localhost:8080/swagger-ui.html`, with a bearer-JWT security scheme. Export `openapi.json` for the deliverable.

## 7. Security design

- **Mechanism (S4)**: stateless JWT. `POST /auth/login` checks credentials with `AuthenticationManager` + BCrypt (strength 10) and returns an HS256 token (claims: `sub` = user id, `email`, `role`; expiry 2 h). Each request carries `Authorization: Bearer <token>`, validated by Spring's OAuth2 resource server. No server session, so CSRF protection is disabled (no cookies).
- **Why JWT**: the SPA and API are separate applications; a token avoids server-side session state and cross-origin cookie issues.
- **Logout**: the client deletes the token. A logged-out token stays technically valid until expiry (2 h). Deactivation, however, takes effect immediately: each request reloads the user and rejects inactive accounts with 401.
- **Secrets**: the DB uses Windows integrated authentication, so no DB password exists. `TALENTMATCH_JWT_SECRET` (≥ 256-bit, Base64) comes from an environment variable or a git-ignored `application-local.yml`; only `application-local.example.yml` is committed.
- **CORS**: only `http://localhost:4200`.
- **Responses/logs**: DTOs never contain `password_hash`; request bodies are not logged.
- **Demo accounts**: seed passwords are stored as BCrypt hashes; the plain demo passwords appear only in the README (demo use, not real secrets).

## 8. Frontend architecture

```
frontend/src/app/
  core/        auth (AuthService with signals, token storage), interceptors (auth, error), guards (authGuard, roleGuard), api services (one per resource), models
  shared/      page-header, data-table helpers, empty-state, status-chip, confirm-dialog, chart (Chart.js wrapper), loading indicator
  layout/      shell (toolbar + responsive sidenav, menu built from role), notification bell (polls unread count every 30 s)
  features/
    auth/          login, register
    dashboard/     admin, recruiter, candidate views
    jobs/          list (search/filter/sort/paginate), detail, form
    applications/  list, detail (timeline, interviews, transition actions)
    interviews/    list, schedule/reschedule dialog, complete dialog
    users/         admin list, form
    profile/       my account, candidate profile
    notifications/ list
    audit/         admin list
  app.routes.ts    lazy routes; canMatch roleGuard per feature
```

- Standalone components, zoneless change detection with signals, reactive forms with validators matching backend rules.
- **Token storage**: `sessionStorage` (`tm.token`, `tm.expiresAt`). It is cleared when the tab closes and is not shared between tabs. Limitation: Web Storage is readable by JavaScript, so an XSS flaw could steal the token. Mitigations: Angular escapes every binding and no user data is rendered with `innerHTML`, tokens expire after 2 h, and the backend rejects tokens of deactivated accounts. An expired token is discarded client-side; any 401 from the API clears the session and redirects to `/login`.
- Actions on an application are rendered from `allowedTransitions` / `canScheduleInterview` returned by the API, so the UI never re-implements the workflow rules.
- Implemented layout: `core/` (models, `AuthService`, interceptor + guards in `http.ts`, one API service per resource in `api.ts`, `PagedList`/`Notifier`/`UnreadCounter` in `ui-state.ts`), `shared/` (page header, status chip, empty state, list status, confirm dialog, Chart.js wrapper), `layout/shell.ts`, `features/*`.
- `authInterceptor` adds the bearer token. `errorInterceptor`: 401 → logout + redirect to login; 403 → "access denied" snackbar; 400/409 → backend message; network error → generic message.
- Every list and form shows loading, empty and error states; successful actions show a snackbar.
- Menus and action buttons depend on role and record status; backend checks remain the authority.
- Base API URL in `environment.ts`.

## 9. Database strategy

- Database `TalentMatch`, created by `database/create-database.sql` with Windows authentication. The other databases on the instance and server-wide settings are untouched.
- Flyway runs `V1__schema.sql` (tables, constraints, indexes) and `V2__seed_demo.sql` (demo data) at startup. The same files, plus `database/create-database.sql` (CREATE DATABASE only), form the "script to recreate the DB" deliverable.
- Seed: 1 admin, 3 recruiters, 10 candidates, ~12 offers across all statuses, ~40 applications across all statuses over 6 months, interviews in all statuses, notifications, history and audit rows. This gives meaningful dashboard charts.
- Tests use a separate `TalentMatch_Test` database (profile `test`). It is cleaned and re-migrated by Flyway at each test context start; `TestDatabaseGuard` refuses any other database. The main `TalentMatch` database is never touched by tests.

## 10. Test strategy (Q6)

| Level | Scope | Tools |
|---|---|---|
| Unit | `ApplicationWorkflow` transition table, interview overlap and date rules, accept-capacity rule | JUnit 5, Mockito, fixed `Clock` |
| Integration | Auth (login OK/KO, 401), role access (403 per role on key endpoints), apply duplicate (409), full workflow happy path, job delete with applications (409), pagination/search | `@SpringBootTest` + MockMvc + spring-security-test against `TalentMatch_Test` (rebuilt per context, tests rolled back) |
| Frontend | AuthService and roleGuard (minimal) | Vitest |
| Manual | Demo scenario per role | `docs/DEMO.md` |

## 11. Risks and mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Windows integrated auth needs a native DLL matching the driver version | Connection fails with "not configured for integrated authentication" | Maven copies `mssql-jdbc_auth-13.4.0.x64.dll` to `target/native`; `spring-boot:run` and Surefire pass `-Djava.library.path`. IDE launches must add the same VM argument (README) |
| Integrated auth is Windows-only, tied to the logged-in Windows user | Another machine needs a SQL Server login for its Windows account | Each developer runs their own local instance (default for SQL Server Developer installs) |
| Flyway 12.4 support for SQL Server 2025 (v17) | Possible version warning or refusal | Verified during setup. Fallback: `sqlcmd` with the same files |
| Spring Boot 4 / Jackson 3 / Hibernate 7 are recent | Fewer tutorials; package names changed (`tools.jackson`) | Use official docs; stay on Initializr defaults |
| `ng2-charts` 11 requires Angular 22 | Peer-dependency conflict | Use Chart.js directly through one wrapper component |
| Another machine differs | "Works on my machine" | README with exact versions; `mvnw` and `package-lock.json` committed |
| Old `sqlcmd` 15 (ODBC 17) | Needs `-C` to trust the local certificate | Documented in README |

## 12. Approved decisions (2026-12-02)

1. SQL Server 2025.
2. Java 17 (installed JDK); no JDK 21.
3. Spring Boot 4.1.3.
4. Windows integrated authentication for SQL Server; no mixed mode, no server-wide changes, no service restart.
5. No Lombok.
6. Flyway if reliable on SQL Server 2025, otherwise versioned scripts run with `sqlcmd`.
7. Angular 21, Angular Material, Chart.js.
8. Authentication required to browse job offers.
9. Admin supervises only; no hiring decisions.
10. Code and technical docs in English.
11. Eight-entity model kept: User, CandidateProfile, JobOffer, Application, ApplicationStatusHistory, Interview, Notification, AuditLog.
