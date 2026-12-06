# TalentMatch: demonstration scenario (8–10 minutes)

All demo accounts use the password `Demo@2026`. The demo uses only the application itself: no direct database changes.

## Preparation (before the session)

1. Start the backend: `cd backend; .\mvnw.cmd spring-boot:run`. Alternatively, use the Eclipse launch `TalentMatch-backend`. Wait for `Started TalentMatchApplication`.
2. Start the frontend: `cd frontend; npx ng serve`.
3. Open two browser windows:
   - a normal window for the recruiter and the admin;
   - a private window for the candidate. The token is stored per tab in `sessionStorage`, so two different sessions can stay open at the same time.
4. Open http://localhost:8080/swagger-ui.html in a third tab.
5. Check the records used in step 6 (read-only query):
   ```powershell
   sqlcmd -S localhost -E -C -d TalentMatch -W -Q "SELECT a.id, a.status, i.id AS interview, i.status AS itv_status, i.scheduled_at FROM applications a LEFT JOIN interviews i ON i.application_id = a.id WHERE a.id IN (16, 18) ORDER BY a.id, i.id"
   ```
   Expected:
   - application **18** (Yassine Amrani, JOB-2026-0002, 1 position, none filled) is `INTERVIEW` with a `COMPLETED` interview;
   - application **16** (Youssef Kettani, JOB-2026-0001) is `INTERVIEW` with a `SCHEDULED` interview whose time is already past.

   Seed dates are relative to the database creation date, so check this list on the demo day.
6. Optional, for a clean dashboard: start from fresh demo data with `sqlcmd -S localhost -E -C -i database\reset-database.sql`, then restart the backend. **This deletes every manual record.** Do it only on the presentation machine, and only if those records are not needed.
7. Keep a second offer title ready, for example "Spring Boot Developer – Demo".

## Scenario

| # | Time | Who | Actions | Expected result |
|---|---|---|---|---|
| 1 | 1 min | Admin `admin@talentmatch.local` | Log in. Show the dashboard: KPIs, 3 charts, shortcuts | Values come from `/api/dashboard` (no static figures) |
| 2 | 1 min | Admin | **Users**: search "benali", filter Role = Candidate, sort by name, page 2. Show `rania.lahlou@mail.local` as Inactive. Open **Audit log** | Server-side search/pagination; audit entries with author and date |
| 3 | 1.5 min | Recruiter `sara.benali@talentmatch.local` | **New job offer** with the prepared title, CDI, Hybrid, Rabat, 1 position. Show a validation error (min salary > max). Create the draft, then **Publish** | Snackbar "Offer published", status Published |
| 4 | 1.5 min | Candidate (private window) `omar.tazi@mail.local` | **Browse jobs** → search the new title → open it → write a cover letter → **Submit my application**. Try again | Application page with history "Submitted"; the offer page now says "You have already applied" |
| 5 | 1.5 min | Recruiter | Bell: new notification. **Applications** → open Omar's application → **Start review** → **Schedule interview** (next week, Video) | Status Interview, history "First interview scheduled"; **Complete** is disabled because the interview is in the future |
| 6 | 1.5 min | Recruiter | Hiring workflow on existing records. **(a)** application **16**: **Complete** the past interview (rating 4, feedback). **(b)** application **18**: **Accept**. **(c)** Optional: on Omar's new application, **Reject** without a reason (refused), then with a reason | (a) interview Completed; (b) status Accepted, no more action buttons; (c) the reason is required; the scheduled interview becomes Cancelled |
| 7 | 1 min | Candidate | **Notifications** (badge, mark all as read). Open the application: status and history visible, no rating or feedback. **Interviews**: Upcoming / Past | Candidate sees only their own data |
| 8 | 1 min | — | Swagger: **Authorize** with a token from `POST /api/auth/login`, call `GET /api/dashboard`. Then call `GET /api/users` with a candidate token → **403**. Show the schema diagram `docs/diagrams/database-schema.png` | 37 documented operations; backend-side authorization |
| 9 | 0.5 min | — | Explain JWT: HS256, 2 h, user reloaded on each request (deactivation revokes old tokens). Explain the tests: `mvnw test` → 67 tests on the separate `TalentMatch_Test` database, `ng test` → 11 tests | — |

## Points to mention

- **Deadline:** an offer's deadline blocks new applications only. Application 23 (JOB-2026-0003, deadline passed) can still be processed.
- **Capacity:** acceptance is limited by the offer's positions. Concurrent acceptances are serialized by a row lock (tested by `AcceptanceConcurrencyTest`).
- **Administrator:** supervises without hiring buttons. Open any application as admin to show it.

## Fallback procedure

| Problem | Fallback |
|---|---|
| Application 18 already accepted (earlier rehearsal) | Accept application **12** (Omar, JOB-2026-0001: 2 positions, 1 filled, completed interview). A second acceptance on the same offer then shows the "positions already filled" error |
| No past SCHEDULED interview left for step 6a | Show the disabled **Complete** button and explain the rule. Then complete interviews in the next rehearsal only after their date, or reset the demo data (preparation step 6) |
| Backend does not start (integrated authentication) | Run `.\mvnw.cmd initialize` (copies the DLL to `target/native`), then restart with `spring-boot:run` |
| Port 8080 or 4200 busy | Stop the previous instance (Eclipse console *Terminate*, or close the terminal) |
| Network / UI problem during the demo | Show Swagger with the same calls, and the screenshots in `docs/screenshots/` |
| Session expired during the demo (2 h) | Log in again; the app redirects to the login page with a message |
