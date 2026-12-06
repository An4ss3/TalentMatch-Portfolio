# TalentMatch

TalentMatch is a recruitment management and application tracking web application. Recruiters publish job offers, candidates apply and follow their applications, and recruiters review them, schedule interviews and make the hiring decision. An administrator manages accounts and supervises activity.

The backend is a Spring Boot REST API and the frontend is a separate Angular application. It was designed and developed by **Anasse HARKI** as an academic integrator project for a Spring Boot and Angular course (2026–2027).

## Features

- **Three roles with different rights, enforced by the backend:**
  - **Administrator:** user accounts (create, edit, deactivate), read-only supervision of offers, applications and interviews, audit log. Administrators make no hiring decisions.
  - **Recruiter:** own job offers (draft, publish, close, delete), received applications, interviews (schedule, reschedule, cancel, complete with rating and feedback), accept or reject.
  - **Candidate:** self-registration, professional profile, job search, applications (one per offer) and withdrawal, interviews and status history. Recruiter ratings and feedback are never shown to candidates.
- **Application workflow:** `SUBMITTED → IN_REVIEW → INTERVIEW → ACCEPTED`, with `REJECTED` or `WITHDRAWN` possible from any active status. Every change writes a status-history row and a notification in the same transaction.
- **Business rules:**
  - an offer's deadline blocks new applications only;
  - acceptance requires a completed interview and a free position, and concurrent acceptances are serialized with a row lock;
  - interviews cannot overlap for the recruiter or the candidate.
- **Lists:** server-side search, filters, sorting and pagination.
- **Dashboards:** one per role, with indicators and Chart.js charts computed from the database.
- **Notifications and audit:** internal notifications with an unread badge, and an audit log for account, job offer and interview operations.

## Architecture and technology stack

| Layer | Technology |
|---|---|
| Backend | Java 17, Spring Boot 4.1.3 (Spring MVC, Spring Data JPA, Spring Security, Bean Validation), Hibernate 7, Flyway 12 |
| Security | Stateless JWT (HS256, OAuth2 Resource Server), BCrypt, role checks with `@PreAuthorize` and ownership checks in the services |
| Database | SQL Server 2025 (Windows integrated authentication), schema and demo data as Flyway migrations |
| API documentation | springdoc-openapi (Swagger UI), exported to [`docs/openapi.json`](docs/openapi.json) |
| Frontend | Angular 21, Angular Material 21, Chart.js 4 |
| Tests | JUnit 5, MockMvc, AssertJ (backend); Vitest (frontend) |

The backend is a modular monolith organized by feature: auth, user, candidate, job, application, interview, notification, audit and dashboard. Each feature has its own entities, repositories, services, controllers and DTOs. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and the [diagrams](docs/diagrams/), which include use cases, the class diagram, the relational schema, sequences and the workflow.

![Architecture](docs/diagrams/architecture.png)

## Screenshots

| Administrator dashboard | User management |
|---|---|
| ![Admin dashboard](docs/screenshots/admin-dashboard.png) | ![Users](docs/screenshots/admin-users.png) |
| **Application detail (recruiter)** | **Candidate applications** |
| ![Application detail](docs/screenshots/recruiter-application.png) | ![Candidate applications](docs/screenshots/candidate-applications.png) |

## Tests

- Backend: **67 tests** (`.\mvnw.cmd test`), run against the separate `TalentMatch_Test` database. They cover:
  - workflow transitions;
  - authentication and authorization (401, 403, cross-user 404);
  - business rules, including concurrent acceptance;
  - the dashboard and persistence constraints.
- Frontend: **11 tests** (`npx ng test --watch=false`); the production build (`npx ng build`) succeeds.
- An optional headless-Chrome smoke test (`tools/e2e-smoke.mjs`) covers the three user journeys.

## Documentation

[Architecture](docs/ARCHITECTURE.md) · [API guide](docs/API.md) ([openapi.json](docs/openapi.json)) · [Diagrams](docs/diagrams/) · [Eclipse setup](docs/ECLIPSE_SETUP.md) · [Demo scenario](docs/DEMO.md)

Diagram sources are PlantUML (`docs/diagrams/*.puml`); render them with `java -jar plantuml.jar -tpng -tsvg *.puml`.

# Installation

## Prerequisites (tested versions)

| Tool | Version |
|---|---|
| JDK | 17 (17.0.12) |
| Maven | none needed (`mvnw` wrapper) |
| SQL Server | 2025 Developer, local default instance, Windows authentication |
| Node.js / npm | 24.15 / 11.12 |
| Angular CLI | 21.2 (optional, `npx ng` uses the project version) |

## 1. Database

```powershell
sqlcmd -S localhost -E -C -i database\create-database.sql
```

Creates the `TalentMatch` database only. Tables and demo data are created by Flyway when the backend starts.
To reset the demo data: `sqlcmd -S localhost -E -C -i database\reset-database.sql`, then start the backend.

## 2. Backend (terminal 1)

```powershell
cd backend
copy application-local.example.yml application-local.yml   # first time only, then set a JWT secret
.\mvnw.cmd spring-boot:run
```

Generate the JWT secret (PowerShell) and paste it into `backend/application-local.yml`:

```powershell
$b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

- API: http://localhost:8080/api · Swagger UI: http://localhost:8080/swagger-ui.html
- Windows integrated authentication needs `mssql-jdbc_auth-13.4.0.x64.dll`. Maven copies it to `backend/target/native` during any build, and `spring-boot:run` / tests pass `-Djava.library.path` automatically.
- Eclipse JEE: see [docs/ECLIPSE_SETUP.md](docs/ECLIPSE_SETUP.md) (import as Existing Maven Project, then run the shared `TalentMatch-backend` launch configuration; verified in Eclipse JEE on 2026-12-06). Other IDEs: working directory `backend`, VM argument `-Djava.library.path=target/native`.
- Optional env vars: `TALENTMATCH_JWT_SECRET`, `TALENTMATCH_DB_URL`.
- CORS accepts only `http://localhost:4200`.

Tests: `.\mvnw.cmd test`. They use a separate database, never `TalentMatch`. Create it once:

```powershell
sqlcmd -S localhost -E -C -i database\create-test-database.sql
```

The Spring profile `test` (`src/test/resources/application-test.yml`) points to `TalentMatch_Test`. At each test context start, Flyway cleans and re-migrates it (schema + demo data), so runs are repeatable. `TestDatabaseGuard` stops the run before any database access if the connection is not `TalentMatch_Test`. Optional override: `TALENTMATCH_TEST_DB_URL`.

### API overview
All endpoints are under `/api` and documented in Swagger (use **Authorize** with the `accessToken` returned by `POST /api/auth/login`).
Auth · me · users (admin) · candidates · jobs · applications · interviews · notifications · audit-logs (admin) · dashboard.

Authentication is a stateless JWT (2 h). `POST /api/auth/logout` only tells the client to discard its token: a copied token stays valid until it expires, but deactivated accounts are rejected immediately because each request reloads the user.

## 3. Frontend (terminal 2)

```powershell
cd frontend
npm install        # first time only
npx ng serve
```

App: http://localhost:4200 · Tests: `npx ng test --watch=false` · Production build: `npx ng build` (output in `frontend/dist/frontend`)

The token is kept in `sessionStorage` (cleared when the tab closes). See ARCHITECTURE §8 for the security trade-off.

## Demo accounts (fictional)

These accounts are **fictional demo data** created by `V2__seed_demo.sql`. They are not real people or real credentials and only exist in a local database. All of them use the password `Demo@2026`, stored as BCrypt hashes. Never reuse this password for a real deployment. The only real secret is the JWT key, which each developer generates in the git-ignored `backend/application-local.yml`.

| Role | Email |
|---|---|
| Admin | admin@talentmatch.local |
| Recruiter | sara.benali@talentmatch.local, karim.haddad@talentmatch.local, lina.moreau@talentmatch.local |
| Candidate | yassine.amrani@mail.local, omar.tazi@mail.local (and 8 others, see `V2__seed_demo.sql`) |
| Deactivated | rania.lahlou@mail.local (login is refused) |

Candidates can also self-register from the login page.

## Browser smoke test (optional)

`tools/e2e-smoke.mjs` drives headless Chrome (installed at the default path) through the admin, recruiter and candidate journeys, records console/HTTP errors and saves screenshots to `%TEMP%\tm_shots`. With the backend and `ng serve` running:

```powershell
node tools\e2e-smoke.mjs
sqlcmd -S localhost -E -C -d TalentMatch -i tools\e2e-cleanup.sql   # removes the e2e.* records it created
```

It moves one test interview into the past with `sqlcmd` so that it can be completed (completion is only allowed after the interview time).
